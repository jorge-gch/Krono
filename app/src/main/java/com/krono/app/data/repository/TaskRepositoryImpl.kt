package com.krono.app.data.repository

import androidx.room.withTransaction
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.core.time.ClockProvider
import com.krono.app.data.local.dao.CategoryDao
import com.krono.app.data.local.dao.TaskDao
import com.krono.app.data.local.dao.TaskReminderDao
import com.krono.app.data.local.database.DefaultCategoriesSeed
import com.krono.app.data.local.database.KronoDatabase
import com.krono.app.data.mapper.toDomain
import com.krono.app.data.mapper.toDomainOrNull
import com.krono.app.data.mapper.toEntity
import com.krono.app.domain.model.CalendarTaskIndicator
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.repository.TaskRepository
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class TaskRepositoryImpl @Inject constructor(
    private val database: KronoDatabase,
    private val taskDao: TaskDao,
    private val taskReminderDao: TaskReminderDao,
    private val categoryDao: CategoryDao,
    private val clockProvider: ClockProvider,
) : TaskRepository {

    override fun observeAllTasksWithDetails(): Flow<List<TaskWithDetails>> =
        taskDao.observeAllTasksWithDetails().map { list -> list.map { it.toDomain() } }

    override fun observeTaskWithDetails(taskId: Long): Flow<TaskWithDetails?> =
        taskDao.observeTaskWithDetails(taskId).map { it?.toDomain() }

    override fun observeTasksForDate(date: LocalDate): Flow<List<TaskWithDetails>> =
        taskDao.observeTasksForDate(DateTimeFormatters.formatIsoDate(date))
            .map { list -> list.map { it.toDomain() } }

    override fun observeCalendarTaskIndicators(
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<List<CalendarTaskIndicator>> = taskDao.observeCalendarTaskIndicators(
        startDateIso = DateTimeFormatters.formatIsoDate(startDate),
        endDateIso = DateTimeFormatters.formatIsoDate(endDate),
    ).map { rows -> rows.mapNotNull { it.toDomainOrNull() } }

    override fun observeCompletedTasksSince(sinceEpochMillis: Long): Flow<List<TaskWithDetails>> =
        taskDao.observeCompletedTasksSince(sinceEpochMillis)
            .map { list -> list.map { it.toDomain() } }

    override fun observePendingTasksCount(): Flow<Int> = taskDao.observePendingCount()

    override fun observeCompletedTasksCount(): Flow<Int> = taskDao.observeCompletedCount()

    override suspend fun getTaskWithDetails(taskId: Long): TaskWithDetails? =
        taskDao.getTaskWithDetails(taskId)?.toDomain()

    override suspend fun getTaskById(taskId: Long): Task? =
        taskDao.getById(taskId)?.toDomain()

    override suspend fun getAllTasks(): List<Task> =
        taskDao.getAll().map { it.toDomain() }

    override suspend fun getAllPendingTasksWithDueDate(): List<Task> =
        taskDao.getAllPendingWithDueDate().map { it.toDomain() }

    override suspend fun getOverduePendingTasksNotNotified(
        nowEpochMillis: Long,
    ): List<TaskWithDetails> =
        taskDao.getOverduePendingNotNotified(nowEpochMillis).map { it.toDomain() }

    override suspend fun saveTaskWithReminders(
        task: Task,
        reminders: List<TaskReminder>,
    ): Long = database.withTransaction {
        val savedTaskId = if (task.id == 0L) {
            taskDao.insert(task.toEntity())
        } else {
            taskDao.update(task.toEntity())
            task.id
        }

        val existingBySlot = taskReminderDao.getByTaskId(savedTaskId)
            .associateBy { it.kind to it.offsetMinutes }

        val deduplicatedIncoming = reminders
            .map { it.copy(taskId = savedTaskId) }
            .distinctBy { it.kind to it.offsetMinutes }

        val incomingSlots = deduplicatedIncoming.map { it.kind to it.offsetMinutes }.toSet()

        existingBySlot.forEach { (slot, existing) ->
            if (slot !in incomingSlots) {
                taskReminderDao.deleteById(existing.id)
            }
        }

        deduplicatedIncoming.forEach { incoming ->
            val existing = existingBySlot[incoming.kind to incoming.offsetMinutes]
            if (existing != null) {
                taskReminderDao.update(
                    incoming.copy(
                        id = existing.id,
                        taskId = savedTaskId,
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
            } else {
                taskReminderDao.insert(
                    incoming.copy(
                        id = 0L,
                        taskId = savedTaskId,
                        scheduleVersion = 1,
                    ).toEntity(),
                )
            }
        }

        savedTaskId
    }

    override suspend fun upsertTask(task: Task): Long = if (task.id == 0L) {
        taskDao.insert(task.toEntity())
    } else {
        taskDao.update(task.toEntity())
        task.id
    }

    override suspend fun updateTask(task: Task) {
        taskDao.update(task.toEntity())
    }

    override suspend fun markTaskCompleted(
        taskId: Long,
        completedAtMillis: Long,
        updatedAtMillis: Long,
    ) {
        taskDao.markCompleted(
            taskId = taskId,
            completedAtMillis = completedAtMillis,
            updatedAtMillis = updatedAtMillis,
        )
    }

    override suspend fun markTaskPending(taskId: Long, updatedAtMillis: Long) {
        taskDao.markPending(taskId = taskId, updatedAtMillis = updatedAtMillis)
    }

    override suspend fun updateTaskOverdueNotifiedAt(
        taskId: Long,
        notifiedAtMillis: Long?,
        updatedAtMillis: Long,
    ) {
        taskDao.updateOverdueNotifiedAt(
            taskId = taskId,
            notifiedAtMillis = notifiedAtMillis,
            updatedAtMillis = updatedAtMillis,
        )
    }

    override suspend fun updateTaskSnooze(
        taskId: Long,
        snoozedUntilMillis: Long?,
        incrementPostpone: Boolean,
        updatedAtMillis: Long,
    ) {
        taskDao.updateSnooze(
            taskId = taskId,
            snoozedUntilMillis = snoozedUntilMillis,
            postponeDelta = if (incrementPostpone) 1 else 0,
            updatedAtMillis = updatedAtMillis,
        )
    }

    override suspend fun updateTaskDueEpochMillis(
        taskId: Long,
        dueAtEpochMillis: Long?,
        updatedAtMillis: Long,
    ) {
        taskDao.updateDueEpochMillis(
            taskId = taskId,
            dueAtEpochMillis = dueAtEpochMillis,
            updatedAtMillis = updatedAtMillis,
        )
    }

    override suspend fun deleteTask(taskId: Long) {
        taskDao.deleteById(taskId)
    }

    override suspend fun deleteAllUserDataAndReseed() {
        val now = clockProvider.nowMillis()
        database.withTransaction {
            taskReminderDao.deleteAll()
            taskDao.deleteAll()
            categoryDao.deleteAllCustomCategories()
            categoryDao.insertOrIgnore(DefaultCategoriesSeed.toEntities(now))
        }
    }

    override suspend fun <R> runInTransaction(block: suspend () -> R): R =
        database.withTransaction(block)
}
