package com.krono.app.domain.model

data class NotificationChannelStatus(
    val channelId: String,
    val name: String,
    val description: String,
    val isEnabled: Boolean,
    val importance: Int,
    val hasSound: Boolean,
    val hasVibration: Boolean,
) {
    companion object {
        const val GROUP_REMINDERS_ID = "krono_group_reminders"
        const val CHANNEL_REMINDERS_NORMAL = "krono_channel_reminders_normal"
        const val CHANNEL_REMINDERS_URGENT = "krono_channel_reminders_urgent"
        const val CHANNEL_OVERDUE = "krono_channel_overdue"
    }
}
