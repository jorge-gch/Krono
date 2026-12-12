package com.krono.app.notifications.builder

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import com.krono.app.domain.model.NotificationChannelStatus
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.NotificationPermissionChecker
import com.krono.app.notifications.alarm.NotificationIdGenerator
import com.krono.app.notifications.channel.NotificationChannelManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidNotificationDispatcher @Inject constructor(
    @ApplicationContext private val context: Context,
    private val channelManager: NotificationChannelManager,
    private val permissionChecker: NotificationPermissionChecker,
    private val notificationBuilder: TaskNotificationBuilder,
) : NotificationDispatcher {

    private val notificationManagerCompat: NotificationManagerCompat
        get() = NotificationManagerCompat.from(context)

    private val systemNotificationManager: NotificationManager?
        get() = context.getSystemService(NotificationManager::class.java)

    override fun showTaskReminder(
        taskWithDetails: TaskWithDetails,
        reminder: TaskReminder,
        isOverdueState: Boolean,
    ) {
        channelManager.ensureChannelsCreated()
        if (!canPostNotifications()) return

        val notificationId = NotificationIdGenerator.taskNotificationId(taskWithDetails.task.id)
        val notification = notificationBuilder.buildTaskReminderNotification(
            taskWithDetails = taskWithDetails,
            reminder = reminder,
            isOverdueState = isOverdueState,
        )
        notifySafely(notificationId, notification)

        val groupKey = notificationBuilder.resolveGroupKey(reminder, isOverdueState)
        val channelId = if (groupKey == TaskNotificationBuilder.GROUP_KEY_OVERDUE) {
            NotificationChannelStatus.CHANNEL_OVERDUE
        } else {
            NotificationChannelStatus.CHANNEL_REMINDERS_NORMAL
        }
        syncGroupSummary(groupKey = groupKey, channelId = channelId)
    }

    override fun showOverdueSummary(overdueTasks: List<TaskWithDetails>) {
        if (overdueTasks.isEmpty()) return
        channelManager.ensureChannelsCreated()
        if (!canPostNotifications()) return

        val summaryNotification = notificationBuilder.buildOverdueSummaryNotification(overdueTasks)
        notifySafely(NotificationIdGenerator.SUMMARY_OVERDUE_ID, summaryNotification)
    }

    override fun cancelTaskNotification(taskId: Long) {
        notificationManagerCompat.cancel(NotificationIdGenerator.taskNotificationId(taskId))
        cleanupEmptyGroupSummaries()
    }

    override fun cancelTaskNotifications(taskIds: Collection<Long>) {
        val manager = notificationManagerCompat
        taskIds.distinct().forEach { taskId ->
            manager.cancel(NotificationIdGenerator.taskNotificationId(taskId))
        }
        cleanupEmptyGroupSummaries()
    }

    override fun cancelAllNotifications() {
        notificationManagerCompat.cancelAll()
    }

    private fun canPostNotifications(): Boolean =
        permissionChecker.hasPostNotificationsPermission() &&
            permissionChecker.areNotificationsEnabled()

    @SuppressLint("MissingPermission")
    private fun notifySafely(notificationId: Int, notification: android.app.Notification) {
        try {
            notificationManagerCompat.notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently; degrade safely without crashing.
        }
    }

    private fun syncGroupSummary(groupKey: String, channelId: String) {
        val summaryId = summaryIdForGroup(groupKey)
        val activeChildren = countActiveChildrenInGroup(groupKey, summaryId)
        if (activeChildren >= 2) {
            val summary = notificationBuilder.buildGroupSummaryNotification(
                groupKey = groupKey,
                channelId = channelId,
                activeCount = activeChildren,
            )
            notifySafely(summaryId, summary)
        }
    }

    private fun cleanupEmptyGroupSummaries() {
        val remindersCount = countActiveChildrenInGroup(
            groupKey = TaskNotificationBuilder.GROUP_KEY_REMINDERS,
            summaryId = NotificationIdGenerator.SUMMARY_REMINDERS_ID,
        )
        if (remindersCount == 0) {
            notificationManagerCompat.cancel(NotificationIdGenerator.SUMMARY_REMINDERS_ID)
        }

        val overdueCount = countActiveChildrenInGroup(
            groupKey = TaskNotificationBuilder.GROUP_KEY_OVERDUE,
            summaryId = NotificationIdGenerator.SUMMARY_OVERDUE_ID,
        )
        if (overdueCount == 0 && isGroupSummaryActive(NotificationIdGenerator.SUMMARY_OVERDUE_ID)) {
            notificationManagerCompat.cancel(NotificationIdGenerator.SUMMARY_OVERDUE_ID)
        }
    }

    private fun countActiveChildrenInGroup(groupKey: String, summaryId: Int): Int {
        val active = runCatching { systemNotificationManager?.activeNotifications }.getOrNull()
            ?: return 0
        return active.count { sbn ->
            sbn.id != summaryId && sbn.notification.group == groupKey
        }
    }

    private fun isGroupSummaryActive(summaryId: Int): Boolean {
        val active = runCatching { systemNotificationManager?.activeNotifications }.getOrNull()
            ?: return false
        return active.any { sbn ->
            sbn.id == summaryId &&
                (sbn.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY) != 0
        }
    }

    private fun summaryIdForGroup(groupKey: String): Int =
        if (groupKey == TaskNotificationBuilder.GROUP_KEY_OVERDUE) {
            NotificationIdGenerator.SUMMARY_OVERDUE_ID
        } else {
            NotificationIdGenerator.SUMMARY_REMINDERS_ID
        }
}
