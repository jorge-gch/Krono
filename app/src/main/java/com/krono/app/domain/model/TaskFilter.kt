package com.krono.app.domain.model

enum class TaskFilter {
    TODAY,
    TOMORROW,
    NEXT_7_DAYS,
    ALL,
    PENDING,
    COMPLETED,
    OVERDUE;

    companion object {
        fun fromQueryParam(value: String?): TaskFilter = when (value?.trim()?.lowercase()) {
            "today" -> TODAY
            "tomorrow" -> TOMORROW
            "next_7_days", "week" -> NEXT_7_DAYS
            "pending" -> PENDING
            "completed" -> COMPLETED
            "overdue" -> OVERDUE
            else -> ALL
        }
    }
}
