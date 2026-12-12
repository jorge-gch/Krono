package com.krono.app.domain.scheduler

import com.krono.app.domain.model.NotificationChannelStatus

interface NotificationChannelInspector {
    fun ensureChannelsCreated()
    fun getChannelStatuses(): List<NotificationChannelStatus>
    fun getChannelStatus(channelId: String): NotificationChannelStatus?
}
