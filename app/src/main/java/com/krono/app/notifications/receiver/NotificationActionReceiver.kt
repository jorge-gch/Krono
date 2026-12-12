package com.krono.app.notifications.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import com.krono.app.core.common.DispatcherProvider
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.usecase.reminder.HandleReminderFiredUseCase
import com.krono.app.domain.usecase.reminder.SnoozeReminderUseCase
import com.krono.app.domain.usecase.task.CompleteTaskUseCase
import com.krono.app.notifications.alarm.ReminderPendingIntentFactory
import com.krono.app.notifications.worker.NotificationActionFallbackWorker
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    @Inject
    lateinit var completeTaskUseCase: CompleteTaskUseCase

    @Inject
    lateinit var snoozeReminderUseCase: SnoozeReminderUseCase

    @Inject
    lateinit var handleReminderFiredUseCase: HandleReminderFiredUseCase

    @Inject
    lateinit var notificationDispatcher: NotificationDispatcher

    @Inject
    lateinit var dispatcherProvider: DispatcherProvider

    @Inject
    lateinit var workManager: WorkManager

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val taskId = intent.getLongExtra(ReminderPendingIntentFactory.EXTRA_TASK_ID, -1L)
        val reminderId = intent.getLongExtra(ReminderPendingIntentFactory.EXTRA_REMINDER_ID, -1L)

        // Instant visual feedback (0ms perceived latency) on explicit Complete/Snooze tap.
        if (taskId > 0L && (action == ReminderPendingIntentFactory.ACTION_COMPLETE_TASK ||
                action == ReminderPendingIntentFactory.ACTION_SNOOZE_TASK)
        ) {
            notificationDispatcher.cancelTaskNotification(taskId)
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + dispatcherProvider.io).launch {
            try {
                withTimeout(GO_ASYNC_TIMEOUT_MILLIS) {
                    when (action) {
                        ReminderPendingIntentFactory.ACTION_COMPLETE_TASK -> {
                            if (taskId > 0L) completeTaskUseCase(taskId)
                        }

                        ReminderPendingIntentFactory.ACTION_SNOOZE_TASK -> {
                            if (taskId > 0L) {
                                snoozeReminderUseCase(
                                    taskId = taskId,
                                    reminderId = reminderId.takeIf { it > 0L },
                                )
                            }
                        }

                        ReminderPendingIntentFactory.ACTION_DISMISS_REMINDER -> {
                            if (reminderId > 0L) {
                                handleReminderFiredUseCase.handleNotificationDismissed(reminderId)
                            }
                        }
                    }
                }
            } catch (_: TimeoutCancellationException) {
                enqueueFallback(action, taskId, reminderId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                enqueueFallback(action, taskId, reminderId)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun enqueueFallback(action: String, taskId: Long, reminderId: Long) {
        runCatching {
            when (action) {
                ReminderPendingIntentFactory.ACTION_COMPLETE_TASK -> {
                    if (taskId > 0L) {
                        NotificationActionFallbackWorker.enqueueComplete(workManager, taskId)
                    }
                }

                ReminderPendingIntentFactory.ACTION_SNOOZE_TASK -> {
                    if (taskId > 0L) {
                        NotificationActionFallbackWorker.enqueueSnooze(workManager, taskId, reminderId)
                    }
                }

                ReminderPendingIntentFactory.ACTION_DISMISS_REMINDER -> {
                    if (reminderId > 0L) {
                        NotificationActionFallbackWorker.enqueueDismiss(workManager, reminderId)
                    }
                }
            }
        }
    }

    companion object {
        private const val GO_ASYNC_TIMEOUT_MILLIS = 7_000L

        private val SUPPORTED_ACTIONS = setOf(
            ReminderPendingIntentFactory.ACTION_COMPLETE_TASK,
            ReminderPendingIntentFactory.ACTION_SNOOZE_TASK,
            ReminderPendingIntentFactory.ACTION_DISMISS_REMINDER,
        )
    }
}
