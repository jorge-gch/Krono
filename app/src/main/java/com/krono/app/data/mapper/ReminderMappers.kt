package com.krono.app.data.mapper

import com.krono.app.data.local.entity.TaskReminderEntity
import com.krono.app.domain.model.TaskReminder

fun TaskReminderEntity.toDomain(): TaskReminder = TaskReminder(
    id = id,
    taskId = taskId,
    kind = kind,
    offsetMinutes = offsetMinutes,
    triggerAtEpochMillis = triggerAtEpochMillis,
    status = status,
    isPersistent = isPersistent,
    repeatIntervalMinutes = repeatIntervalMinutes,
    repeatCount = repeatCount,
    maxRepeats = maxRepeats,
    snoozeCount = snoozeCount,
    scheduleVersion = scheduleVersion,
    lastFiredAtEpochMillis = lastFiredAtEpochMillis,
    createdAtMillis = createdAt,
    updatedAtMillis = updatedAt,
)

fun TaskReminder.toEntity(): TaskReminderEntity = TaskReminderEntity(
    id = id,
    taskId = taskId,
    kind = kind,
    offsetMinutes = offsetMinutes,
    triggerAtEpochMillis = triggerAtEpochMillis,
    status = status,
    isPersistent = isPersistent,
    repeatIntervalMinutes = repeatIntervalMinutes,
    repeatCount = repeatCount,
    maxRepeats = maxRepeats,
    snoozeCount = snoozeCount,
    scheduleVersion = scheduleVersion,
    lastFiredAtEpochMillis = lastFiredAtEpochMillis,
    createdAt = createdAtMillis,
    updatedAt = updatedAtMillis,
)
