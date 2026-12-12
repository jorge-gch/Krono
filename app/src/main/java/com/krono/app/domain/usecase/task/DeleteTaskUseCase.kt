package com.krono.app.domain.usecase.task

import com.krono.app.core.common.AppResult
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class DeleteTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val reminderRepository: ReminderRepository,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
) {

    suspend operator fun invoke(taskId: Long): AppResult<Unit> = try {
        // Strict order: 1) Read reminder IDs BEFORE Room cascade DELETE
        val reminderIds = reminderRepository.getRemindersForTask(taskId).map { it.id }

        // 2) Cancel OS alarms and active notification
        if (reminderIds.isNotEmpty()) {
            reminderScheduler.cancelAlarms(reminderIds)
        }
        notificationDispatcher.cancelTaskNotification(taskId)

        // 3) Delete task (ON DELETE CASCADE removes task_reminders rows)
        taskRepository.deleteTask(taskId)

        // 4) Refill alarm window
        reminderScheduler.syncWindow()
        AppResult.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Error("No se pudo eliminar la tarea.", e)
    }
}
