package com.krono.app.data.repository

import androidx.room.withTransaction
import com.krono.app.data.local.dao.TaskReminderDao
import com.krono.app.data.local.database.KronoDatabase
import com.krono.app.data.mapper.toDomain
import com.krono.app.data.mapper.toEntity
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.repository.ReminderRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class ReminderRepositoryImpl @Inject constructor(
    private val database: KronoDatabase,
    private val taskReminderDao: TaskReminderDao,
) : ReminderRepository {

    override fun observeRemindersForTask(taskId: Long): Flow<List<TaskReminder>> =
        taskReminderDao.observeByTaskId(taskId).map { list -> list.map { it.toDomain() } }

    override suspend fun getRemindersForTask(taskId: Long): List<TaskReminder> =
        taskReminderDao.getByTaskId(taskId).map { it.toDomain() }

    override suspend fun getReminderById(reminderId: Long): TaskReminder? =
        taskReminderDao.getById(reminderId)?.toDomain()

    override suspend fun getAllReminders(): List<TaskReminder> =
        taskReminderDao.getAll().map { it.toDomain() }

    override suspend fun getAllScheduledReminders(): List<TaskReminder> =
        taskReminderDao.getAllScheduled().map { it.toDomain() }

    override suspend fun getUpcomingScheduledReminders(
        limit: Int,
        maxTriggerEpochMillis: Long,
    ): List<TaskReminder> = taskReminderDao.getUpcomingScheduled(
        limit = limit,
        maxTriggerEpochMillis = maxTriggerEpochMillis,
    ).map { it.toDomain() }

    override suspend fun getDueOrPastScheduledReminders(nowEpochMillis: Long): List<TaskReminder> =
        taskReminderDao.getDueOrPastScheduled(nowEpochMillis).map { it.toDomain() }

    override suspend fun getScheduledReminderIdsForTask(taskId: Long): List<Long> =
        taskReminderDao.getScheduledIdsForTask(taskId)

    override suspend fun getActiveReminderIdsAndTaskIds(): Pair<List<Long>, List<Long>> {
        val pairs = taskReminderDao.getActiveReminderTaskPairs()
        val reminderIds = pairs.map { it.reminderId }
        val taskIds = pairs.map { it.taskId }.distinct()
        return reminderIds to taskIds
    }

    override suspend fun hasActivePersistentReminder(taskId: Long): Boolean =
        taskReminderDao.hasActivePersistentReminder(taskId)

    override suspend fun upsertReminder(reminder: TaskReminder): Long = database.withTransaction {
        val existingById = reminder.id.takeIf { it > 0L }?.let { taskReminderDao.getById(it) }
        val existing = existingById ?: taskReminderDao.getByTaskId(reminder.taskId)
            .firstOrNull { it.kind == reminder.kind && it.offsetMinutes == reminder.offsetMinutes }

        if (existing != null) {
            taskReminderDao.update(
                reminder.copy(
                    id = existing.id,
                    scheduleVersion = existing.scheduleVersion + 1,
                    createdAtMillis = existing.createdAt,
                ).toEntity(),
            )
            existing.id
        } else {
            taskReminderDao.insert(reminder.copy(id = 0L).toEntity())
        }
    }

    override suspend fun replaceRemindersForTask(
        taskId: Long,
        reminders: List<TaskReminder>,
    ): List<Long> = database.withTransaction {
        val existingBySlot = taskReminderDao.getByTaskId(taskId)
            .associateBy { it.kind to it.offsetMinutes }
        val deduplicatedIncoming = reminders
            .map { it.copy(taskId = taskId) }
            .distinctBy { it.kind to it.offsetMinutes }
        val incomingSlots = deduplicatedIncoming.map { it.kind to it.offsetMinutes }.toSet()

        existingBySlot.forEach { (slot, existing) ->
            if (slot !in incomingSlots) {
                taskReminderDao.deleteById(existing.id)
            }
        }

        val resultIds = mutableListOf<Long>()
        deduplicatedIncoming.forEach { incoming ->
            val existing = existingBySlot[incoming.kind to incoming.offsetMinutes]
            if (existing != null) {
                taskReminderDao.update(
                    incoming.copy(
                        id = existing.id,
                        taskId = taskId,
                        scheduleVersion = existing.scheduleVersion + 1,
                        repeatCount = 0,
                        snoozeCount = 0,
                        lastFiredAtEpochMillis = if (incoming.status == ReminderStatus.SCHEDULED) {
                            null
                        } else {
                            incoming.lastFiredAtEpochMillis
                        },
                        createdAtMillis = existing.createdAt,
                    ).toEntity(),
                )
                resultIds += existing.id
            } else {
                resultIds += taskReminderDao.insert(
                    incoming.copy(
                        id = 0L,
                        taskId = taskId,
                        scheduleVersion = 1,
                    ).toEntity(),
                )
            }
        }
        resultIds
    }

    override suspend fun markFiredIfScheduled(
        reminderId: Long,
        expectedVersion: Int,
        firedAtMillis: Long,
    ): Boolean = taskReminderDao.markFiredIfScheduled(
        reminderId = reminderId,
        expectedVersion = expectedVersion,
        firedAtMillis = firedAtMillis,
    ) == 1

    override suspend fun reschedulePersistentRepeatIfScheduled(
        reminderId: Long,
        expectedVersion: Int,
        nextTriggerMillis: Long,
        firedAtMillis: Long,
    ): Boolean = taskReminderDao.reschedulePersistentRepeatIfScheduled(
        reminderId = reminderId,
        expectedVersion = expectedVersion,
        nextTriggerMillis = nextTriggerMillis,
        firedAtMillis = firedAtMillis,
    ) == 1

    override suspend fun snoozeReminder(
        reminderId: Long,
        snoozeUntilMillis: Long,
        inheritedPersistent: Boolean,
        repeatIntervalMinutes: Int,
        maxRepeats: Int,
        updatedAtMillis: Long,
    ) {
        taskReminderDao.snoozeReminder(
            reminderId = reminderId,
            snoozeUntilMillis = snoozeUntilMillis,
            inheritedPersistent = inheritedPersistent,
            repeatIntervalMinutes = repeatIntervalMinutes,
            maxRepeats = maxRepeats,
            updatedAtMillis = updatedAtMillis,
        )
    }

    override suspend fun markRemindersDismissed(
        reminderIds: List<Long>,
        updatedAtMillis: Long,
    ) {
        if (reminderIds.isEmpty()) return
        taskReminderDao.markDismissedByIds(
            reminderIds = reminderIds,
            updatedAtMillis = updatedAtMillis,
        )
    }

    override suspend fun markRemindersCancelledForTask(
        taskId: Long,
        updatedAtMillis: Long,
    ) {
        taskReminderDao.markCancelledForTask(
            taskId = taskId,
            updatedAtMillis = updatedAtMillis,
        )
    }

    override suspend fun restoreFutureCancelledRemindersForTask(
        taskId: Long,
        nowEpochMillis: Long,
        updatedAtMillis: Long,
    ): Int = taskReminderDao.restoreFutureCancelledForTask(
        taskId = taskId,
        nowEpochMillis = nowEpochMillis,
        updatedAtMillis = updatedAtMillis,
    )

    override suspend fun updateTriggerTimeAndBumpVersion(
        reminderId: Long,
        triggerAtEpochMillis: Long,
        updatedAtMillis: Long,
    ) {
        taskReminderDao.updateTriggerTimeAndBumpVersion(
            reminderId = reminderId,
            triggerAtEpochMillis = triggerAtEpochMillis,
            updatedAtMillis = updatedAtMillis,
        )
    }

    override suspend fun deleteRemindersForTask(taskId: Long) {
        taskReminderDao.deleteByTaskId(taskId)
    }
}
