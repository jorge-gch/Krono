package com.krono.app.domain.model

data class TaskReminder(
    val id: Long = 0L,
    val taskId: Long,
    val kind: ReminderKind,
    val offsetMinutes: Int = 0,
    val triggerAtEpochMillis: Long,
    val status: ReminderStatus = ReminderStatus.SCHEDULED,
    val isPersistent: Boolean = false,
    val repeatIntervalMinutes: Int = DEFAULT_REPEAT_INTERVAL_MINUTES,
    val repeatCount: Int = 0,
    val maxRepeats: Int = DEFAULT_MAX_REPEATS,
    val snoozeCount: Int = 0,
    val scheduleVersion: Int = 1,
    val lastFiredAtEpochMillis: Long? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
) {
    companion object {
        const val DEFAULT_REPEAT_INTERVAL_MINUTES = 15
        const val DEFAULT_MAX_REPEATS = 5
        const val DEFAULT_OVERDUE_GRACE_MINUTES = 15
        val PRESET_BEFORE_OFFSETS = listOf(5, 15, 30, 60)
    }
}
