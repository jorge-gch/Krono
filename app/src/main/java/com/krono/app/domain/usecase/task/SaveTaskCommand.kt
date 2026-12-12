package com.krono.app.domain.usecase.task

import com.krono.app.domain.model.TaskPriority
import java.time.LocalDate
import java.time.LocalTime

data class SaveTaskCommand(
    val taskId: Long? = null,
    val title: String,
    val description: String = "",
    val categoryId: Long? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val beforeOffsetsMinutes: Set<Int> = emptySet(),
    val includeAtDueReminder: Boolean = false,
    val isPersistentReminder: Boolean = false,
)
