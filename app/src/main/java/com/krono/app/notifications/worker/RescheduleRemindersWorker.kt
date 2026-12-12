package com.krono.app.notifications.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.krono.app.domain.usecase.reminder.RescheduleAllRemindersUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

@HiltWorker
class RescheduleRemindersWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val rescheduleAllRemindersUseCase: RescheduleAllRemindersUseCase,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val reason = inputData.getString(KEY_REASON) ?: RescheduleAllRemindersUseCase.REASON_MANUAL
        return try {
            rescheduleAllRemindersUseCase(reason)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "krono_reschedule_all_reminders"
        const val KEY_REASON = "reason"
        private const val MAX_RETRIES = 3

        fun buildOneTimeRequest(reason: String): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<RescheduleRemindersWorker>()
                .setInputData(workDataOf(KEY_REASON to reason))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()

        fun enqueue(workManager: WorkManager, reason: String) {
            workManager.enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                buildOneTimeRequest(reason),
            )
        }
    }
}
