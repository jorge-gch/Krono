package com.krono.app.domain.repository

import com.krono.app.domain.model.BackupPreferencesSnapshot
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import java.time.DayOfWeek
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val preferences: Flow<UserPreferences>
    suspend fun getPreferences(): UserPreferences
    suspend fun updateUserDisplayName(name: String)
    suspend fun updateThemeMode(mode: ThemeMode)
    suspend fun updateUseDynamicColor(enabled: Boolean)
    suspend fun updateNotificationsEnabled(enabled: Boolean)
    suspend fun updateDefaultReminderTime(hour: Int, minute: Int)
    suspend fun updateDefaultReminderOffsets(offsetsMinutes: List<Int>)
    suspend fun updateOverdueNotificationsEnabled(enabled: Boolean)
    suspend fun updateOverdueGraceMinutes(minutes: Int)
    suspend fun updateDefaultSnoozeMinutes(minutes: Int)
    suspend fun updatePersistentRepeatIntervalMinutes(minutes: Int)
    suspend fun updatePersistentMaxRepeats(maxRepeats: Int)
    suspend fun updateAutoPersistentForUrgent(enabled: Boolean)
    suspend fun updateFirstDayOfWeek(dayOfWeek: DayOfWeek)
    suspend fun markNotificationPermissionAsked()
    suspend fun updateExactAlarmBannerDismissedUntil(untilEpochMillis: Long)
    suspend fun updateLastBackupEpochMillis(epochMillis: Long)
    suspend fun applyBackupPreferences(snapshot: BackupPreferencesSnapshot)
    suspend fun clearAllPreferences()
}
