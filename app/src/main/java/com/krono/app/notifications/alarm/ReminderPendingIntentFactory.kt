package com.krono.app.notifications.alarm

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.krono.app.notifications.receiver.NotificationActionReceiver
import com.krono.app.notifications.receiver.ReminderAlarmReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderPendingIntentFactory @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun createAlarmPendingIntent(
        reminderId: Long,
        taskId: Long,
        scheduleVersion: Int,
    ): PendingIntent {
        val intent = buildAlarmBaseIntent(reminderId).apply {
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_SCHEDULE_VERSION, scheduleVersion)
        }
        return PendingIntent.getBroadcast(
            context,
            NotificationIdGenerator.alarmRequestCode(reminderId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun findExistingAlarmPendingIntent(reminderId: Long): PendingIntent? {
        val intent = buildAlarmBaseIntent(reminderId)
        return PendingIntent.getBroadcast(
            context,
            NotificationIdGenerator.alarmRequestCode(reminderId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun createCompleteActionPendingIntent(
        taskId: Long,
        reminderId: Long,
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_COMPLETE_TASK
            data = Uri.parse("krono://internal/task/$taskId/complete")
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            NotificationIdGenerator.completeActionRequestCode(taskId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun createSnoozeActionPendingIntent(
        taskId: Long,
        reminderId: Long,
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_SNOOZE_TASK
            data = Uri.parse("krono://internal/reminder/$reminderId/snooze")
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            NotificationIdGenerator.snoozeActionRequestCode(reminderId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun createDismissPendingIntent(
        taskId: Long,
        reminderId: Long,
    ): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_DISMISS_REMINDER
            data = Uri.parse("krono://internal/reminder/$reminderId/dismiss")
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            context,
            NotificationIdGenerator.dismissActionRequestCode(reminderId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Single-activity deep link to task detail (`krono://task/{taskId}`).
     * Uses `FLAG_ACTIVITY_SINGLE_TOP or FLAG_ACTIVITY_CLEAR_TOP` without `TaskStackBuilder`
     * so Navigation Compose handles back stack in cold start and `onNewIntent` in warm start.
     */
    fun createOpenTaskPendingIntent(taskId: Long): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("krono://task/$taskId")).apply {
            setClassName(context.packageName, MAIN_ACTIVITY_CLASS_NAME)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            NotificationIdGenerator.openTaskRequestCode(taskId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Single-activity deep link to Tasks filtered by Overdue (`krono://tasks?filter=overdue`).
     */
    fun createOpenOverdueTasksPendingIntent(): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("krono://tasks?filter=overdue")).apply {
            setClassName(context.packageName, MAIN_ACTIVITY_CLASS_NAME)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            NotificationIdGenerator.OVERDUE_SUMMARY_OPEN_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /**
     * Single-activity deep link to Tasks (`krono://tasks`) for active reminders group summary.
     */
    fun createOpenTasksPendingIntent(): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("krono://tasks")).apply {
            setClassName(context.packageName, MAIN_ACTIVITY_CLASS_NAME)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            NotificationIdGenerator.REMINDERS_SUMMARY_OPEN_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildAlarmBaseIntent(reminderId: Long): Intent =
        Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_REMINDER_ALARM
            data = Uri.parse("krono://internal/reminder/$reminderId")
        }

    companion object {
        const val ACTION_REMINDER_ALARM = "com.krono.app.action.REMINDER_ALARM"
        const val ACTION_COMPLETE_TASK = "com.krono.app.action.COMPLETE_TASK"
        const val ACTION_SNOOZE_TASK = "com.krono.app.action.SNOOZE_TASK"
        const val ACTION_DISMISS_REMINDER = "com.krono.app.action.DISMISS_REMINDER"

        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_SCHEDULE_VERSION = "extra_schedule_version"

        const val MAIN_ACTIVITY_CLASS_NAME = "com.krono.app.MainActivity"
    }
}
