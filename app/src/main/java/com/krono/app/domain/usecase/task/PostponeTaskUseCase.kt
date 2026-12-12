package com.krono.app.domain.usecase.task

import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.domain.usecase.reminder.ScheduleTaskRemindersUseCase
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class PostponeTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val settingsRepository: SettingsRepository,
    private val scheduleTaskRemindersUseCase: ScheduleTaskRemindersUseCase,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
    private val clockProvider: ClockProvider,
) {

    suspend operator fun invoke(
        taskId: Long,
        newDueDate: LocalDate,
        newDueTime: LocalTime?,
    ): AppResult<Unit> {
        return try {
            val details = taskRepository.getTaskWithDetails(taskId)
                ?: return AppResult.Error("La tarea no existe.")

            val nowMillis = clockProvider.nowMillis()
            val zoneId = clockProvider.zoneId()
            val preferences = settingsRepository.getPreferences()

            val previousReminderIds = details.reminders.map { it.id }
            val previousBeforeOffsets = details.reminders
                .filter { it.kind == ReminderKind.BEFORE_DUE }
                .map { it.offsetMinutes }
                .toSet()
            val hadAtDue = details.reminders.any { it.kind == ReminderKind.AT_DUE } ||
                details.task.isPersistentReminder

            val newDueAtEpochMillis = DateTimeCalculator.computeDueAtEpochMillis(
                dueDate = newDueDate,
                dueTime = newDueTime,
                zoneId = zoneId,
            )

            val updatedTask = details.task.copy(
                dueDate = newDueDate,
                dueTime = newDueTime,
                dueAtEpochMillis = newDueAtEpochMillis,
                overdueNotifiedAtMillis = null,
                snoozedUntilEpochMillis = null,
                postponeCount = details.task.postponeCount + 1,
                updatedAtMillis = nowMillis,
            )

            val rebuiltReminders = if (updatedTask.status == TaskStatus.PENDING) {
                scheduleTaskRemindersUseCase.buildRemindersForTask(
                    task = updatedTask,
                    beforeOffsetsMinutes = previousBeforeOffsets,
                    includeAtDue = hadAtDue,
                    preferences = preferences,
                    nowMillis = nowMillis,
                    zoneId = zoneId,
                )
            } else {
                emptyList()
            }

            if (previousReminderIds.isNotEmpty()) {
                reminderScheduler.cancelAlarms(previousReminderIds)
            }
            notificationDispatcher.cancelTaskNotification(taskId)

            taskRepository.saveTaskWithReminders(updatedTask, rebuiltReminders)
            if (preferences.notificationsEnabled) {
                reminderScheduler.syncWindow()
            }
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Error("No se pudo reprogramar la tarea.", e)
        }
    }
}
