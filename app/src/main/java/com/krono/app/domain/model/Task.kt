package com.krono.app.domain.model

import java.time.LocalDate
import java.time.LocalTime

data class Task(
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val categoryId: Long? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val status: TaskStatus = TaskStatus.PENDING,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val dueAtEpochMillis: Long? = null,
    val isPersistentReminder: Boolean = false,
    val repeatIntervalMinutes: Int? = null,
    val maxRepeatCount: Int = DEFAULT_MAX_REPEATS,
    val overdueNotifiedAtMillis: Long? = null,
    val snoozedUntilEpochMillis: Long? = null,
    val postponeCount: Int = 0,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
) {
    val isCompleted: Boolean
        get() = status == TaskStatus.COMPLETED

    companion object {
        const val MAX_TITLE_LENGTH = 120
        const val MAX_DESCRIPTION_LENGTH = 500
        const val DEFAULT_MAX_REPEATS = 5
    }
}
