package com.krono.app.domain.usecase.reminder

import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import javax.inject.Inject

class ReconcileRemindersUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val reminderRepository: ReminderRepository,
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
    private val clockProvider: ClockProvider,
) {

    suspend operator fun invoke() {
        clockProvider.refresh()
        val preferences = settingsRepository.getPreferences()
        val nowMillis = clockProvider.nowMillis()
        val zoneId = clockProvider.zoneId()

        if (!preferences.notificationsEnabled) {
            val (activeReminderIds, _) = reminderRepository.getActiveReminderIdsAndTaskIds()
            if (activeReminderIds.isNotEmpty()) {
                reminderScheduler.cancelAlarms(activeReminderIds)
            }
            notificationDispatcher.cancelAllNotifications()
            return
        }

        val (orphanAlarmIds, orphanTaskIds) = cleanupOrphanedScheduledReminders(nowMillis)
        if (orphanAlarmIds.isNotEmpty()) {
            reminderScheduler.cancelAlarms(orphanAlarmIds)
        }
        if (orphanTaskIds.isNotEmpty()) {
            notificationDispatcher.cancelTaskNotifications(orphanTaskIds)
        }

        val sweep = RescheduleAllRemindersUseCase.processMissedAndOverdueReminders(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            preferences = preferences,
            nowMillis = nowMillis,
            zoneId = zoneId,
        )

        if (sweep.cancelledAlarmIds.isNotEmpty()) {
            reminderScheduler.cancelAlarms(sweep.cancelledAlarmIds)
        }
        if (sweep.cancelledTaskNotificationIds.isNotEmpty()) {
            notificationDispatcher.cancelTaskNotifications(sweep.cancelledTaskNotificationIds)
        }

        RescheduleAllRemindersUseCase.dispatchSweepNotifications(
            notificationDispatcher = notificationDispatcher,
            sweep = sweep,
        )

        reminderScheduler.syncWindow()
    }

    private suspend fun cleanupOrphanedScheduledReminders(
        nowMillis: Long,
    ): Pair<List<Long>, List<Long>> = taskRepository.runInTransaction {
        val scheduled = reminderRepository.getAllScheduledReminders()
        val scheduledByTask = scheduled.groupBy { it.taskId }
        val orphanReminderIds = mutableListOf<Long>()
        val orphanTaskIds = mutableListOf<Long>()

        scheduledByTask.forEach { (taskId, reminders) ->
            val task = taskRepository.getTaskById(taskId)
            if (task == null || task.status != TaskStatus.PENDING) {
                reminderRepository.markRemindersCancelledForTask(taskId, nowMillis)
                orphanReminderIds += reminders.map { it.id }
                orphanTaskIds += taskId
            }
        }

        orphanReminderIds to orphanTaskIds
    }
}
