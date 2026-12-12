package com.krono.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

data class TaskWithDetailsRelation(
    @Embedded val task: TaskEntity,
    @Relation(
        parentColumn = "category_id",
        entityColumn = "id",
    )
    val category: CategoryEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "task_id",
    )
    val reminders: List<TaskReminderEntity>,
)
