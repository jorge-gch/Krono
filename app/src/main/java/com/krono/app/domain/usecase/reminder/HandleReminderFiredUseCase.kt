package com.krono.app.domain.usecase.reminder

import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import javax.inject.Inject

enum class ReminderFireOutcome {
    FIRED_NORMAL,
    FIRED_PERSISTENT_REPEAT_SCHEDULED,
    FIRED_PERSISTENT_FINAL,
    FIRED_OVERDUE,
    SKIPPED_NOTIFICATIONS_DISABLED,
    SKIPPED_TASK_MISSING_OR_COMPLETED,
    SKIPPED_REMINDER_MISSING_OR_STALE,
    SKIPPED_OVERDUE_SUPPRESSED_BY_PERSISTENT,
    SKIPPED_OVERDUE_ALREADY_NOTIFIED,
    RESCHEDULED_CLOCK_MOVED_BACKWARD,
}

class HandleReminderFiredUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val reminderRepository: ReminderRepository,
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
    private val clockProvider: ClockProvider,
) {

    suspend operator fun invoke(
        reminderId: Long,
        expectedScheduleVersion: Int,
    ): ReminderFireOutcome {
        val preferences = settingsRepository.getPreferences()
        if (!preferences.notificationsEnabled) {
            return ReminderFireOutcome.SKIPPED_NOTIFICATIONS_DISABLED
        }

        val nowMillis = clockProvider.nowMillis()
        val txResult = taskRepository.runInTransaction {
            val reminder = reminderRepository.getReminderById(reminderId)
                ?: return@runInTransaction FireTxResult(
                    outcome = ReminderFireOutcome.SKIPPED_REMINDER_MISSING_OR_STALE,
                )

            if (reminder.status != ReminderStatus.SCHEDULED ||
                reminder.scheduleVersion != expectedScheduleVersion
            ) {
                return@runInTransaction FireTxResult(
                    outcome = ReminderFireOutcome.SKIPPED_REMINDER_MISSING_OR_STALE,
                )
            }

            val taskWithDetails = taskRepository.getTaskWithDetails(reminder.taskId)
            if (taskWithDetails == null || taskWithDetails.task.status != TaskStatus.PENDING) {
                if (taskWithDetails != null) {
                    reminderRepository.markRemindersCancelledForTask(reminder.taskId, nowMillis)
                }
                return@runInTransaction FireTxResult(
                    outcome = ReminderFireOutcome.SKIPPED_TASK_MISSING_OR_COMPLETED,
                )
            }

            if (nowMillis < reminder.triggerAtEpochMillis - EARLY_FIRE_TOLERANCE_MILLIS) {
                return@runInTransaction FireTxResult(
                    outcome = ReminderFireOutcome.RESCHEDULED_CLOCK_MOVED_BACKWARD,
                )
            }

            val task = taskWithDetails.task
            if (reminder.kind == ReminderKind.OVERDUE) {
                if (!preferences.overdueNotificationsEnabled || task.overdueNotifiedAtMillis != null) {
                    reminderRepository.markRemindersDismissed(listOf(reminder.id), nowMillis)
                    return@runInTransaction FireTxResult(
                        outcome = ReminderFireOutcome.SKIPPED_OVERDUE_ALREADY_NOTIFIED,
                    )
                }
                if (reminderRepository.hasActivePersistentReminder(reminder.taskId)) {
                    reminderRepository.markRemindersDismissed(listOf(reminder.id), nowMillis)
                    return@runInTransaction FireTxResult(
                        outcome = ReminderFireOutcome.SKIPPED_OVERDUE_SUPPRESSED_BY_PERSISTENT,
                    )
                }
            }

            val isOverdueState = reminder.kind == ReminderKind.OVERDUE ||
                (task.dueAtEpochMillis != null &&
                    reminder.kind != ReminderKind.BEFORE_DUE &&
                    ((reminder.repeatCount > 0 && nowMillis > task.dueAtEpochMillis) ||
                        nowMillis >= task.dueAtEpochMillis + AT_DUE_LATENESS_TOLERANCE_MILLIS))

            val shouldScheduleNextRepeat = reminder.isPersistent &&
                reminder.repeatCount < reminder.maxRepeats

            if (shouldScheduleNextRepeat) {
                val intervalMinutes = reminder.repeatIntervalMinutes.coerceAtLeast(1)
                val nextTriggerMillis = nowMillis + intervalMinutes * MILLIS_PER_MINUTE
                val wonCas = reminderRepository.reschedulePersistentRepeatIfScheduled(
                    reminderId = reminder.id,
                    expectedVersion = expectedScheduleVersion,
                    nextTriggerMillis = nextTriggerMillis,
                    firedAtMillis = nowMillis,
                )
                if (!wonCas) {
                    return@runInTransaction FireTxResult(
                        outcome = ReminderFireOutcome.SKIPPED_REMINDER_MISSING_OR_STALE,
                    )
                }
                if (isOverdueState && task.overdueNotifiedAtMillis == null) {
                    taskRepository.updateTaskOverdueNotifiedAt(
                        taskId = task.id,
                        notifiedAtMillis = nowMillis,
                        updatedAtMillis = nowMillis,
                    )
                }
                FireTxResult(
                    outcome = ReminderFireOutcome.FIRED_PERSISTENT_REPEAT_SCHEDULED,
                    taskWithDetails = taskWithDetails,
                    reminderForDisplay = reminder.copy(
                        lastFiredAtEpochMillis = nowMillis,
                    ),
                    isOverdueState = isOverdueState,
                )
            } else {
                val wonCas = reminderRepository.markFiredIfScheduled(
                    reminderId = reminder.id,
                    expectedVersion = expectedScheduleVersion,
                    firedAtMillis = nowMillis,
                )
                if (!wonCas) {
                    return@runInTransaction FireTxResult(
                        outcome = ReminderFireOutcome.SKIPPED_REMINDER_MISSING_OR_STALE,
                    )
                }
                if ((reminder.kind == ReminderKind.OVERDUE || isOverdueState) &&
                    task.overdueNotifiedAtMillis == null
                ) {
                    taskRepository.updateTaskOverdueNotifiedAt(
                        taskId = task.id,
                        notifiedAtMillis = nowMillis,
                        updatedAtMillis = nowMillis,
                    )
                }
                val outcome = when {
                    reminder.kind == ReminderKind.OVERDUE -> ReminderFireOutcome.FIRED_OVERDUE
                    reminder.isPersistent -> ReminderFireOutcome.FIRED_PERSISTENT_FINAL
                    else -> ReminderFireOutcome.FIRED_NORMAL
                }
                FireTxResult(
                    outcome = outcome,
                    taskWithDetails = taskWithDetails,
                    reminderForDisplay = reminder.copy(
                        status = ReminderStatus.FIRED,
                        lastFiredAtEpochMillis = nowMillis,
                    ),
                    isOverdueState = isOverdueState,
                )
            }
        }

        when (txResult.outcome) {
            ReminderFireOutcome.FIRED_NORMAL,
            ReminderFireOutcome.FIRED_PERSISTENT_REPEAT_SCHEDULED,
            ReminderFireOutcome.FIRED_PERSISTENT_FINAL,
            ReminderFireOutcome.FIRED_OVERDUE,
            -> {
                val details = txResult.taskWithDetails
                val reminderToShow = txResult.reminderForDisplay
                if (details != null && reminderToShow != null) {
                    notificationDispatcher.showTaskReminder(
                        taskWithDetails = details,
                        reminder = reminderToShow,
                        isOverdueState = txResult.isOverdueState,
                    )
                }
                reminderScheduler.syncWindow()
            }

            ReminderFireOutcome.RESCHEDULED_CLOCK_MOVED_BACKWARD -> {
                reminderScheduler.syncWindow()
            }

            else -> Unit
        }

        return txResult.outcome
    }

    /**
     * Handles user swipe-dismiss (`deleteIntent`) on a notification.
     * For persistent reminders with an active repeat scheduled, swiping on Android 14+
     * must NOT cancel the upcoming repeat; only non-persistent or finished reminders
     * transition to [ReminderStatus.DISMISSED].
     */
    suspend fun handleNotificationDismissed(reminderId: Long) {
        val reminder = reminderRepository.getReminderById(reminderId) ?: return
        if (reminder.isPersistent && reminder.status == ReminderStatus.SCHEDULED) {
            return
        }
        if (reminder.status == ReminderStatus.FIRED || reminder.status == ReminderStatus.SCHEDULED) {
            reminderRepository.markRemindersDismissed(
                reminderIds = listOf(reminderId),
                updatedAtMillis = clockProvider.nowMillis(),
            )
        }
    }

    private data class FireTxResult(
        val outcome: ReminderFireOutcome,
        val taskWithDetails: TaskWithDetails? = null,
        val reminderForDisplay: TaskReminder? = null,
        val isOverdueState: Boolean = false,
    )

    companion object {
        const val EARLY_FIRE_TOLERANCE_MILLIS = 60_000L
        const val AT_DUE_LATENESS_TOLERANCE_MILLIS = 5 * 60_000L
        private const val MILLIS_PER_MINUTE = 60_000L
    }
}
