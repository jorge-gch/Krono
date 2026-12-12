package com.krono.app.notifications.channel

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.provider.Settings
import com.krono.app.R
import com.krono.app.domain.model.NotificationChannelStatus
import com.krono.app.domain.scheduler.NotificationChannelInspector
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationChannelManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : NotificationChannelInspector {

    private val notificationManager: NotificationManager?
        get() = context.getSystemService(NotificationManager::class.java)

    override fun ensureChannelsCreated() {
        val manager = notificationManager ?: return

        val group = NotificationChannelGroup(
            NotificationChannelStatus.GROUP_REMINDERS_ID,
            context.getString(R.string.notification_group_reminders),
        )
        manager.createNotificationChannelGroup(group)

        val defaultNotificationSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val urgentSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: defaultNotificationSound

        val normalAudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val urgentAudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val normalChannel = NotificationChannel(
            NotificationChannelStatus.CHANNEL_REMINDERS_NORMAL,
            context.getString(R.string.notification_channel_normal_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            this.group = NotificationChannelStatus.GROUP_REMINDERS_ID
            description = context.getString(R.string.notification_channel_normal_desc)
            setShowBadge(true)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 200L, 120L, 200L)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            setSound(defaultNotificationSound, normalAudioAttributes)
        }

        val urgentChannel = NotificationChannel(
            NotificationChannelStatus.CHANNEL_REMINDERS_URGENT,
            context.getString(R.string.notification_channel_urgent_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            this.group = NotificationChannelStatus.GROUP_REMINDERS_ID
            description = context.getString(R.string.notification_channel_urgent_desc)
            setShowBadge(true)
            enableLights(true)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 350L, 150L, 350L, 150L, 350L)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(urgentSound, urgentAudioAttributes)
        }

        val overdueChannel = NotificationChannel(
            NotificationChannelStatus.CHANNEL_OVERDUE,
            context.getString(R.string.notification_channel_overdue_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            this.group = NotificationChannelStatus.GROUP_REMINDERS_ID
            description = context.getString(R.string.notification_channel_overdue_desc)
            setShowBadge(true)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 180L, 100L, 180L)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            setSound(defaultNotificationSound, normalAudioAttributes)
        }

        manager.createNotificationChannels(
            listOf(normalChannel, urgentChannel, overdueChannel),
        )
    }

    override fun getChannelStatuses(): List<NotificationChannelStatus> {
        ensureChannelsCreated()
        return ORDERED_CHANNEL_IDS.mapNotNull(::getChannelStatus)
    }

    override fun getChannelStatus(channelId: String): NotificationChannelStatus? {
        val channel = notificationManager?.getNotificationChannel(channelId) ?: return null
        return NotificationChannelStatus(
            channelId = channel.id,
            name = channel.name?.toString().orEmpty(),
            description = channel.description.orEmpty(),
            isEnabled = channel.importance != NotificationManager.IMPORTANCE_NONE,
            importance = channel.importance,
            hasSound = channel.sound != null,
            hasVibration = channel.shouldVibrate(),
        )
    }

    companion object {
        val ORDERED_CHANNEL_IDS: List<String> = listOf(
            NotificationChannelStatus.CHANNEL_REMINDERS_NORMAL,
            NotificationChannelStatus.CHANNEL_REMINDERS_URGENT,
            NotificationChannelStatus.CHANNEL_OVERDUE,
        )

        fun createChannelSettingsIntent(context: Context, channelId: String): Intent =
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
            }

        fun createAppNotificationSettingsIntent(context: Context): Intent =
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
    }
}
