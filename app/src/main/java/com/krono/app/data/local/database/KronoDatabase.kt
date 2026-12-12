package com.krono.app.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.krono.app.data.local.dao.CategoryDao
import com.krono.app.data.local.dao.TaskDao
import com.krono.app.data.local.dao.TaskReminderDao
import com.krono.app.data.local.entity.CategoryEntity
import com.krono.app.data.local.entity.TaskEntity
import com.krono.app.data.local.entity.TaskReminderEntity

@Database(
    entities = [
        CategoryEntity::class,
        TaskEntity::class,
        TaskReminderEntity::class,
    ],
    version = KronoDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(KronoTypeConverters::class)
abstract class KronoDatabase : RoomDatabase() {

    abstract fun categoryDao(): CategoryDao
    abstract fun taskDao(): TaskDao
    abstract fun taskReminderDao(): TaskReminderDao

    companion object {
        const val DATABASE_NAME = "krono.db"
        const val VERSION = 1
    }
}
