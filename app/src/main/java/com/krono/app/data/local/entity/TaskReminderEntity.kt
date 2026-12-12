package com.krono.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus

@Entity(
    tableName = "task_reminders",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["task_id", "kind", "offset_minutes"], unique = true),
        Index(value = ["status", "trigger_at_epoch_millis"]),
        Index(value = ["task_id"]),
    ],
)
data class TaskReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "task_id")
    val taskId: Long,
    @ColumnInfo(name = "kind")
    val kind: ReminderKind,
    @ColumnInfo(name = "offset_minutes")
    val offsetMinutes: Int = 0,
    @ColumnInfo(name = "trigger_at_epoch_millis")
    val triggerAtEpochMillis: Long,
    @ColumnInfo(name = "status")
    val status: ReminderStatus = ReminderStatus.SCHEDULED,
    @ColumnInfo(name = "is_persistent")
    val isPersistent: Boolean = false,
    @ColumnInfo(name = "repeat_interval_minutes")
    val repeatIntervalMinutes: Int = 15,
    @ColumnInfo(name = "repeat_count")
    val repeatCount: Int = 0,
    @ColumnInfo(name = "max_repeats")
    val maxRepeats: Int = 5,
    @ColumnInfo(name = "snooze_count")
    val snoozeCount: Int = 0,
    @ColumnInfo(name = "schedule_version")
    val scheduleVersion: Int = 1,
    @ColumnInfo(name = "last_fired_at_epoch_millis")
    val lastFiredAtEpochMillis: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
