package com.krono.app.domain.usecase.settings

import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import java.time.DayOfWeek
import javax.inject.Inject

class UpdatePreferencesUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
) {

    suspend fun updateUserDisplayName(name: String) {
        settingsRepository.updateUserDisplayName(name)
    }

    suspend fun updateThemeMode(mode: ThemeMode) {
        settingsRepository.updateThemeMode(mode)
    }

    suspend fun updateUseDynamicColor(enabled: Boolean) {
        settingsRepository.updateUseDynamicColor(enabled)
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        settingsRepository.updateNotificationsEnabled(enabled)
        if (!enabled) {
            val (reminderIds, _) = reminderRepository.getActiveReminderIdsAndTaskIds()
            if (reminderIds.isNotEmpty()) {
                reminderScheduler.cancelAlarms(reminderIds)
            }
            notificationDispatcher.cancelAllNotifications()
        }
        reminderScheduler.rescheduleAllPending(REASON_PREFERENCES_UPDATED)
    }

    suspend fun updateDefaultReminderTime(hour: Int, minute: Int) {
        settingsRepository.updateDefaultReminderTime(hour, minute)
        reminderScheduler.rescheduleAllPending(REASON_PREFERENCES_UPDATED)
    }

    suspend fun updateDefaultReminderOffsets(offsetsMinutes: List<Int>) {
        settingsRepository.updateDefaultReminderOffsets(offsetsMinutes)
    }

    suspend fun updateOverdueNotificationsEnabled(enabled: Boolean) {
        settingsRepository.updateOverdueNotificationsEnabled(enabled)
        reminderScheduler.rescheduleAllPending(REASON_PREFERENCES_UPDATED)
    }

    suspend fun updateOverdueGraceMinutes(minutes: Int) {
        settingsRepository.updateOverdueGraceMinutes(minutes)
        reminderScheduler.rescheduleAllPending(REASON_PREFERENCES_UPDATED)
    }

    suspend fun updateDefaultSnoozeMinutes(minutes: Int) {
        settingsRepository.updateDefaultSnoozeMinutes(minutes)
    }

    suspend fun updatePersistentRepeatIntervalMinutes(minutes: Int) {
        settingsRepository.updatePersistentRepeatIntervalMinutes(minutes)
    }

    suspend fun updatePersistentMaxRepeats(maxRepeats: Int) {
        settingsRepository.updatePersistentMaxRepeats(maxRepeats)
    }

    suspend fun updateAutoPersistentForUrgent(enabled: Boolean) {
        settingsRepository.updateAutoPersistentForUrgent(enabled)
    }

    suspend fun updateFirstDayOfWeek(dayOfWeek: DayOfWeek) {
        settingsRepository.updateFirstDayOfWeek(dayOfWeek)
    }

    suspend fun markNotificationPermissionAsked() {
        settingsRepository.markNotificationPermissionAsked()
    }

    suspend fun updateExactAlarmBannerDismissedUntil(untilEpochMillis: Long) {
        settingsRepository.updateExactAlarmBannerDismissedUntil(untilEpochMillis)
    }

    companion object {
        const val REASON_PREFERENCES_UPDATED = "preferences_updated"
    }
}
