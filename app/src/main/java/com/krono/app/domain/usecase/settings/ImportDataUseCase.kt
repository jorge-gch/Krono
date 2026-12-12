package com.krono.app.domain.usecase.settings

import com.krono.app.core.common.AppResult
import com.krono.app.domain.model.BackupImportSummary
import com.krono.app.domain.repository.BackupRepository
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class ImportDataUseCase @Inject constructor(
    private val backupRepository: BackupRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
) {

    suspend operator fun invoke(rawJson: String): AppResult<BackupImportSummary> {
        return try {
            // 1) Validate JSON before cancelling alarms or modifying Room
            when (val validation = backupRepository.validateBackupJson(rawJson)) {
                is AppResult.Error -> return validation
                is AppResult.Success -> Unit
            }

            // 2) Read active IDs and cancel OS alarms + notifications
            val (activeReminderIds, activeTaskIds) = reminderRepository.getActiveReminderIdsAndTaskIds()
            if (activeReminderIds.isNotEmpty()) {
                reminderScheduler.cancelAlarms(activeReminderIds)
            }
            if (activeTaskIds.isNotEmpty()) {
                notificationDispatcher.cancelTaskNotifications(activeTaskIds)
            }
            notificationDispatcher.cancelAllNotifications()

            // 3) Atomic Room transaction + portable preferences restore
            val importResult = backupRepository.importFromJson(rawJson)

            // 4) Reschedule imported reminders (or restore previous window if import rolled back)
            when (importResult) {
                is AppResult.Success -> reminderScheduler.rescheduleAllPending(REASON_BACKUP_IMPORTED)
                is AppResult.Error -> reminderScheduler.syncWindow()
            }
            importResult
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Error("No se pudo importar la copia de seguridad.", e)
        }
    }

    companion object {
        const val REASON_BACKUP_IMPORTED = "backup_imported"
    }
}
