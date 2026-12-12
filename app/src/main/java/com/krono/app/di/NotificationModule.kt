package com.krono.app.di

import android.app.AlarmManager
import android.content.Context
import androidx.work.WorkManager
import com.krono.app.domain.scheduler.ExactAlarmPermissionChecker
import com.krono.app.domain.scheduler.NotificationChannelInspector
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.NotificationPermissionChecker
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.notifications.alarm.AlarmManagerReminderScheduler
import com.krono.app.notifications.alarm.AndroidExactAlarmPermissionChecker
import com.krono.app.notifications.builder.AndroidNotificationDispatcher
import com.krono.app.notifications.channel.AndroidNotificationPermissionChecker
import com.krono.app.notifications.channel.NotificationChannelManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationModule {

    @Binds
    @Singleton
    abstract fun bindReminderScheduler(
        impl: AlarmManagerReminderScheduler,
    ): ReminderScheduler

    @Binds
    @Singleton
    abstract fun bindNotificationDispatcher(
        impl: AndroidNotificationDispatcher,
    ): NotificationDispatcher

    @Binds
    @Singleton
    abstract fun bindExactAlarmPermissionChecker(
        impl: AndroidExactAlarmPermissionChecker,
    ): ExactAlarmPermissionChecker

    @Binds
    @Singleton
    abstract fun bindNotificationPermissionChecker(
        impl: AndroidNotificationPermissionChecker,
    ): NotificationPermissionChecker

    @Binds
    @Singleton
    abstract fun bindNotificationChannelInspector(
        impl: NotificationChannelManager,
    ): NotificationChannelInspector

    companion object {
        @Provides
        @Singleton
        fun provideAlarmManager(
            @ApplicationContext context: Context,
        ): AlarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        @Provides
        @Singleton
        fun provideWorkManager(
            @ApplicationContext context: Context,
        ): WorkManager = WorkManager.getInstance(context)
    }
}
