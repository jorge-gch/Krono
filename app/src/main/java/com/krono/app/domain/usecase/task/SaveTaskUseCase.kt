package com.krono.app.domain.usecase.task

import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.domain.usecase.reminder.ScheduleTaskRemindersUseCase
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class SaveTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val reminderRepository: ReminderRepository,
    private val settingsRepository: SettingsRepository,
    private val scheduleTaskRemindersUseCase: ScheduleTaskRemindersUseCase,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
    private val clockProvider: ClockProvider,
    private val validateTaskUseCase: ValidateTaskUseCase,
) {

    suspend operator fun invoke(command: SaveTaskCommand): AppResult<Long> {
        val validation = validateTaskUseCase(command.title, command.description)
        if (!validation.isValid) {
            return AppResult.Error(
                validation.titleError ?: validation.descriptionError ?: "Datos de tarea inválidos.",
            )
        }

        return try {
            val nowMillis = clockProvider.nowMillis()
            val zoneId = clockProvider.zoneId()
            val preferences = settingsRepository.getPreferences()

            val existing = command.taskId?.let { id ->
                taskRepository.getTaskById(id)
                    ?: return AppResult.Error("La tarea que intentas editar ya no existe.")
            }

            val previousReminderIds = existing?.let {
                reminderRepository.getRemindersForTask(it.id).map { reminder -> reminder.id }
            }.orEmpty()

            val effectiveDueDate = command.dueDate
            val effectiveDueTime = if (effectiveDueDate != null) command.dueTime else null
            val dueAtEpochMillis = DateTimeCalculator.computeDueAtEpochMillis(
                dueDate = effectiveDueDate,
                dueTime = effectiveDueTime,
                zoneId = zoneId,
            )

            val scheduleChanged = existing != null && (
                existing.dueDate != effectiveDueDate || existing.dueTime != effectiveDueTime
                )
            val movedToFutureOrCleared = scheduleChanged &&
                (dueAtEpochMillis == null || dueAtEpochMillis > nowMillis)

            val effectivePersistent = command.isPersistentReminder && effectiveDueDate != null
            val effectiveIncludeAtDue = command.includeAtDueReminder || effectivePersistent

            val taskToSave = Task(
                id = existing?.id ?: 0L,
                title = command.title.trim(),
                description = command.description.trim(),
                categoryId = command.categoryId,
                priority = command.priority,
                status = existing?.status ?: TaskStatus.PENDING,
                dueDate = effectiveDueDate,
                dueTime = effectiveDueTime,
                dueAtEpochMillis = dueAtEpochMillis,
                isPersistentReminder = effectivePersistent,
                repeatIntervalMinutes = if (effectivePersistent) {
                    existing?.repeatIntervalMinutes ?: preferences.persistentRepeatIntervalMinutes
                } else {
                    null
                },
                maxRepeatCount = existing?.maxRepeatCount ?: preferences.persistentMaxRepeats,
                overdueNotifiedAtMillis = if (movedToFutureOrCleared) {
                    null
                } else {
                    existing?.overdueNotifiedAtMillis
                },
                snoozedUntilEpochMillis = if (scheduleChanged) {
                    null
                } else {
                    existing?.snoozedUntilEpochMillis
                },
                postponeCount = existing?.postponeCount ?: 0,
                completedAtMillis = existing?.completedAtMillis,
                createdAtMillis = existing?.createdAtMillis ?: nowMillis,
                updatedAtMillis = nowMillis,
            )

            val reminders = if (taskToSave.status == TaskStatus.PENDING && effectiveDueDate != null) {
                scheduleTaskRemindersUseCase.buildRemindersForTask(
                    task = taskToSave,
                    beforeOffsetsMinutes = command.beforeOffsetsMinutes,
                    includeAtDue = effectiveIncludeAtDue,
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
            if (existing != null && (movedToFutureOrCleared || taskToSave.status == TaskStatus.COMPLETED)) {
                notificationDispatcher.cancelTaskNotification(existing.id)
            }

            val savedTaskId = taskRepository.saveTaskWithReminders(taskToSave, reminders)
            if (preferences.notificationsEnabled) {
                reminderScheduler.syncWindow()
            }
            AppResult.Success(savedTaskId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Error("No se pudo guardar la tarea.", e)
        }
    }
}
