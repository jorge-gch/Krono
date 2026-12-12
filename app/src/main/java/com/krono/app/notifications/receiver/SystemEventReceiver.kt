package com.krono.app.notifications.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.usecase.reminder.RescheduleAllRemindersUseCase
import com.krono.app.notifications.worker.RescheduleRemindersWorker
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class SystemEventReceiver : BroadcastReceiver() {

    @Inject
    lateinit var workManager: WorkManager

    @Inject
    lateinit var clockProvider: ClockProvider

    override fun onReceive(context: Context, intent: Intent) {
        val reason = mapActionToReason(intent.action) ?: return
        clockProvider.refresh()
        RescheduleRemindersWorker.enqueue(
            workManager = workManager,
            reason = reason,
        )
    }

    companion object {
        const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
        const val ACTION_HTC_QUICKBOOT_POWERON = "com.htc.intent.action.QUICKBOOT_POWERON"
        const val ACTION_EXACT_ALARM_PERMISSION_STATE_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"

        internal fun mapActionToReason(action: String?): String? = when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            ACTION_QUICKBOOT_POWERON,
            ACTION_HTC_QUICKBOOT_POWERON,
            -> RescheduleAllRemindersUseCase.REASON_BOOT_COMPLETED

            Intent.ACTION_MY_PACKAGE_REPLACED ->
                RescheduleAllRemindersUseCase.REASON_PACKAGE_REPLACED

            Intent.ACTION_TIME_CHANGED ->
                RescheduleAllRemindersUseCase.REASON_TIME_SET

            Intent.ACTION_TIMEZONE_CHANGED ->
                RescheduleAllRemindersUseCase.REASON_TIMEZONE_CHANGED

            ACTION_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                RescheduleAllRemindersUseCase.REASON_PERMISSION_CHANGED

            else -> null
        }
    }
}
