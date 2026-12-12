package com.krono.app.domain.model

import java.time.LocalDate
import java.time.LocalTime

data class CalendarTaskIndicator(
    val dueDate: LocalDate,
    val dueTime: LocalTime?,
    val dueAtEpochMillis: Long?,
    val status: TaskStatus,
    val priority: TaskPriority,
    val categoryColorHex: Long?,
)

data class CalendarDaySummary(
    val date: LocalDate,
    val pendingCount: Int,
    val completedCount: Int,
    val overdueCount: Int,
    val hasOverdue: Boolean,
    val highestPriority: TaskPriority?,
    val categoryColors: List<Long>,
) {
    val totalCount: Int
        get() = pendingCount + completedCount
}
