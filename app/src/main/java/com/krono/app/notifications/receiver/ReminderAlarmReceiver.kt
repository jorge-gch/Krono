package com.krono.app.notifications.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import com.krono.app.core.common.DispatcherProvider
import com.krono.app.domain.usecase.reminder.HandleReminderFiredUseCase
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
class ReminderAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var handleReminderFiredUseCase: HandleReminderFiredUseCase

    @Inject
    lateinit var dispatcherProvider: DispatcherProvider

    @Inject
    lateinit var workManager: WorkManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderPendingIntentFactory.ACTION_REMINDER_ALARM) return

        val reminderId = intent.getLongExtra(ReminderPendingIntentFactory.EXTRA_REMINDER_ID, -1L)
        val scheduleVersion = intent.getIntExtra(ReminderPendingIntentFactory.EXTRA_SCHEDULE_VERSION, -1)
        if (reminderId <= 0L || scheduleVersion <= 0) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + dispatcherProvider.io).launch {
            try {
                withTimeout(GO_ASYNC_TIMEOUT_MILLIS) {
                    handleReminderFiredUseCase(
                        reminderId = reminderId,
                        expectedScheduleVersion = scheduleVersion,
                    )
                }
            } catch (_: TimeoutCancellationException) {
                enqueueFallback(reminderId, scheduleVersion)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                enqueueFallback(reminderId, scheduleVersion)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun enqueueFallback(reminderId: Long, scheduleVersion: Int) {
        runCatching {
            NotificationActionFallbackWorker.enqueueFire(
                workManager = workManager,
                reminderId = reminderId,
                scheduleVersion = scheduleVersion,
            )
        }
    }

    companion object {
        private const val GO_ASYNC_TIMEOUT_MILLIS = 7_000L
    }
}
