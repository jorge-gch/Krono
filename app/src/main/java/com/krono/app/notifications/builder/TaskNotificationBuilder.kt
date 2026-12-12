package com.krono.app.notifications.builder

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import com.krono.app.R
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.NotificationChannelStatus
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.notifications.alarm.ReminderPendingIntentFactory
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TaskNotificationBuilder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pendingIntentFactory: ReminderPendingIntentFactory,
    private val clockProvider: ClockProvider,
) {

    fun resolveChannelId(
        task: Task,
        reminder: TaskReminder,
        isOverdueState: Boolean,
    ): String = when {
        reminder.isPersistent || task.priority == TaskPriority.URGENT ->
            NotificationChannelStatus.CHANNEL_REMINDERS_URGENT
        isOverdueState || reminder.kind == ReminderKind.OVERDUE ->
            NotificationChannelStatus.CHANNEL_OVERDUE
        else -> NotificationChannelStatus.CHANNEL_REMINDERS_NORMAL
    }

    fun resolveGroupKey(
        reminder: TaskReminder,
        isOverdueState: Boolean,
    ): String = if (isOverdueState && !reminder.isPersistent) {
        GROUP_KEY_OVERDUE
    } else {
        GROUP_KEY_REMINDERS
    }

    fun buildTaskReminderNotification(
        taskWithDetails: TaskWithDetails,
        reminder: TaskReminder,
        isOverdueState: Boolean,
    ): Notification {
        val task = taskWithDetails.task
        val channelId = resolveChannelId(task, reminder, isOverdueState)
        val groupKey = resolveGroupKey(reminder, isOverdueState)

        val title = if (isOverdueState) {
            "Tarea vencida: ${task.title}"
        } else {
            task.title
        }

        val statusLine = buildStatusSubtitle(task, reminder, isOverdueState)
        val categorySuffix = taskWithDetails.category?.name?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
        val summaryLine = "$statusLine$categorySuffix"
        val expandedText = if (task.description.isNotBlank()) {
            "$summaryLine\n${task.description.trim()}"
        } else {
            summaryLine
        }

        val openPendingIntent = pendingIntentFactory.createOpenTaskPendingIntent(task.id)
        val completePendingIntent = pendingIntentFactory.createCompleteActionPendingIntent(
            taskId = task.id,
            reminderId = reminder.id,
        )
        val snoozePendingIntent = pendingIntentFactory.createSnoozeActionPendingIntent(
            taskId = task.id,
            reminderId = reminder.id,
        )
        val dismissPendingIntent = pendingIntentFactory.createDismissPendingIntent(
            taskId = task.id,
            reminderId = reminder.id,
        )

        val priority = if (channelId == NotificationChannelStatus.CHANNEL_OVERDUE) {
            NotificationCompat.PRIORITY_DEFAULT
        } else {
            NotificationCompat.PRIORITY_HIGH
        }
        val visibility = if (channelId == NotificationChannelStatus.CHANNEL_REMINDERS_URGENT) {
            NotificationCompat.VISIBILITY_PUBLIC
        } else {
            NotificationCompat.VISIBILITY_PRIVATE
        }

        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(summaryLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(priority)
            .setVisibility(visibility)
            .setOngoing(reminder.isPersistent)
            .setAutoCancel(!reminder.isPersistent)
            .setContentIntent(openPendingIntent)
            .setDeleteIntent(dismissPendingIntent)
            .setGroup(groupKey)
            .setWhen(clockProvider.nowMillis())
            .setShowWhen(true)
            .addAction(
                0,
                context.getString(R.string.action_complete),
                completePendingIntent,
            )
            .addAction(
                0,
                context.getString(R.string.action_snooze_10m),
                snoozePendingIntent,
            )
            .addAction(
                0,
                context.getString(R.string.action_open),
                openPendingIntent,
            )
            .build()
    }

    fun buildOverdueSummaryNotification(
        overdueTasks: List<TaskWithDetails>,
    ): Notification {
        val count = overdueTasks.size
        val title = "Tienes $count tareas vencidas"
        val subtitle = "Toca para revisar tus tareas vencidas"
        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(title)

        overdueTasks.take(MAX_SUMMARY_LINES).forEach { details ->
            inboxStyle.addLine(details.task.title)
        }
        if (count > MAX_SUMMARY_LINES) {
            inboxStyle.setSummaryText("+${count - MAX_SUMMARY_LINES} más")
        }

        return NotificationCompat.Builder(context, NotificationChannelStatus.CHANNEL_OVERDUE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setStyle(inboxStyle)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setGroup(GROUP_KEY_OVERDUE)
            .setContentIntent(pendingIntentFactory.createOpenOverdueTasksPendingIntent())
            .setWhen(clockProvider.nowMillis())
            .setShowWhen(true)
            .build()
    }

    fun buildGroupSummaryNotification(
        groupKey: String,
        channelId: String,
        activeCount: Int,
    ): Notification {
        val isOverdueGroup = groupKey == GROUP_KEY_OVERDUE
        val title = if (isOverdueGroup) {
            "Tareas vencidas ($activeCount)"
        } else {
            "Recordatorios activos ($activeCount)"
        }
        val contentIntent = if (isOverdueGroup) {
            pendingIntentFactory.createOpenOverdueTasksPendingIntent()
        } else {
            pendingIntentFactory.createOpenTasksPendingIntent()
        }
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText("Krono")
            .setGroup(groupKey)
            .setGroupSummary(true)
            .setAutoCancel(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setContentIntent(contentIntent)
            .build()
    }

    private fun buildStatusSubtitle(
        task: Task,
        reminder: TaskReminder,
        isOverdueState: Boolean,
    ): String {
        val today = clockProvider.today()
        return when {
            reminder.isPersistent && reminder.repeatCount > 0 && isOverdueState ->
                "Vencida · Recordatorio ${reminder.repeatCount}/${reminder.maxRepeats} · Completa o pospone para detener"

            reminder.isPersistent && reminder.repeatCount > 0 ->
                "Recordatorio ${reminder.repeatCount}/${reminder.maxRepeats} · Completa o pospone para detener"

            isOverdueState -> {
                val dueSummary = task.dueDate?.let { date ->
                    DateTimeFormatters.formatDateTimeSummary(date, task.dueTime, today)
                }
                if (dueSummary != null) "Venció $dueSummary" else "Tarea vencida"
            }

            reminder.snoozeCount > 0 ->
                "Recordatorio pospuesto"

            reminder.kind == ReminderKind.BEFORE_DUE ->
                "Vence en ${formatOffsetLabel(reminder.offsetMinutes)}"

            else -> {
                val dueTimeLabel = task.dueTime?.let { DateTimeFormatters.formatTime(it) }
                if (dueTimeLabel != null) "Vence ahora · $dueTimeLabel" else "Recordatorio programado"
            }
        }
    }

    private fun formatOffsetLabel(offsetMinutes: Int): String = when {
        offsetMinutes >= 60 && offsetMinutes % 60 == 0 -> {
            val hours = offsetMinutes / 60
            if (hours == 1) "1 hora" else "$hours horas"
        }
        else -> "$offsetMinutes min"
    }

    companion object {
        const val GROUP_KEY_REMINDERS = "krono_group_reminders"
        const val GROUP_KEY_OVERDUE = "krono_group_overdue"
        private const val MAX_SUMMARY_LINES = 5
    }
}
