package com.krono.app.domain.repository

import com.krono.app.domain.model.CalendarTaskIndicator
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskWithDetails
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    fun observeAllTasksWithDetails(): Flow<List<TaskWithDetails>>
    fun observeTaskWithDetails(taskId: Long): Flow<TaskWithDetails?>
    fun observeTasksForDate(date: LocalDate): Flow<List<TaskWithDetails>>
    fun observeCalendarTaskIndicators(
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<List<CalendarTaskIndicator>>
    fun observeCompletedTasksSince(sinceEpochMillis: Long): Flow<List<TaskWithDetails>>
    fun observePendingTasksCount(): Flow<Int>
    fun observeCompletedTasksCount(): Flow<Int>

    suspend fun getTaskWithDetails(taskId: Long): TaskWithDetails?
    suspend fun getTaskById(taskId: Long): Task?
    suspend fun getAllTasks(): List<Task>
    suspend fun getAllPendingTasksWithDueDate(): List<Task>
    suspend fun getOverduePendingTasksNotNotified(nowEpochMillis: Long): List<TaskWithDetails>

    suspend fun saveTaskWithReminders(task: Task, reminders: List<TaskReminder>): Long
    suspend fun upsertTask(task: Task): Long
    suspend fun updateTask(task: Task)
    suspend fun markTaskCompleted(taskId: Long, completedAtMillis: Long, updatedAtMillis: Long)
    suspend fun markTaskPending(taskId: Long, updatedAtMillis: Long)
    suspend fun updateTaskOverdueNotifiedAt(
        taskId: Long,
        notifiedAtMillis: Long?,
        updatedAtMillis: Long,
    )
    suspend fun updateTaskSnooze(
        taskId: Long,
        snoozedUntilMillis: Long?,
        incrementPostpone: Boolean,
        updatedAtMillis: Long,
    )
    suspend fun updateTaskDueEpochMillis(
        taskId: Long,
        dueAtEpochMillis: Long?,
        updatedAtMillis: Long,
    )
    suspend fun deleteTask(taskId: Long)
    suspend fun deleteAllUserDataAndReseed()
    suspend fun <R> runInTransaction(block: suspend () -> R): R
}
