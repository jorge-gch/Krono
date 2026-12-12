package com.krono.app.di

import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.SystemClockProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TimeModule {

    @Binds
    @Singleton
    abstract fun bindClockProvider(
        impl: SystemClockProvider,
    ): ClockProvider
}
