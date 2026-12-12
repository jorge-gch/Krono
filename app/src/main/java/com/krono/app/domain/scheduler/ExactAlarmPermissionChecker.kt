package com.krono.app.domain.scheduler

interface ExactAlarmPermissionChecker {
    fun canScheduleExactAlarms(): Boolean
}
