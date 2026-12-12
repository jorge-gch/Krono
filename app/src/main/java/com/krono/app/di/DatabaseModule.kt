package com.krono.app.di

import android.content.Context
import androidx.room.Room
import com.krono.app.data.local.dao.CategoryDao
import com.krono.app.data.local.dao.TaskDao
import com.krono.app.data.local.dao.TaskReminderDao
import com.krono.app.data.local.database.KronoDatabase
import com.krono.app.data.local.database.KronoDatabaseCallback
import com.krono.app.data.local.database.Migrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideKronoDatabase(
        @ApplicationContext context: Context,
    ): KronoDatabase = Room.databaseBuilder(
        context = context,
        klass = KronoDatabase::class.java,
        name = KronoDatabase.DATABASE_NAME,
    )
        .addCallback(KronoDatabaseCallback())
        .addMigrations(*Migrations.ALL)
        .build()

    @Provides
    fun provideCategoryDao(database: KronoDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideTaskDao(database: KronoDatabase): TaskDao = database.taskDao()

    @Provides
    fun provideTaskReminderDao(database: KronoDatabase): TaskReminderDao =
        database.taskReminderDao()
}
