package com.krono.app.domain.usecase.task

import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.ReminderScheduler
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class ReopenTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val clockProvider: ClockProvider,
) {

    suspend operator fun invoke(taskId: Long): AppResult<Unit> {
        return try {
            val existing = taskRepository.getTaskById(taskId)
                ?: return AppResult.Error("La tarea no existe.")

            val nowMillis = clockProvider.nowMillis()
            taskRepository.runInTransaction {
                taskRepository.markTaskPending(
                    taskId = existing.id,
                    updatedAtMillis = nowMillis,
                )
                reminderRepository.restoreFutureCancelledRemindersForTask(
                    taskId = existing.id,
                    nowEpochMillis = nowMillis,
                    updatedAtMillis = nowMillis,
                )
            }

            reminderScheduler.syncWindow()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Error("No se pudo reabrir la tarea.", e)
        }
    }
}
