package com.krono.app.di

import com.krono.app.data.repository.BackupRepositoryImpl
import com.krono.app.data.repository.CategoryRepositoryImpl
import com.krono.app.data.repository.ReminderRepositoryImpl
import com.krono.app.data.repository.SettingsRepositoryImpl
import com.krono.app.data.repository.TaskRepositoryImpl
import com.krono.app.domain.repository.BackupRepository
import com.krono.app.domain.repository.CategoryRepository
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(
        impl: CategoryRepositoryImpl,
    ): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindTaskRepository(
        impl: TaskRepositoryImpl,
    ): TaskRepository

    @Binds
    @Singleton
    abstract fun bindReminderRepository(
        impl: ReminderRepositoryImpl,
    ): ReminderRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        impl: SettingsRepositoryImpl,
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindBackupRepository(
        impl: BackupRepositoryImpl,
    ): BackupRepository
}
