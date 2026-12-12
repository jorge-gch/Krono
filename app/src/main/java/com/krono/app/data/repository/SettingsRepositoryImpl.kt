package com.krono.app.data.repository

import com.krono.app.data.datastore.KronoPreferencesDataSource
import com.krono.app.domain.model.BackupPreferencesSnapshot
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import java.time.DayOfWeek
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val preferencesDataSource: KronoPreferencesDataSource,
) : SettingsRepository {

    override val preferences: Flow<UserPreferences> = preferencesDataSource.preferences

    override suspend fun getPreferences(): UserPreferences =
        preferencesDataSource.getPreferences()

    override suspend fun updateUserDisplayName(name: String) =
        preferencesDataSource.updateUserDisplayName(name)

    override suspend fun updateThemeMode(mode: ThemeMode) =
        preferencesDataSource.updateThemeMode(mode)

    override suspend fun updateUseDynamicColor(enabled: Boolean) =
        preferencesDataSource.updateUseDynamicColor(enabled)

    override suspend fun updateNotificationsEnabled(enabled: Boolean) =
        preferencesDataSource.updateNotificationsEnabled(enabled)

    override suspend fun updateDefaultReminderTime(hour: Int, minute: Int) =
        preferencesDataSource.updateDefaultReminderTime(hour, minute)

    override suspend fun updateDefaultReminderOffsets(offsetsMinutes: List<Int>) =
        preferencesDataSource.updateDefaultReminderOffsets(offsetsMinutes)

    override suspend fun updateOverdueNotificationsEnabled(enabled: Boolean) =
        preferencesDataSource.updateOverdueNotificationsEnabled(enabled)

    override suspend fun updateOverdueGraceMinutes(minutes: Int) =
        preferencesDataSource.updateOverdueGraceMinutes(minutes)

    override suspend fun updateDefaultSnoozeMinutes(minutes: Int) =
        preferencesDataSource.updateDefaultSnoozeMinutes(minutes)

    override suspend fun updatePersistentRepeatIntervalMinutes(minutes: Int) =
        preferencesDataSource.updatePersistentRepeatIntervalMinutes(minutes)

    override suspend fun updatePersistentMaxRepeats(maxRepeats: Int) =
        preferencesDataSource.updatePersistentMaxRepeats(maxRepeats)

    override suspend fun updateAutoPersistentForUrgent(enabled: Boolean) =
        preferencesDataSource.updateAutoPersistentForUrgent(enabled)

    override suspend fun updateFirstDayOfWeek(dayOfWeek: DayOfWeek) =
        preferencesDataSource.updateFirstDayOfWeek(dayOfWeek)

    override suspend fun markNotificationPermissionAsked() =
        preferencesDataSource.markNotificationPermissionAsked()

    override suspend fun updateExactAlarmBannerDismissedUntil(untilEpochMillis: Long) =
        preferencesDataSource.updateExactAlarmBannerDismissedUntil(untilEpochMillis)

    override suspend fun updateLastBackupEpochMillis(epochMillis: Long) =
        preferencesDataSource.updateLastBackupEpochMillis(epochMillis)

    override suspend fun applyBackupPreferences(snapshot: BackupPreferencesSnapshot) =
        preferencesDataSource.applyBackupPreferences(snapshot)

    override suspend fun clearAllPreferences() =
        preferencesDataSource.clearAllPreferences()
}
