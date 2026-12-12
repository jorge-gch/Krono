package com.krono.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskStatus

data class CategoryWithTaskCountRow(
    @Embedded val category: CategoryEntity,
    @ColumnInfo(name = "total_task_count")
    val totalTaskCount: Int,
    @ColumnInfo(name = "pending_task_count")
    val pendingTaskCount: Int,
    @ColumnInfo(name = "completed_task_count")
    val completedTaskCount: Int,
)

data class CalendarTaskIndicatorRow(
    @ColumnInfo(name = "due_date")
    val dueDate: String,
    @ColumnInfo(name = "due_time")
    val dueTime: String?,
    @ColumnInfo(name = "due_at_epoch_millis")
    val dueAtEpochMillis: Long?,
    @ColumnInfo(name = "status")
    val status: TaskStatus,
    @ColumnInfo(name = "priority")
    val priority: TaskPriority,
    @ColumnInfo(name = "category_color_hex")
    val categoryColorHex: Long?,
)

data class ReminderTaskIdPair(
    @ColumnInfo(name = "id")
    val reminderId: Long,
    @ColumnInfo(name = "task_id")
    val taskId: Long,
)
