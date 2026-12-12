package com.krono.app.domain.model

import java.time.DayOfWeek

data class BackupPreferencesSnapshot(
    val userDisplayName: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val defaultReminderHour: Int = UserPreferences.DEFAULT_REMINDER_HOUR,
    val defaultReminderMinute: Int = UserPreferences.DEFAULT_REMINDER_MINUTE,
    val defaultReminderOffsetsMinutes: List<Int> = UserPreferences.DEFAULT_REMINDER_OFFSETS,
    val overdueNotificationsEnabled: Boolean = true,
    val overdueGraceMinutes: Int = UserPreferences.DEFAULT_OVERDUE_GRACE_MINUTES,
    val defaultSnoozeMinutes: Int = UserPreferences.DEFAULT_SNOOZE_MINUTES,
    val persistentRepeatIntervalMinutes: Int = UserPreferences.DEFAULT_PERSISTENT_REPEAT_MINUTES,
    val persistentMaxRepeats: Int = UserPreferences.DEFAULT_PERSISTENT_MAX_REPEATS,
    val autoPersistentForUrgent: Boolean = true,
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
)

data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val appVersion: String,
    val exportedAtEpochMillis: Long,
    val exportZoneId: String,
    val preferences: BackupPreferencesSnapshot,
    val categories: List<Category>,
    val tasks: List<Task>,
    val reminders: List<TaskReminder>,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val MAX_BACKUP_BYTES = 20L * 1024L * 1024L
    }
}

data class BackupImportSummary(
    val categoriesImported: Int,
    val tasksImported: Int,
    val remindersScheduled: Int,
)
