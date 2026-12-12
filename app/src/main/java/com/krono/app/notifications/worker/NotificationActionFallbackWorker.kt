package com.krono.app.notifications.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.krono.app.domain.usecase.reminder.HandleReminderFiredUseCase
import com.krono.app.domain.usecase.reminder.SnoozeReminderUseCase
import com.krono.app.domain.usecase.task.CompleteTaskUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

@HiltWorker
class NotificationActionFallbackWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val completeTaskUseCase: CompleteTaskUseCase,
    private val snoozeReminderUseCase: SnoozeReminderUseCase,
    private val handleReminderFiredUseCase: HandleReminderFiredUseCase,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val action = inputData.getString(KEY_ACTION) ?: return Result.failure()
        val taskId = inputData.getLong(KEY_TASK_ID, -1L)
        val reminderId = inputData.getLong(KEY_REMINDER_ID, -1L)
        val scheduleVersion = inputData.getInt(KEY_SCHEDULE_VERSION, -1)

        return try {
            when (action) {
                ACTION_FIRE -> {
                    if (reminderId > 0L && scheduleVersion > 0) {
                        handleReminderFiredUseCase(
                            reminderId = reminderId,
                            expectedScheduleVersion = scheduleVersion,
                        )
                    }
                }

                ACTION_COMPLETE -> {
                    if (taskId > 0L) completeTaskUseCase(taskId)
                }

                ACTION_SNOOZE -> {
                    if (taskId > 0L) {
                        snoozeReminderUseCase(
                            taskId = taskId,
                            reminderId = reminderId.takeIf { it > 0L },
                        )
                    }
                }

                ACTION_DISMISS -> {
                    if (reminderId > 0L) {
                        handleReminderFiredUseCase.handleNotificationDismissed(reminderId)
                    }
                }

                else -> return Result.failure()
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val WORK_TAG = "krono_notification_action_fallback"
        const val KEY_ACTION = "action"
        const val KEY_TASK_ID = "task_id"
        const val KEY_REMINDER_ID = "reminder_id"
        const val KEY_SCHEDULE_VERSION = "schedule_version"

        const val ACTION_FIRE = "fire"
        const val ACTION_COMPLETE = "complete"
        const val ACTION_SNOOZE = "snooze"
        const val ACTION_DISMISS = "dismiss"

        private const val MAX_RETRIES = 3

        fun enqueueFire(
            workManager: WorkManager,
            reminderId: Long,
            scheduleVersion: Int,
        ) {
            val request = OneTimeWorkRequestBuilder<NotificationActionFallbackWorker>()
                .addTag(WORK_TAG)
                .setInputData(
                    workDataOf(
                        KEY_ACTION to ACTION_FIRE,
                        KEY_REMINDER_ID to reminderId,
                        KEY_SCHEDULE_VERSION to scheduleVersion,
                    ),
                )
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            workManager.enqueueUniqueWork(
                "krono_fallback_fire_${reminderId}_$scheduleVersion",
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        fun enqueueComplete(workManager: WorkManager, taskId: Long) {
            val request = OneTimeWorkRequestBuilder<NotificationActionFallbackWorker>()
                .addTag(WORK_TAG)
                .setInputData(
                    workDataOf(
                        KEY_ACTION to ACTION_COMPLETE,
                        KEY_TASK_ID to taskId,
                    ),
                )
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            workManager.enqueueUniqueWork(
                "krono_fallback_complete_$taskId",
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        fun enqueueSnooze(workManager: WorkManager, taskId: Long, reminderId: Long) {
            val request = OneTimeWorkRequestBuilder<NotificationActionFallbackWorker>()
                .addTag(WORK_TAG)
                .setInputData(
                    workDataOf(
                        KEY_ACTION to ACTION_SNOOZE,
                        KEY_TASK_ID to taskId,
                        KEY_REMINDER_ID to reminderId,
                    ),
                )
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            workManager.enqueueUniqueWork(
                "krono_fallback_snooze_$taskId",
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        fun enqueueDismiss(workManager: WorkManager, reminderId: Long) {
            val request = OneTimeWorkRequestBuilder<NotificationActionFallbackWorker>()
                .addTag(WORK_TAG)
                .setInputData(
                    workDataOf(
                        KEY_ACTION to ACTION_DISMISS,
                        KEY_REMINDER_ID to reminderId,
                    ),
                )
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            workManager.enqueueUniqueWork(
                "krono_fallback_dismiss_$reminderId",
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
