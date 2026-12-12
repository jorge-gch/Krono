package com.krono.app.data.datastore

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

object PreferencesKeys {
    // Portable user preferences (included in JSON backup)
    val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    val DEFAULT_REMINDER_HOUR = intPreferencesKey("default_reminder_hour")
    val DEFAULT_REMINDER_MINUTE = intPreferencesKey("default_reminder_minute")
    val DEFAULT_REMINDER_OFFSETS_CSV = stringPreferencesKey("default_reminder_offsets_csv")
    val OVERDUE_NOTIFICATIONS_ENABLED = booleanPreferencesKey("overdue_notifications_enabled")
    val OVERDUE_GRACE_MINUTES = intPreferencesKey("overdue_grace_minutes")
    val DEFAULT_SNOOZE_MINUTES = intPreferencesKey("default_snooze_minutes")
    val PERSISTENT_REPEAT_INTERVAL_MINUTES = intPreferencesKey("persistent_repeat_interval_minutes")
    val PERSISTENT_MAX_REPEATS = intPreferencesKey("persistent_max_repeats")
    val AUTO_PERSISTENT_FOR_URGENT = booleanPreferencesKey("auto_persistent_for_urgent")
    val FIRST_DAY_OF_WEEK = stringPreferencesKey("first_day_of_week")

    // Device-local flags (excluded from JSON export and never overwritten on import)
    val NOTIFICATION_PERMISSION_ASKED_ONCE = booleanPreferencesKey("notification_permission_asked_once")
    val EXACT_ALARM_BANNER_DISMISSED_UNTIL = longPreferencesKey("exact_alarm_banner_dismissed_until")
    val LAST_BACKUP_EPOCH_MILLIS = longPreferencesKey("last_backup_epoch_millis")
}
