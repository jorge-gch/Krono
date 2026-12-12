package com.krono.app.notifications.alarm

import androidx.work.WorkManager
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.notifications.worker.NotificationActionFallbackWorker
import com.krono.app.notifications.worker.RescheduleRemindersWorker
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

@Singleton
class AlarmManagerReminderScheduler @Inject constructor(
    private val alarmWindowScheduler: AlarmWindowScheduler,
    private val workManagerProvider: Provider<WorkManager>,
) : ReminderScheduler {

    override suspend fun syncWindow() {
        alarmWindowScheduler.syncWindow()
    }

    override suspend fun rescheduleAllPending(reason: String) {
        RescheduleRemindersWorker.enqueue(
            workManager = workManagerProvider.get(),
            reason = reason,
        )
    }

    override fun cancelAlarm(reminderId: Long) {
        alarmWindowScheduler.cancelAlarm(reminderId)
    }

    override fun cancelAlarms(reminderIds: Collection<Long>) {
        alarmWindowScheduler.cancelAlarms(reminderIds)
    }

    override fun cancelAllScheduledWork() {
        val workManager = workManagerProvider.get()
        workManager.cancelUniqueWork(RescheduleRemindersWorker.UNIQUE_WORK_NAME)
        workManager.cancelAllWorkByTag(NotificationActionFallbackWorker.WORK_TAG)
    }
}
