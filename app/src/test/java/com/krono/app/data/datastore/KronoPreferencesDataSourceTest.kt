package com.krono.app.data.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.google.common.truth.Truth.assertThat
import com.krono.app.domain.model.BackupPreferencesSnapshot
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class KronoPreferencesDataSourceTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun defaultPreferences_matchContract() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("defaults.preferences_pb") },
        )
        val source = KronoPreferencesDataSource(dataStore)

        val prefs = source.getPreferences()

        assertThat(prefs.userDisplayName).isEmpty()
        assertThat(prefs.themeMode).isEqualTo(ThemeMode.SYSTEM)
        assertThat(prefs.useDynamicColor).isFalse()
        assertThat(prefs.notificationsEnabled).isTrue()
        assertThat(prefs.defaultReminderTime).isEqualTo(LocalTime.of(9, 0))
        assertThat(prefs.defaultReminderOffsetsMinutes).containsExactly(15, 0).inOrder()
        assertThat(prefs.overdueNotificationsEnabled).isTrue()
        assertThat(prefs.overdueGraceMinutes).isEqualTo(15)
        assertThat(prefs.defaultSnoozeMinutes).isEqualTo(10)
        assertThat(prefs.persistentRepeatIntervalMinutes).isEqualTo(15)
        assertThat(prefs.persistentMaxRepeats).isEqualTo(5)
        assertThat(prefs.autoPersistentForUrgent).isTrue()
        assertThat(prefs.firstDayOfWeek).isEqualTo(DayOfWeek.MONDAY)
        assertThat(prefs.notificationPermissionAskedOnce).isFalse()
        assertThat(prefs.exactAlarmBannerDismissedUntilMillis).isEqualTo(0L)
        assertThat(prefs.lastBackupEpochMillis).isEqualTo(0L)
    }

    @Test
    fun updatePreferences_persistsValuesAndSupportsSaturdaySundayMonday() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("updates.preferences_pb") },
        )
        val source = KronoPreferencesDataSource(dataStore)

        source.updateUserDisplayName("  Jorge  ")
        source.updateThemeMode(ThemeMode.DARK)
        source.updateUseDynamicColor(true)
        source.updateNotificationsEnabled(false)
        source.updateDefaultReminderTime(hour = 8, minute = 30)
        source.updateDefaultReminderOffsets(listOf(60, 15, 0))
        source.updateOverdueNotificationsEnabled(false)
        source.updateOverdueGraceMinutes(20)
        source.updateDefaultSnoozeMinutes(10)
        source.updatePersistentRepeatIntervalMinutes(10)
        source.updatePersistentMaxRepeats(3)
        source.updateAutoPersistentForUrgent(false)
        source.updateFirstDayOfWeek(DayOfWeek.SATURDAY)

        val updated = source.getPreferences()
        assertThat(updated.userDisplayName).isEqualTo("Jorge")
        assertThat(updated.themeMode).isEqualTo(ThemeMode.DARK)
        assertThat(updated.useDynamicColor).isTrue()
        assertThat(updated.notificationsEnabled).isFalse()
        assertThat(updated.defaultReminderTime).isEqualTo(LocalTime.of(8, 30))
        assertThat(updated.defaultReminderOffsetsMinutes).containsExactly(60, 15, 0).inOrder()
        assertThat(updated.overdueNotificationsEnabled).isFalse()
        assertThat(updated.overdueGraceMinutes).isEqualTo(20)
        assertThat(updated.persistentRepeatIntervalMinutes).isEqualTo(10)
        assertThat(updated.persistentMaxRepeats).isEqualTo(3)
        assertThat(updated.autoPersistentForUrgent).isFalse()
        assertThat(updated.firstDayOfWeek).isEqualTo(DayOfWeek.SATURDAY)

        // Empty offsets list is preserved as empty (not default)
        source.updateDefaultReminderOffsets(emptyList())
        assertThat(source.getPreferences().defaultReminderOffsetsMinutes).isEmpty()

        // Unsupported day falls back safely to MONDAY
        source.updateFirstDayOfWeek(DayOfWeek.WEDNESDAY)
        assertThat(source.getPreferences().firstDayOfWeek).isEqualTo(DayOfWeek.MONDAY)
    }

    @Test
    fun applyBackupPreferences_preservesDeviceLocalFlags() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("backup.preferences_pb") },
        )
        val source = KronoPreferencesDataSource(dataStore)

        source.markNotificationPermissionAsked()
        source.updateExactAlarmBannerDismissedUntil(9_876_543L)
        source.updateLastBackupEpochMillis(1_234_567L)

        source.applyBackupPreferences(
            BackupPreferencesSnapshot(
                userDisplayName = "Ana",
                themeMode = ThemeMode.LIGHT,
                useDynamicColor = true,
                notificationsEnabled = true,
                defaultReminderHour = 7,
                defaultReminderMinute = 45,
                defaultReminderOffsetsMinutes = listOf(30, 5),
                overdueNotificationsEnabled = true,
                overdueGraceMinutes = 10,
                defaultSnoozeMinutes = 10,
                persistentRepeatIntervalMinutes = 20,
                persistentMaxRepeats = 4,
                autoPersistentForUrgent = false,
                firstDayOfWeek = DayOfWeek.SUNDAY,
            ),
        )

        val prefs = source.getPreferences()
        assertThat(prefs.userDisplayName).isEqualTo("Ana")
        assertThat(prefs.themeMode).isEqualTo(ThemeMode.LIGHT)
        assertThat(prefs.defaultReminderTime).isEqualTo(LocalTime.of(7, 45))
        assertThat(prefs.firstDayOfWeek).isEqualTo(DayOfWeek.SUNDAY)
        // Device-local flags MUST remain untouched
        assertThat(prefs.notificationPermissionAskedOnce).isTrue()
        assertThat(prefs.exactAlarmBannerDismissedUntilMillis).isEqualTo(9_876_543L)
        assertThat(prefs.lastBackupEpochMillis).isEqualTo(1_234_567L)

        // Clear restores all defaults
        source.clearAllPreferences()
        assertThat(source.getPreferences()).isEqualTo(UserPreferences())
    }
}
