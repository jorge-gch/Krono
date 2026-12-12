package com.krono.app.data.local.database

import androidx.room.TypeConverter
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskStatus

class KronoTypeConverters {

    @TypeConverter
    fun fromTaskPriority(priority: TaskPriority): Int = priority.weight

    @TypeConverter
    fun toTaskPriority(weight: Int): TaskPriority = TaskPriority.fromWeight(weight)

    @TypeConverter
    fun fromTaskStatus(status: TaskStatus): String = status.name

    @TypeConverter
    fun toTaskStatus(value: String): TaskStatus = TaskStatus.fromName(value)

    @TypeConverter
    fun fromReminderKind(kind: ReminderKind): String = kind.name

    @TypeConverter
    fun toReminderKind(value: String): ReminderKind = ReminderKind.fromName(value)

    @TypeConverter
    fun fromReminderStatus(status: ReminderStatus): String = status.name

    @TypeConverter
    fun toReminderStatus(value: String): ReminderStatus = ReminderStatus.fromName(value)
}
