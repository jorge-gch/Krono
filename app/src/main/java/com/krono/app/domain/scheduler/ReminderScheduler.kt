package com.krono.app.domain.scheduler

interface ReminderScheduler {
    suspend fun syncWindow()
    suspend fun rescheduleAllPending(reason: String = "manual")
    fun cancelAlarm(reminderId: Long)
    fun cancelAlarms(reminderIds: Collection<Long>)
    fun cancelAllScheduledWork()
}
