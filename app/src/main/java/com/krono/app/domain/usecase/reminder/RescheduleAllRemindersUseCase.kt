package com.krono.app.domain.usecase.reminder

import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import java.time.ZoneId
import javax.inject.Inject

class RescheduleAllRemindersUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val reminderRepository: ReminderRepository,
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler,
    private val notificationDispatcher: NotificationDispatcher,
    private val clockProvider: ClockProvider,
) {

    suspend operator fun invoke(reason: String = REASON_MANUAL) {
        clockProvider.refresh()
        val preferences = settingsRepository.getPreferences()
        val nowMillis = clockProvider.nowMillis()
        val zoneId = clockProvider.zoneId()

        if (!preferences.notificationsEnabled) {
            val (activeReminderIds, _) = reminderRepository.getActiveReminderIdsAndTaskIds()
            if (activeReminderIds.isNotEmpty()) {
                reminderScheduler.cancelAlarms(activeReminderIds)
            }
            notificationDispatcher.cancelAllNotifications()
            return
        }

        if (reason in WALL_CLOCK_RECALCULATION_REASONS) {
            recalculateWallClockTimestamps(
                reason = reason,
                preferences = preferences,
                nowMillis = nowMillis,
                zoneId = zoneId,
            )
        }

        val sweep = processMissedAndOverdueReminders(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            preferences = preferences,
            nowMillis = nowMillis,
            zoneId = zoneId,
        )

        if (sweep.cancelledAlarmIds.isNotEmpty()) {
            reminderScheduler.cancelAlarms(sweep.cancelledAlarmIds)
        }
        if (sweep.cancelledTaskNotificationIds.isNotEmpty()) {
            notificationDispatcher.cancelTaskNotifications(sweep.cancelledTaskNotificationIds)
        }

        dispatchSweepNotifications(
            notificationDispatcher = notificationDispatcher,
            sweep = sweep,
        )

        reminderScheduler.syncWindow()
    }

    private suspend fun recalculateWallClockTimestamps(
        reason: String,
        preferences: UserPreferences,
        nowMillis: Long,
        zoneId: ZoneId,
    ) {
        taskRepository.runInTransaction {
            val pendingTasks = taskRepository.getAllPendingTasksWithDueDate()
            val tasksById = pendingTasks.associateBy { it.id }

            pendingTasks.forEach { task ->
                val recomputedDueAt = DateTimeCalculator.computeDueAtEpochMillis(
                    dueDate = task.dueDate,
                    dueTime = task.dueTime,
                    zoneId = zoneId,
                )
                if (recomputedDueAt != task.dueAtEpochMillis) {
                    taskRepository.updateTaskDueEpochMillis(
                        taskId = task.id,
                        dueAtEpochMillis = recomputedDueAt,
                        updatedAtMillis = nowMillis,
                    )
                }
            }

            val scheduledReminders = reminderRepository.getAllScheduledReminders()
            scheduledReminders.forEach { reminder ->
                val task = tasksById[reminder.taskId]
                if (task == null || task.dueDate == null) {
                    reminderRepository.markRemindersCancelledForTask(reminder.taskId, nowMillis)
                    return@forEach
                }

                val isActiveAbsoluteSnooze = reminder.snoozeCount > 0 &&
                    task.snoozedUntilEpochMillis != null &&
                    task.snoozedUntilEpochMillis == reminder.triggerAtEpochMillis
                val isMidPersistentRepeatBurst = reminder.isPersistent && reminder.repeatCount > 0

                if (reason == REASON_TIMEZONE_CHANGED &&
                    (isActiveAbsoluteSnooze || isMidPersistentRepeatBurst)
                ) {
                    return@forEach
                }

                val effectiveOffset = if (reminder.kind == ReminderKind.OVERDUE) {
                    preferences.overdueGraceMinutes.coerceAtLeast(1)
                } else {
                    reminder.offsetMinutes
                }
                val recomputedTrigger = DateTimeCalculator.computeReminderTriggerEpochMillis(
                    dueDate = task.dueDate,
                    dueTime = task.dueTime,
                    kind = reminder.kind,
                    offsetMinutes = effectiveOffset,
                    defaultReminderTime = preferences.defaultReminderTime,
                    zoneId = zoneId,
                )
                if (recomputedTrigger != reminder.triggerAtEpochMillis) {
                    reminderRepository.updateTriggerTimeAndBumpVersion(
                        reminderId = reminder.id,
                        triggerAtEpochMillis = recomputedTrigger,
                        updatedAtMillis = nowMillis,
                    )
                }
            }
        }
    }

    internal data class MissedSweepResult(
        val overdueToNotify: List<Pair<TaskWithDetails, TaskReminder>>,
        val upcomingToNotify: List<Pair<TaskWithDetails, TaskReminder>>,
        val cancelledAlarmIds: List<Long>,
        val cancelledTaskNotificationIds: List<Long>,
    )

    companion object {
        const val REASON_BOOT_COMPLETED = "boot_completed"
        const val REASON_PACKAGE_REPLACED = "package_replaced"
        const val REASON_TIME_SET = "time_set"
        const val REASON_TIMEZONE_CHANGED = "timezone_changed"
        const val REASON_PERMISSION_CHANGED = "permission_changed"
        const val REASON_PREFERENCES_UPDATED = "preferences_updated"
        const val REASON_BACKUP_IMPORTED = "backup_imported"
        const val REASON_APP_START = "app_start"
        const val REASON_MANUAL = "manual"

        const val OVERDUE_SUMMARY_THRESHOLD = 3
        private const val RECENT_MISSED_ADVANCE_WINDOW_MILLIS = 60 * 60_000L
        private const val MILLIS_PER_MINUTE = 60_000L

        private val WALL_CLOCK_RECALCULATION_REASONS = setOf(
            REASON_BOOT_COMPLETED,
            REASON_TIME_SET,
            REASON_TIMEZONE_CHANGED,
            REASON_PREFERENCES_UPDATED,
            REASON_BACKUP_IMPORTED,
        )

        internal suspend fun processMissedAndOverdueReminders(
            taskRepository: TaskRepository,
            reminderRepository: ReminderRepository,
            preferences: UserPreferences,
            nowMillis: Long,
            zoneId: ZoneId,
        ): MissedSweepResult = taskRepository.runInTransaction {
            val overdueMap = linkedMapOf<Long, Pair<TaskWithDetails, TaskReminder>>()
            val upcomingToNotify = mutableListOf<Pair<TaskWithDetails, TaskReminder>>()
            val cancelledAlarmIds = mutableListOf<Long>()
            val cancelledTaskNotificationIds = mutableListOf<Long>()

            val pastScheduled = reminderRepository.getDueOrPastScheduledReminders(nowMillis)
            val pastByTask = pastScheduled.groupBy { it.taskId }

            pastByTask.forEach { (taskId, pastReminders) ->
                val details = taskRepository.getTaskWithDetails(taskId)
                if (details == null || details.task.status != TaskStatus.PENDING) {
                    reminderRepository.markRemindersCancelledForTask(taskId, nowMillis)
                    cancelledAlarmIds += pastReminders.map { it.id }
                    cancelledTaskNotificationIds += taskId
                    return@forEach
                }

                val task = details.task
                val isTaskOverdue = task.dueAtEpochMillis != null && task.dueAtEpochMillis < nowMillis

                if (isTaskOverdue) {
                    val beforeDueIds = pastReminders
                        .filter { it.kind == ReminderKind.BEFORE_DUE }
                        .map { it.id }
                    if (beforeDueIds.isNotEmpty()) {
                        reminderRepository.markRemindersDismissed(beforeDueIds, nowMillis)
                        cancelledAlarmIds += beforeDueIds
                    }

                    val persistentPast = pastReminders.firstOrNull { it.isPersistent }
                    if (persistentPast != null) {
                        val won = if (persistentPast.repeatCount < persistentPast.maxRepeats) {
                            val nextTrigger = nowMillis +
                                persistentPast.repeatIntervalMinutes.coerceAtLeast(1) * MILLIS_PER_MINUTE
                            reminderRepository.reschedulePersistentRepeatIfScheduled(
                                reminderId = persistentPast.id,
                                expectedVersion = persistentPast.scheduleVersion,
                                nextTriggerMillis = nextTrigger,
                                firedAtMillis = nowMillis,
                            )
                        } else {
                            reminderRepository.markFiredIfScheduled(
                                reminderId = persistentPast.id,
                                expectedVersion = persistentPast.scheduleVersion,
                                firedAtMillis = nowMillis,
                            )
                        }
                        if (won && task.overdueNotifiedAtMillis == null) {
                            taskRepository.updateTaskOverdueNotifiedAt(task.id, nowMillis, nowMillis)
                            overdueMap[task.id] = details to persistentPast.copy(
                                lastFiredAtEpochMillis = nowMillis,
                            )
                        }
                        val nonPersistentOthers = pastReminders
                            .filter { it.id != persistentPast.id && it.kind != ReminderKind.BEFORE_DUE }
                            .map { it.id }
                        if (nonPersistentOthers.isNotEmpty()) {
                            reminderRepository.markRemindersDismissed(nonPersistentOthers, nowMillis)
                            cancelledAlarmIds += nonPersistentOthers
                        }
                    } else {
                        val dueOrOverdue = pastReminders.filter { it.kind != ReminderKind.BEFORE_DUE }
                        val primary = dueOrOverdue.lastOrNull()
                        val others = dueOrOverdue.dropLast(1).map { it.id }
                        if (others.isNotEmpty()) {
                            reminderRepository.markRemindersDismissed(others, nowMillis)
                            cancelledAlarmIds += others
                        }
                        if (primary != null) {
                            val shouldNotifyOverdue = preferences.overdueNotificationsEnabled &&
                                task.overdueNotifiedAtMillis == null &&
                                !reminderRepository.hasActivePersistentReminder(task.id)
                            if (shouldNotifyOverdue) {
                                val won = reminderRepository.markFiredIfScheduled(
                                    reminderId = primary.id,
                                    expectedVersion = primary.scheduleVersion,
                                    firedAtMillis = nowMillis,
                                )
                                if (won) {
                                    taskRepository.updateTaskOverdueNotifiedAt(task.id, nowMillis, nowMillis)
                                    overdueMap[task.id] = details to primary.copy(
                                        status = ReminderStatus.FIRED,
                                        lastFiredAtEpochMillis = nowMillis,
                                    )
                                }
                            } else {
                                reminderRepository.markRemindersDismissed(listOf(primary.id), nowMillis)
                                cancelledAlarmIds += primary.id
                            }
                        }
                    }
                } else {
                    val hasFutureReminder = details.reminders.any {
                        it.status == ReminderStatus.SCHEDULED && it.triggerAtEpochMillis > nowMillis
                    }
                    if (hasFutureReminder) {
                        val ids = pastReminders.map { it.id }
                        reminderRepository.markRemindersDismissed(ids, nowMillis)
                        cancelledAlarmIds += ids
                    } else {
                        val latest = pastReminders.maxByOrNull { it.triggerAtEpochMillis }
                        val obsolete = pastReminders.filter { it.id != latest?.id }.map { it.id }
                        if (obsolete.isNotEmpty()) {
                            reminderRepository.markRemindersDismissed(obsolete, nowMillis)
                            cancelledAlarmIds += obsolete
                        }
                        if (latest != null) {
                            val ageMillis = nowMillis - latest.triggerAtEpochMillis
                            if (ageMillis <= RECENT_MISSED_ADVANCE_WINDOW_MILLIS) {
                                val won = reminderRepository.markFiredIfScheduled(
                                    reminderId = latest.id,
                                    expectedVersion = latest.scheduleVersion,
                                    firedAtMillis = nowMillis,
                                )
                                if (won) {
                                    upcomingToNotify += details to latest.copy(
                                        status = ReminderStatus.FIRED,
                                        lastFiredAtEpochMillis = nowMillis,
                                    )
                                }
                            } else {
                                reminderRepository.markRemindersDismissed(listOf(latest.id), nowMillis)
                                cancelledAlarmIds += latest.id
                            }
                        }
                    }
                }
            }

            if (preferences.overdueNotificationsEnabled) {
                val overduePendingTasks = taskRepository.getOverduePendingTasksNotNotified(nowMillis)
                val graceMinutes = preferences.overdueGraceMinutes.coerceAtLeast(1)
                overduePendingTasks.forEach { details ->
                    val task = details.task
                    if (task.id in overdueMap) return@forEach
                    val dueDate = task.dueDate ?: return@forEach
                    if (reminderRepository.hasActivePersistentReminder(task.id)) return@forEach

                    val overdueTrigger = DateTimeCalculator.computeReminderTriggerEpochMillis(
                        dueDate = dueDate,
                        dueTime = task.dueTime,
                        kind = ReminderKind.OVERDUE,
                        offsetMinutes = graceMinutes,
                        defaultReminderTime = preferences.defaultReminderTime,
                        zoneId = zoneId,
                    )
                    if (nowMillis < overdueTrigger) return@forEach

                    val existingOverdue = details.reminders.firstOrNull {
                        it.kind == ReminderKind.OVERDUE && it.status == ReminderStatus.SCHEDULED
                    }
                    if (existingOverdue != null) {
                        val won = reminderRepository.markFiredIfScheduled(
                            reminderId = existingOverdue.id,
                            expectedVersion = existingOverdue.scheduleVersion,
                            firedAtMillis = nowMillis,
                        )
                        if (!won) return@forEach
                        taskRepository.updateTaskOverdueNotifiedAt(task.id, nowMillis, nowMillis)
                        overdueMap[task.id] = details to existingOverdue.copy(
                            status = ReminderStatus.FIRED,
                            lastFiredAtEpochMillis = nowMillis,
                        )
                    } else {
                        taskRepository.updateTaskOverdueNotifiedAt(task.id, nowMillis, nowMillis)
                        val displayReminder = details.reminders.firstOrNull {
                            it.kind == ReminderKind.OVERDUE
                        } ?: TaskReminder(
                            id = 0L,
                            taskId = task.id,
                            kind = ReminderKind.OVERDUE,
                            offsetMinutes = graceMinutes,
                            triggerAtEpochMillis = overdueTrigger,
                            status = ReminderStatus.FIRED,
                            isPersistent = false,
                            lastFiredAtEpochMillis = nowMillis,
                            createdAtMillis = nowMillis,
                            updatedAtMillis = nowMillis,
                        )
                        overdueMap[task.id] = details to displayReminder
                    }
                }
            }

            MissedSweepResult(
                overdueToNotify = overdueMap.values.toList(),
                upcomingToNotify = upcomingToNotify,
                cancelledAlarmIds = cancelledAlarmIds,
                cancelledTaskNotificationIds = cancelledTaskNotificationIds.distinct(),
            )
        }

        internal fun dispatchSweepNotifications(
            notificationDispatcher: NotificationDispatcher,
            sweep: MissedSweepResult,
        ) {
            if (sweep.overdueToNotify.size > OVERDUE_SUMMARY_THRESHOLD) {
                notificationDispatcher.showOverdueSummary(
                    sweep.overdueToNotify.map { (details, _) -> details },
                )
            } else {
                sweep.overdueToNotify.forEach { (details, reminder) ->
                    notificationDispatcher.showTaskReminder(
                        taskWithDetails = details,
                        reminder = reminder,
                        isOverdueState = true,
                    )
                }
            }

            sweep.upcomingToNotify.forEach { (details, reminder) ->
                notificationDispatcher.showTaskReminder(
                    taskWithDetails = details,
                    reminder = reminder,
                    isOverdueState = false,
                )
            }
        }
    }
}
