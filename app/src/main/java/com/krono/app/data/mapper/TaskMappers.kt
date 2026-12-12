package com.krono.app.data.mapper

import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.data.local.entity.CalendarTaskIndicatorRow
import com.krono.app.data.local.entity.TaskEntity
import com.krono.app.data.local.entity.TaskWithDetailsRelation
import com.krono.app.domain.model.CalendarTaskIndicator
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskWithDetails

fun TaskEntity.toDomain(): Task = Task(
    id = id,
    title = title,
    description = description,
    categoryId = categoryId,
    priority = priority,
    status = status,
    dueDate = DateTimeFormatters.parseIsoDateOrNull(dueDate),
    dueTime = DateTimeFormatters.parseIsoTimeOrNull(dueTime),
    dueAtEpochMillis = dueAtEpochMillis,
    isPersistentReminder = isPersistentReminder,
    repeatIntervalMinutes = repeatIntervalMinutes,
    maxRepeatCount = maxRepeatCount,
    overdueNotifiedAtMillis = overdueNotifiedAt,
    snoozedUntilEpochMillis = snoozedUntilEpochMillis,
    postponeCount = postponeCount,
    completedAtMillis = completedAt,
    createdAtMillis = createdAt,
    updatedAtMillis = updatedAt,
)

fun Task.toEntity(): TaskEntity = TaskEntity(
    id = id,
    title = title,
    description = description,
    categoryId = categoryId,
    priority = priority,
    status = status,
    dueDate = dueDate?.let(DateTimeFormatters::formatIsoDate),
    dueTime = dueTime?.let(DateTimeFormatters::formatIsoTime),
    dueAtEpochMillis = dueAtEpochMillis,
    isPersistentReminder = isPersistentReminder,
    repeatIntervalMinutes = repeatIntervalMinutes,
    maxRepeatCount = maxRepeatCount,
    overdueNotifiedAt = overdueNotifiedAtMillis,
    snoozedUntilEpochMillis = snoozedUntilEpochMillis,
    postponeCount = postponeCount,
    completedAt = completedAtMillis,
    createdAt = createdAtMillis,
    updatedAt = updatedAtMillis,
)

fun TaskWithDetailsRelation.toDomain(): TaskWithDetails = TaskWithDetails(
    task = task.toDomain(),
    category = category?.toDomain(),
    reminders = reminders
        .sortedBy { it.triggerAtEpochMillis }
        .map { it.toDomain() },
)

fun CalendarTaskIndicatorRow.toDomainOrNull(): CalendarTaskIndicator? {
    val parsedDate = DateTimeFormatters.parseIsoDateOrNull(dueDate) ?: return null
    return CalendarTaskIndicator(
        dueDate = parsedDate,
        dueTime = DateTimeFormatters.parseIsoTimeOrNull(dueTime),
        dueAtEpochMillis = dueAtEpochMillis,
        status = status,
        priority = priority,
        categoryColorHex = categoryColorHex,
    )
}
