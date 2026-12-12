package com.krono.app.domain.usecase.reminder

import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class SnoozeReminderUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val reminderRepository: ReminderRepository,
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
    private val clockProvider: ClockProvider,
) {

    suspend operator fun invoke(
        taskId: Long,
        reminderId: Long? = null,
        snoozeMinutes: Int? = null,
    ): AppResult<Long> {
        return try {
            val task = taskRepository.getTaskById(taskId)
                ?: return AppResult.Error("La tarea no existe")
            if (task.status != TaskStatus.PENDING) {
                return AppResult.Error("No se puede posponer una tarea completada")
            }

            val preferences = settingsRepository.getPreferences()
            val nowMillis = clockProvider.nowMillis()
            val effectiveMinutes = (snoozeMinutes ?: preferences.defaultSnoozeMinutes).coerceAtLeast(1)
            val snoozeUntilMillis = nowMillis + effectiveMinutes * MILLIS_PER_MINUTE
            val repeatInterval = (task.repeatIntervalMinutes ?: preferences.persistentRepeatIntervalMinutes)
                .coerceAtLeast(1)
            val maxRepeats = ScheduleTaskRemindersUseCase.resolveMaxRepeats(task, preferences)

            val coalescedIds = taskRepository.runInTransaction {
                val existingReminders = reminderRepository.getRemindersForTask(taskId)
                val targetReminder = resolveTargetReminder(
                    existingReminders = existingReminders,
                    reminderId = reminderId,
                )

                val resolvedTarget = if (targetReminder != null) {
                    targetReminder
                } else {
                    if (task.dueDate == null) {
                        throw IllegalStateException("La tarea no tiene fecha ni recordatorios activos para posponer")
                    }
                    val createdId = reminderRepository.upsertReminder(
                        TaskReminder(
                            taskId = taskId,
                            kind = ReminderKind.AT_DUE,
                            offsetMinutes = 0,
                            triggerAtEpochMillis = snoozeUntilMillis,
                            status = ReminderStatus.SCHEDULED,
                            isPersistent = task.isPersistentReminder,
                            repeatIntervalMinutes = repeatInterval,
                            maxRepeats = maxRepeats,
                            createdAtMillis = nowMillis,
                            updatedAtMillis = nowMillis,
                        ),
                    )
                    TaskReminder(
                        id = createdId,
                        taskId = taskId,
                        kind = ReminderKind.AT_DUE,
                        offsetMinutes = 0,
                        triggerAtEpochMillis = snoozeUntilMillis,
                        status = ReminderStatus.SCHEDULED,
                        isPersistent = task.isPersistentReminder,
                        repeatIntervalMinutes = repeatInterval,
                        maxRepeats = maxRepeats,
                        createdAtMillis = nowMillis,
                        updatedAtMillis = nowMillis,
                    )
                }

                val coalesced = existingReminders.filter { other ->
                    other.id != resolvedTarget.id &&
                        other.status == ReminderStatus.SCHEDULED &&
                        other.triggerAtEpochMillis <= snoozeUntilMillis
                }

                val inheritedPersistent = resolvedTarget.isPersistent ||
                    coalesced.any { it.isPersistent }

                val toDismissIds = coalesced.map { it.id }
                if (toDismissIds.isNotEmpty()) {
                    reminderRepository.markRemindersDismissed(
                        reminderIds = toDismissIds,
                        updatedAtMillis = nowMillis,
                    )
                }

                reminderRepository.snoozeReminder(
                    reminderId = resolvedTarget.id,
                    snoozeUntilMillis = snoozeUntilMillis,
                    inheritedPersistent = inheritedPersistent,
                    repeatIntervalMinutes = repeatInterval,
                    maxRepeats = maxRepeats,
                    updatedAtMillis = nowMillis,
                )

                taskRepository.updateTaskSnooze(
                    taskId = taskId,
                    snoozedUntilMillis = snoozeUntilMillis,
                    incrementPostpone = true,
                    updatedAtMillis = nowMillis,
                )

                toDismissIds
            }

            notificationDispatcher.cancelTaskNotification(taskId)
            if (coalescedIds.isNotEmpty()) {
                reminderScheduler.cancelAlarms(coalescedIds)
            }
            if (preferences.notificationsEnabled) {
                reminderScheduler.syncWindow()
            }

            AppResult.Success(snoozeUntilMillis)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "Error al posponer el recordatorio", e)
        }
    }

    private fun resolveTargetReminder(
        existingReminders: List<TaskReminder>,
        reminderId: Long?,
    ): TaskReminder? {
        if (reminderId != null) {
            existingReminders.firstOrNull { it.id == reminderId }?.let { return it }
        }
        existingReminders
            .filter { it.status == ReminderStatus.FIRED }
            .maxByOrNull { it.lastFiredAtEpochMillis ?: it.triggerAtEpochMillis }
            ?.let { return it }

        existingReminders
            .filter { it.status == ReminderStatus.SCHEDULED }
            .minByOrNull { it.triggerAtEpochMillis }
            ?.let { return it }

        return existingReminders.firstOrNull { it.kind == ReminderKind.AT_DUE }
    }

    companion object {
        private const val MILLIS_PER_MINUTE = 60_000L
    }
}
