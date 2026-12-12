package com.krono.app.data.repository

import androidx.room.withTransaction
import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.data.backup.BackupJsonSerializer
import com.krono.app.data.backup.BackupValidator
import com.krono.app.data.backup.toBackupSnapshot
import com.krono.app.data.backup.toDto
import com.krono.app.data.local.dao.CategoryDao
import com.krono.app.data.local.dao.TaskDao
import com.krono.app.data.local.dao.TaskReminderDao
import com.krono.app.data.local.database.DefaultCategoriesSeed
import com.krono.app.data.local.database.KronoDatabase
import com.krono.app.data.mapper.toDomain
import com.krono.app.data.mapper.toEntity
import com.krono.app.domain.model.BackupImportSummary
import com.krono.app.domain.model.BackupPayload
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.repository.BackupRepository
import com.krono.app.domain.repository.SettingsRepository
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

@Singleton
class BackupRepositoryImpl @Inject constructor(
    private val database: KronoDatabase,
    private val categoryDao: CategoryDao,
    private val taskDao: TaskDao,
    private val taskReminderDao: TaskReminderDao,
    private val settingsRepository: SettingsRepository,
    private val serializer: BackupJsonSerializer,
    private val validator: BackupValidator,
    private val clockProvider: ClockProvider,
) : BackupRepository {

    override suspend fun exportToJson(appVersion: String): AppResult<String> = try {
        val preferences = settingsRepository.getPreferences()
        val categories = categoryDao.getAll().map { it.toDomain() }
        val tasks = taskDao.getAll().map { it.toDomain() }
        val reminders = taskReminderDao.getAll().map { it.toDomain() }

        val payload = BackupPayload(
            schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION,
            appVersion = appVersion,
            exportedAtEpochMillis = clockProvider.nowMillis(),
            exportZoneId = clockProvider.zoneId().id,
            preferences = preferences.toBackupSnapshot(),
            categories = categories,
            tasks = tasks,
            reminders = reminders,
        )
        AppResult.Success(serializer.encode(payload.toDto()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Error("No se pudo generar el archivo de respaldo JSON.", e)
    }

    override suspend fun validateBackupJson(rawJson: String): AppResult<BackupPayload> =
        validator.validateAndParse(rawJson)

    override suspend fun importFromJson(rawJson: String): AppResult<BackupImportSummary> {
        val payload = when (val parsed = validator.validateAndParse(rawJson)) {
            is AppResult.Error -> return parsed
            is AppResult.Success -> parsed.data
        }

        return try {
            val nowMillis = clockProvider.nowMillis()
            val zoneId = clockProvider.zoneId()
            val defaultReminderTime = LocalTime.of(
                payload.preferences.defaultReminderHour.coerceIn(0, 23),
                payload.preferences.defaultReminderMinute.coerceIn(0, 59),
            )

            val summary = database.withTransaction {
                taskReminderDao.deleteAll()
                taskDao.deleteAll()
                categoryDao.deleteAll()

                // Always guarantee the 6 default system categories exist
                categoryDao.insertOrIgnore(DefaultCategoriesSeed.toEntities(nowMillis))
                val seededDefaults = categoryDao.getAll()
                val defaultsByKey = seededDefaults
                    .filter { it.systemKey != null }
                    .associateBy { it.systemKey!! }
                val usedNamesLower = seededDefaults.map { it.name.lowercase() }.toMutableSet()

                val categoryIdMap = mutableMapOf<Long, Long>()
                var importedCategoriesCount = 0

                for (category in payload.categories) {
                    val matchingDefault = category.systemKey?.let { defaultsByKey[it] }
                    if (matchingDefault != null) {
                        categoryDao.update(
                            matchingDefault.copy(
                                colorHex = category.colorHex,
                                iconName = category.iconName,
                            ),
                        )
                        categoryIdMap[category.id] = matchingDefault.id
                        importedCategoriesCount += 1
                    } else {
                        val safeName = ensureUniqueCategoryName(category.name, usedNamesLower)
                        usedNamesLower += safeName.lowercase()
                        val insertedId = categoryDao.insert(
                            category.copy(
                                id = 0L,
                                name = safeName,
                                isDefault = false,
                                systemKey = null,
                                createdAtMillis = category.createdAtMillis.takeIf { it > 0L } ?: nowMillis,
                            ).toEntity(),
                        )
                        categoryIdMap[category.id] = insertedId
                        importedCategoriesCount += 1
                    }
                }

                val fallbackOtherId = defaultsByKey[Category.KEY_OTHER]?.id
                val taskIdMap = mutableMapOf<Long, Long>()
                val savedTasksByNewId = mutableMapOf<Long, Task>()

                for (task in payload.tasks) {
                    val mappedCategoryId = task.categoryId?.let { oldCatId ->
                        categoryIdMap[oldCatId] ?: fallbackOtherId
                    }
                    val recalculatedDueEpoch = DateTimeCalculator.computeDueAtEpochMillis(
                        dueDate = task.dueDate,
                        dueTime = task.dueTime,
                        zoneId = zoneId,
                    )
                    val taskToInsert = task.copy(
                        id = 0L,
                        categoryId = mappedCategoryId,
                        dueAtEpochMillis = recalculatedDueEpoch,
                        snoozedUntilEpochMillis = null,
                        createdAtMillis = task.createdAtMillis.takeIf { it > 0L } ?: nowMillis,
                        updatedAtMillis = task.updatedAtMillis.takeIf { it > 0L } ?: nowMillis,
                    )
                    val newTaskId = taskDao.insert(taskToInsert.toEntity())
                    taskIdMap[task.id] = newTaskId
                    savedTasksByNewId[newTaskId] = taskToInsert.copy(id = newTaskId)
                }

                val seenSlots = mutableSetOf<Triple<Long, ReminderKind, Int>>()
                var scheduledRemindersCount = 0

                for (reminder in payload.reminders) {
                    val newTaskId = taskIdMap[reminder.taskId] ?: continue
                    val savedTask = savedTasksByNewId[newTaskId] ?: continue
                    val slotKey = Triple(newTaskId, reminder.kind, reminder.offsetMinutes)
                    if (!seenSlots.add(slotKey)) continue

                    val recalculatedTrigger = if (savedTask.dueDate != null) {
                        DateTimeCalculator.computeReminderTriggerEpochMillis(
                            dueDate = savedTask.dueDate,
                            dueTime = savedTask.dueTime,
                            kind = reminder.kind,
                            offsetMinutes = reminder.offsetMinutes,
                            defaultReminderTime = defaultReminderTime,
                            zoneId = zoneId,
                        )
                    } else {
                        reminder.triggerAtEpochMillis
                    }

                    // Anti-notification-storm policy on restore
                    val resolvedStatus = when {
                        savedTask.status == TaskStatus.COMPLETED -> ReminderStatus.CANCELLED
                        reminder.status == ReminderStatus.SCHEDULED && recalculatedTrigger <= nowMillis -> {
                            when (reminder.kind) {
                                ReminderKind.BEFORE_DUE, ReminderKind.AT_DUE -> ReminderStatus.DISMISSED
                                ReminderKind.OVERDUE -> if (savedTask.overdueNotifiedAtMillis == null) {
                                    ReminderStatus.SCHEDULED
                                } else {
                                    ReminderStatus.FIRED
                                }
                            }
                        }

                        else -> reminder.status
                    }

                    taskReminderDao.insert(
                        reminder.copy(
                            id = 0L,
                            taskId = newTaskId,
                            triggerAtEpochMillis = recalculatedTrigger,
                            status = resolvedStatus,
                            repeatCount = 0,
                            snoozeCount = 0,
                            scheduleVersion = 1,
                            lastFiredAtEpochMillis = null,
                            createdAtMillis = reminder.createdAtMillis.takeIf { it > 0L } ?: nowMillis,
                            updatedAtMillis = nowMillis,
                        ).toEntity(),
                    )
                    if (resolvedStatus == ReminderStatus.SCHEDULED) {
                        scheduledRemindersCount += 1
                    }
                }

                BackupImportSummary(
                    categoriesImported = importedCategoriesCount,
                    tasksImported = taskIdMap.size,
                    remindersScheduled = scheduledRemindersCount,
                )
            }

            // Only apply portable preferences after Room transaction has committed cleanly
            settingsRepository.applyBackupPreferences(payload.preferences)

            AppResult.Success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Error("Error al restaurar los datos del respaldo; tus datos previos no se modificaron.", e)
        }
    }

    private fun ensureUniqueCategoryName(
        candidate: String,
        usedNamesLower: Set<String>,
    ): String {
        val base = candidate.trim()
        if (base.lowercase() !in usedNamesLower) return base
        var suffix = 2
        while (true) {
            val numbered = "$base ($suffix)"
            if (numbered.lowercase() !in usedNamesLower) return numbered
            suffix += 1
        }
    }
}
