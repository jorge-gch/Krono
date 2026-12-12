package com.krono.app.domain.model

data class TaskWithDetails(
    val task: Task,
    val category: Category?,
    val reminders: List<TaskReminder>,
)
