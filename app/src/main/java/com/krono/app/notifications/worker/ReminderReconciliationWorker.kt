package com.krono.app.notifications.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.krono.app.domain.usecase.reminder.ReconcileRemindersUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

@HiltWorker
class ReminderReconciliationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val reconcileRemindersUseCase: ReconcileRemindersUseCase,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = try {
        reconcileRemindersUseCase()
        Result.success()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
    }

    companion object {
        const val UNIQUE_WORK_NAME = "krono_periodic_reconciliation"
        const val INTERVAL_HOURS = 6L
        private const val MAX_RETRIES = 3

        fun buildPeriodicRequest(): PeriodicWorkRequest =
            PeriodicWorkRequestBuilder<ReminderReconciliationWorker>(
                INTERVAL_HOURS,
                TimeUnit.HOURS,
            ).build()

        fun schedulePeriodic(workManager: WorkManager) {
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                buildPeriodicRequest(),
            )
        }
    }
}
