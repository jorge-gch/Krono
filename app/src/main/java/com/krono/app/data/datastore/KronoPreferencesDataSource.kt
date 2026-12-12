package com.krono.app.data.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.krono.app.domain.model.BackupPreferencesSnapshot
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import java.io.IOException
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Singleton
class KronoPreferencesDataSource @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    val preferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map(::mapPreferences)

    suspend fun getPreferences(): UserPreferences = preferences.first()

    suspend fun updateUserDisplayName(name: String) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.USER_DISPLAY_NAME] = name.trim()
        }
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.THEME_MODE] = mode.name
        }
    }

    suspend fun updateUseDynamicColor(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.USE_DYNAMIC_COLOR] = enabled
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun updateDefaultReminderTime(hour: Int, minute: Int) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.DEFAULT_REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[PreferencesKeys.DEFAULT_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun updateDefaultReminderOffsets(offsetsMinutes: List<Int>) {
        val sanitized = offsetsMinutes.filter { it >= 0 }.distinct()
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.DEFAULT_REMINDER_OFFSETS_CSV] = sanitized.joinToString(",")
        }
    }

    suspend fun updateOverdueNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.OVERDUE_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun updateOverdueGraceMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.OVERDUE_GRACE_MINUTES] = minutes.coerceIn(1, 180)
        }
    }

    suspend fun updateDefaultSnoozeMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.DEFAULT_SNOOZE_MINUTES] = minutes.coerceIn(1, 120)
        }
    }

    suspend fun updatePersistentRepeatIntervalMinutes(minutes: Int) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.PERSISTENT_REPEAT_INTERVAL_MINUTES] = minutes.coerceIn(5, 120)
        }
    }

    suspend fun updatePersistentMaxRepeats(maxRepeats: Int) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.PERSISTENT_MAX_REPEATS] = maxRepeats.coerceIn(1, 20)
        }
    }

    suspend fun updateAutoPersistentForUrgent(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.AUTO_PERSISTENT_FOR_URGENT] = enabled
        }
    }

    suspend fun updateFirstDayOfWeek(dayOfWeek: DayOfWeek) {
        val safeDay = if (dayOfWeek in UserPreferences.SUPPORTED_FIRST_DAYS_OF_WEEK) {
            dayOfWeek
        } else {
            DayOfWeek.MONDAY
        }
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.FIRST_DAY_OF_WEEK] = safeDay.name
        }
    }

    suspend fun markNotificationPermissionAsked() {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.NOTIFICATION_PERMISSION_ASKED_ONCE] = true
        }
    }

    suspend fun updateExactAlarmBannerDismissedUntil(untilEpochMillis: Long) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.EXACT_ALARM_BANNER_DISMISSED_UNTIL] = untilEpochMillis.coerceAtLeast(0L)
        }
    }

    suspend fun updateLastBackupEpochMillis(epochMillis: Long) {
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.LAST_BACKUP_EPOCH_MILLIS] = epochMillis.coerceAtLeast(0L)
        }
    }

    /**
     * Applies only portable preferences from a backup snapshot.
     * Explicitly preserves device-local flags (`notification_permission_asked_once`,
     * `exact_alarm_banner_dismissed_until`, `last_backup_epoch_millis`).
     */
    suspend fun applyBackupPreferences(snapshot: BackupPreferencesSnapshot) {
        val safeFirstDay = if (snapshot.firstDayOfWeek in UserPreferences.SUPPORTED_FIRST_DAYS_OF_WEEK) {
            snapshot.firstDayOfWeek
        } else {
            DayOfWeek.MONDAY
        }
        dataStore.edit { prefs ->
            prefs[PreferencesKeys.USER_DISPLAY_NAME] = snapshot.userDisplayName.trim()
            prefs[PreferencesKeys.THEME_MODE] = snapshot.themeMode.name
            prefs[PreferencesKeys.USE_DYNAMIC_COLOR] = snapshot.useDynamicColor
            prefs[PreferencesKeys.NOTIFICATIONS_ENABLED] = snapshot.notificationsEnabled
            prefs[PreferencesKeys.DEFAULT_REMINDER_HOUR] = snapshot.defaultReminderHour.coerceIn(0, 23)
            prefs[PreferencesKeys.DEFAULT_REMINDER_MINUTE] = snapshot.defaultReminderMinute.coerceIn(0, 59)
            prefs[PreferencesKeys.DEFAULT_REMINDER_OFFSETS_CSV] =
                snapshot.defaultReminderOffsetsMinutes.filter { it >= 0 }.distinct().joinToString(",")
            prefs[PreferencesKeys.OVERDUE_NOTIFICATIONS_ENABLED] = snapshot.overdueNotificationsEnabled
            prefs[PreferencesKeys.OVERDUE_GRACE_MINUTES] = snapshot.overdueGraceMinutes.coerceIn(1, 180)
            prefs[PreferencesKeys.DEFAULT_SNOOZE_MINUTES] = snapshot.defaultSnoozeMinutes.coerceIn(1, 120)
            prefs[PreferencesKeys.PERSISTENT_REPEAT_INTERVAL_MINUTES] =
                snapshot.persistentRepeatIntervalMinutes.coerceIn(5, 120)
            prefs[PreferencesKeys.PERSISTENT_MAX_REPEATS] = snapshot.persistentMaxRepeats.coerceIn(1, 20)
            prefs[PreferencesKeys.AUTO_PERSISTENT_FOR_URGENT] = snapshot.autoPersistentForUrgent
            prefs[PreferencesKeys.FIRST_DAY_OF_WEEK] = safeFirstDay.name
        }
    }

    suspend fun clearAllPreferences() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun mapPreferences(prefs: Preferences): UserPreferences {
        val rawOffsets = prefs[PreferencesKeys.DEFAULT_REMINDER_OFFSETS_CSV]
        val offsets = if (rawOffsets == null) {
            UserPreferences.DEFAULT_REMINDER_OFFSETS
        } else {
            parseOffsetsCsv(rawOffsets)
        }
        return UserPreferences(
            userDisplayName = prefs[PreferencesKeys.USER_DISPLAY_NAME].orEmpty(),
            themeMode = prefs[PreferencesKeys.THEME_MODE]?.let(ThemeMode::fromName) ?: ThemeMode.SYSTEM,
            useDynamicColor = prefs[PreferencesKeys.USE_DYNAMIC_COLOR] ?: false,
            notificationsEnabled = prefs[PreferencesKeys.NOTIFICATIONS_ENABLED] ?: true,
            defaultReminderHour = (prefs[PreferencesKeys.DEFAULT_REMINDER_HOUR]
                ?: UserPreferences.DEFAULT_REMINDER_HOUR).coerceIn(0, 23),
            defaultReminderMinute = (prefs[PreferencesKeys.DEFAULT_REMINDER_MINUTE]
                ?: UserPreferences.DEFAULT_REMINDER_MINUTE).coerceIn(0, 59),
            defaultReminderOffsetsMinutes = offsets,
            overdueNotificationsEnabled = prefs[PreferencesKeys.OVERDUE_NOTIFICATIONS_ENABLED] ?: true,
            overdueGraceMinutes = (prefs[PreferencesKeys.OVERDUE_GRACE_MINUTES]
                ?: UserPreferences.DEFAULT_OVERDUE_GRACE_MINUTES).coerceIn(1, 180),
            defaultSnoozeMinutes = (prefs[PreferencesKeys.DEFAULT_SNOOZE_MINUTES]
                ?: UserPreferences.DEFAULT_SNOOZE_MINUTES).coerceIn(1, 120),
            persistentRepeatIntervalMinutes = (prefs[PreferencesKeys.PERSISTENT_REPEAT_INTERVAL_MINUTES]
                ?: UserPreferences.DEFAULT_PERSISTENT_REPEAT_MINUTES).coerceIn(5, 120),
            persistentMaxRepeats = (prefs[PreferencesKeys.PERSISTENT_MAX_REPEATS]
                ?: UserPreferences.DEFAULT_PERSISTENT_MAX_REPEATS).coerceIn(1, 20),
            autoPersistentForUrgent = prefs[PreferencesKeys.AUTO_PERSISTENT_FOR_URGENT] ?: true,
            firstDayOfWeek = parseFirstDayOfWeek(prefs[PreferencesKeys.FIRST_DAY_OF_WEEK]),
            notificationPermissionAskedOnce = prefs[PreferencesKeys.NOTIFICATION_PERMISSION_ASKED_ONCE] ?: false,
            exactAlarmBannerDismissedUntilMillis = prefs[PreferencesKeys.EXACT_ALARM_BANNER_DISMISSED_UNTIL] ?: 0L,
            lastBackupEpochMillis = prefs[PreferencesKeys.LAST_BACKUP_EPOCH_MILLIS] ?: 0L,
        )
    }

    private fun parseOffsetsCsv(csv: String): List<Int> {
        if (csv.isBlank()) return emptyList()
        return csv.split(",")
            .mapNotNull { token -> token.trim().toIntOrNull()?.takeIf { it >= 0 } }
            .distinct()
    }

    private fun parseFirstDayOfWeek(raw: String?): DayOfWeek {
        if (raw.isNullOrBlank()) return DayOfWeek.MONDAY
        val parsed = runCatching { DayOfWeek.valueOf(raw.trim().uppercase()) }.getOrNull()
        return if (parsed != null && parsed in UserPreferences.SUPPORTED_FIRST_DAYS_OF_WEEK) {
            parsed
        } else {
            DayOfWeek.MONDAY
        }
    }
}
