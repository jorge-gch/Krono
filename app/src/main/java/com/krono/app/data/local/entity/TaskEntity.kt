package com.krono.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskStatus

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["category_id"]),
        Index(value = ["due_date"]),
        Index(value = ["status", "due_date", "due_time"]),
        Index(value = ["status", "completed_at"]),
        Index(value = ["status", "priority"]),
        Index(value = ["status", "due_at_epoch_millis"]),
    ],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "description")
    val description: String = "",
    @ColumnInfo(name = "category_id")
    val categoryId: Long? = null,
    @ColumnInfo(name = "priority")
    val priority: TaskPriority = TaskPriority.MEDIUM,
    @ColumnInfo(name = "status")
    val status: TaskStatus = TaskStatus.PENDING,
    @ColumnInfo(name = "due_date")
    val dueDate: String? = null,
    @ColumnInfo(name = "due_time")
    val dueTime: String? = null,
    @ColumnInfo(name = "due_at_epoch_millis")
    val dueAtEpochMillis: Long? = null,
    @ColumnInfo(name = "is_persistent_reminder")
    val isPersistentReminder: Boolean = false,
    @ColumnInfo(name = "repeat_interval_minutes")
    val repeatIntervalMinutes: Int? = null,
    @ColumnInfo(name = "max_repeat_count")
    val maxRepeatCount: Int = 5,
    @ColumnInfo(name = "overdue_notified_at")
    val overdueNotifiedAt: Long? = null,
    @ColumnInfo(name = "snoozed_until_epoch_millis")
    val snoozedUntilEpochMillis: Long? = null,
    @ColumnInfo(name = "postpone_count")
    val postponeCount: Int = 0,
    @ColumnInfo(name = "completed_at")
    val completedAt: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
