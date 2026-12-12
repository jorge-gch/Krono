package com.krono.app.domain.model

import java.time.DayOfWeek
import java.time.LocalTime

data class UserPreferences(
    val userDisplayName: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val defaultReminderHour: Int = DEFAULT_REMINDER_HOUR,
    val defaultReminderMinute: Int = DEFAULT_REMINDER_MINUTE,
    val defaultReminderOffsetsMinutes: List<Int> = DEFAULT_REMINDER_OFFSETS,
    val overdueNotificationsEnabled: Boolean = true,
    val overdueGraceMinutes: Int = DEFAULT_OVERDUE_GRACE_MINUTES,
    val defaultSnoozeMinutes: Int = DEFAULT_SNOOZE_MINUTES,
    val persistentRepeatIntervalMinutes: Int = DEFAULT_PERSISTENT_REPEAT_MINUTES,
    val persistentMaxRepeats: Int = DEFAULT_PERSISTENT_MAX_REPEATS,
    val autoPersistentForUrgent: Boolean = true,
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    val notificationPermissionAskedOnce: Boolean = false,
    val exactAlarmBannerDismissedUntilMillis: Long = 0L,
    val lastBackupEpochMillis: Long = 0L,
) {
    val defaultReminderTime: LocalTime
        get() = LocalTime.of(
            defaultReminderHour.coerceIn(0, 23),
            defaultReminderMinute.coerceIn(0, 59),
        )

    companion object {
        const val DEFAULT_REMINDER_HOUR = 9
        const val DEFAULT_REMINDER_MINUTE = 0
        val DEFAULT_REMINDER_OFFSETS = listOf(15, 0)
        const val DEFAULT_OVERDUE_GRACE_MINUTES = 15
        const val DEFAULT_SNOOZE_MINUTES = 10
        const val DEFAULT_PERSISTENT_REPEAT_MINUTES = 15
        const val DEFAULT_PERSISTENT_MAX_REPEATS = 5
        val SUPPORTED_FIRST_DAYS_OF_WEEK = listOf(
            DayOfWeek.MONDAY,
            DayOfWeek.SUNDAY,
            DayOfWeek.SATURDAY,
        )
    }
}
