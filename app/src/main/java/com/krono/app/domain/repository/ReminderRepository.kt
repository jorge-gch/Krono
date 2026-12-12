package com.krono.app.domain.repository

import com.krono.app.domain.model.TaskReminder
import kotlinx.coroutines.flow.Flow

interface ReminderRepository {
    fun observeRemindersForTask(taskId: Long): Flow<List<TaskReminder>>
    suspend fun getRemindersForTask(taskId: Long): List<TaskReminder>
    suspend fun getReminderById(reminderId: Long): TaskReminder?
    suspend fun getAllReminders(): List<TaskReminder>
    suspend fun getAllScheduledReminders(): List<TaskReminder>
    suspend fun getUpcomingScheduledReminders(
        limit: Int,
        maxTriggerEpochMillis: Long,
    ): List<TaskReminder>
    suspend fun getDueOrPastScheduledReminders(nowEpochMillis: Long): List<TaskReminder>
    suspend fun getScheduledReminderIdsForTask(taskId: Long): List<Long>
    suspend fun getActiveReminderIdsAndTaskIds(): Pair<List<Long>, List<Long>>
    suspend fun hasActivePersistentReminder(taskId: Long): Boolean

    suspend fun upsertReminder(reminder: TaskReminder): Long
    suspend fun replaceRemindersForTask(taskId: Long, reminders: List<TaskReminder>): List<Long>

    suspend fun markFiredIfScheduled(
        reminderId: Long,
        expectedVersion: Int,
        firedAtMillis: Long,
    ): Boolean

    suspend fun reschedulePersistentRepeatIfScheduled(
        reminderId: Long,
        expectedVersion: Int,
        nextTriggerMillis: Long,
        firedAtMillis: Long,
    ): Boolean

    suspend fun snoozeReminder(
        reminderId: Long,
        snoozeUntilMillis: Long,
        inheritedPersistent: Boolean,
        repeatIntervalMinutes: Int,
        maxRepeats: Int,
        updatedAtMillis: Long,
    )

    suspend fun markRemindersDismissed(reminderIds: List<Long>, updatedAtMillis: Long)
    suspend fun markRemindersCancelledForTask(taskId: Long, updatedAtMillis: Long)
    suspend fun restoreFutureCancelledRemindersForTask(
        taskId: Long,
        nowEpochMillis: Long,
        updatedAtMillis: Long,
    ): Int
    suspend fun updateTriggerTimeAndBumpVersion(
        reminderId: Long,
        triggerAtEpochMillis: Long,
        updatedAtMillis: Long,
    )
    suspend fun deleteRemindersForTask(taskId: Long)
}
