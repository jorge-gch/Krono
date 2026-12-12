package com.krono.app.domain.usecase.settings

import com.krono.app.core.common.AppResult
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class ClearAllDataUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val reminderRepository: ReminderRepository,
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
) {

    suspend operator fun invoke(): AppResult<Unit> = try {
        // Strict order: 1) Read active IDs BEFORE Room wipe
        val (activeReminderIds, activeTaskIds) = reminderRepository.getActiveReminderIdsAndTaskIds()

        // 2) Cancel OS alarms, active notifications, and scheduled WorkManager jobs
        if (activeReminderIds.isNotEmpty()) {
            reminderScheduler.cancelAlarms(activeReminderIds)
        }
        if (activeTaskIds.isNotEmpty()) {
            notificationDispatcher.cancelTaskNotifications(activeTaskIds)
        }
        notificationDispatcher.cancelAllNotifications()
        reminderScheduler.cancelAllScheduledWork()

        // 3) Wipe tasks, reminders, custom categories (re-seeding the 6 defaults) & clear DataStore
        taskRepository.deleteAllUserDataAndReseed()
        settingsRepository.clearAllPreferences()

        AppResult.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Error("No se pudieron eliminar todos los datos.", e)
    }
}
