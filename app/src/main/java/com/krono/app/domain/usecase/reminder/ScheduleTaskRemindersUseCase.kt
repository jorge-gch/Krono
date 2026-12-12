package com.krono.app.domain.usecase.reminder

import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class ScheduleTaskRemindersUseCase @Inject constructor(
    private val reminderRepository: ReminderRepository,
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
    private val clockProvider: ClockProvider,
) {

    /**
     * Pure deterministic builder for all reminder slots of [task].
     *
     * Rules:
     * - [ReminderKind.BEFORE_DUE] slots (e.g. 5/15/30/60 min) NEVER inherit persistence
     *   (`isPersistent = false`) and are omitted if their trigger is already `<= nowMillis`.
     * - When `task.isPersistentReminder == true`, an [ReminderKind.AT_DUE] slot is guaranteed
     *   as the persistence anchor (`isPersistent = true`), even if [includeAtDue] is `false`.
     * - [ReminderKind.OVERDUE] is created ONLY when `preferences.overdueNotificationsEnabled`
     *   is `true` AND `!task.isPersistentReminder` (eliminating collision with persistent repeats)
     *   AND `task.overdueNotifiedAtMillis == null`.
     */
    fun buildRemindersForTask(
        task: Task,
        beforeOffsetsMinutes: Set<Int>,
        includeAtDue: Boolean,
        preferences: UserPreferences,
        nowMillis: Long,
        zoneId: ZoneId,
    ): List<TaskReminder> {
        val dueDate = task.dueDate ?: return emptyList()
        if (task.isCompleted) return emptyList()

        val defaultReminderTime = preferences.defaultReminderTime
        val repeatInterval = (task.repeatIntervalMinutes ?: preferences.persistentRepeatIntervalMinutes)
            .coerceAtLeast(1)
        val maxRepeats = resolveMaxRepeats(task, preferences)
        val result = mutableListOf<TaskReminder>()

        beforeOffsetsMinutes
            .asSequence()
            .filter { it > 0 }
            .distinct()
            .sorted()
            .forEach { offsetMinutes ->
                val triggerAt = DateTimeCalculator.computeReminderTriggerEpochMillis(
                    dueDate = dueDate,
                    dueTime = task.dueTime,
                    kind = ReminderKind.BEFORE_DUE,
                    offsetMinutes = offsetMinutes,
                    defaultReminderTime = defaultReminderTime,
                    zoneId = zoneId,
                )
                if (triggerAt > nowMillis) {
                    result += TaskReminder(
                        taskId = task.id,
                        kind = ReminderKind.BEFORE_DUE,
                        offsetMinutes = offsetMinutes,
                        triggerAtEpochMillis = triggerAt,
                        status = ReminderStatus.SCHEDULED,
                        isPersistent = false,
                        repeatIntervalMinutes = repeatInterval,
                        maxRepeats = maxRepeats,
                        createdAtMillis = nowMillis,
                        updatedAtMillis = nowMillis,
                    )
                }
            }

        val shouldCreateAtDue = includeAtDue || task.isPersistentReminder
        if (shouldCreateAtDue) {
            val atDueTrigger = DateTimeCalculator.computeReminderTriggerEpochMillis(
                dueDate = dueDate,
                dueTime = task.dueTime,
                kind = ReminderKind.AT_DUE,
                offsetMinutes = 0,
                defaultReminderTime = defaultReminderTime,
                zoneId = zoneId,
            )
            if (atDueTrigger > nowMillis) {
                result += TaskReminder(
                    taskId = task.id,
                    kind = ReminderKind.AT_DUE,
                    offsetMinutes = 0,
                    triggerAtEpochMillis = atDueTrigger,
                    status = ReminderStatus.SCHEDULED,
                    isPersistent = task.isPersistentReminder,
                    repeatIntervalMinutes = repeatInterval,
                    maxRepeats = maxRepeats,
                    createdAtMillis = nowMillis,
                    updatedAtMillis = nowMillis,
                )
            }
        }

        if (preferences.overdueNotificationsEnabled &&
            !task.isPersistentReminder &&
            task.overdueNotifiedAtMillis == null
        ) {
            val graceMinutes = preferences.overdueGraceMinutes.coerceAtLeast(1)
            val overdueTrigger = DateTimeCalculator.computeReminderTriggerEpochMillis(
                dueDate = dueDate,
                dueTime = task.dueTime,
                kind = ReminderKind.OVERDUE,
                offsetMinutes = graceMinutes,
                defaultReminderTime = defaultReminderTime,
                zoneId = zoneId,
            )
            if (overdueTrigger > nowMillis) {
                result += TaskReminder(
                    taskId = task.id,
                    kind = ReminderKind.OVERDUE,
                    offsetMinutes = graceMinutes,
                    triggerAtEpochMillis = overdueTrigger,
                    status = ReminderStatus.SCHEDULED,
                    isPersistent = false,
                    repeatIntervalMinutes = repeatInterval,
                    maxRepeats = maxRepeats,
                    createdAtMillis = nowMillis,
                    updatedAtMillis = nowMillis,
                )
            }
        }

        return result.sortedBy { it.triggerAtEpochMillis }
    }

    suspend operator fun invoke(
        task: Task,
        beforeOffsetsMinutes: Set<Int>,
        includeAtDue: Boolean,
    ): AppResult<Unit> = try {
        val preferences = settingsRepository.getPreferences()
        val nowMillis = clockProvider.nowMillis()
        val zoneId = clockProvider.zoneId()

        val previousIds = reminderRepository.getScheduledReminderIdsForTask(task.id)
        if (previousIds.isNotEmpty()) {
            reminderScheduler.cancelAlarms(previousIds)
        }

        val reminders = buildRemindersForTask(
            task = task,
            beforeOffsetsMinutes = beforeOffsetsMinutes,
            includeAtDue = includeAtDue,
            preferences = preferences,
            nowMillis = nowMillis,
            zoneId = zoneId,
        )

        reminderRepository.replaceRemindersForTask(task.id, reminders)

        if (task.isCompleted || (task.dueAtEpochMillis != null && task.dueAtEpochMillis > nowMillis)) {
            notificationDispatcher.cancelTaskNotification(task.id)
        }

        if (preferences.notificationsEnabled) {
            reminderScheduler.syncWindow()
        }
        AppResult.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Error(e.message ?: "Error al programar recordatorios", e)
    }

    companion object {
        internal fun resolveMaxRepeats(task: Task, preferences: UserPreferences): Int {
            val configured = if (
                task.maxRepeatCount > 0 && task.maxRepeatCount != Task.DEFAULT_MAX_REPEATS
            ) {
                task.maxRepeatCount
            } else {
                preferences.persistentMaxRepeats
            }
            return configured.coerceAtLeast(1)
        }
    }
}
