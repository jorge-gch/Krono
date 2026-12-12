package com.krono.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.WorkManager
import com.krono.app.domain.scheduler.NotificationChannelInspector
import com.krono.app.domain.usecase.reminder.RescheduleAllRemindersUseCase
import com.krono.app.notifications.worker.ReminderReconciliationWorker
import com.krono.app.notifications.worker.RescheduleRemindersWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class KronoApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var notificationChannelInspector: NotificationChannelInspector

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        notificationChannelInspector.ensureChannelsCreated()
        val workManager = WorkManager.getInstance(this)
        ReminderReconciliationWorker.schedulePeriodic(workManager)
        RescheduleRemindersWorker.enqueue(
            workManager = workManager,
            reason = RescheduleAllRemindersUseCase.REASON_APP_START,
        )
    }
}
