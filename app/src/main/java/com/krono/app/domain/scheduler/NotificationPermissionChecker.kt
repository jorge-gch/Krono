package com.krono.app.domain.scheduler

interface NotificationPermissionChecker {
    fun hasPostNotificationsPermission(): Boolean
    fun areNotificationsEnabled(): Boolean
    fun isIgnoringBatteryOptimizations(): Boolean
}
