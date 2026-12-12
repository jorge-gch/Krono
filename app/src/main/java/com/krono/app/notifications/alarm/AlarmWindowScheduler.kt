package com.krono.app.notifications.alarm

import android.annotation.SuppressLint
import android.app.AlarmManager
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.scheduler.ExactAlarmPermissionChecker
import java.util.Collections
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rolling-window AlarmManager scheduler.
 *
 * Keeps at most [MAX_WINDOW_ALARMS] (100) upcoming `SCHEDULED` reminders within a
 * [ROLLING_HORIZON_DAYS] (14-day) horizon registered in OS [AlarmManager], staying
 * well below the 500-alarm per-UID cap while providing resilience if an individual
 * alarm fails.
 */
@Singleton
class AlarmWindowScheduler @Inject constructor(
    private val alarmManager: AlarmManager,
    private val reminderRepository: ReminderRepository,
    private val exactAlarmPermissionChecker: ExactAlarmPermissionChecker,
    private val pendingIntentFactory: ReminderPendingIntentFactory,
    private val triggerCalculator: ReminderTriggerCalculator,
    private val clockProvider: ClockProvider,
) {

    private val registeredReminderIds: MutableSet<Long> =
        Collections.synchronizedSet(LinkedHashSet())

    suspend fun syncWindow() {
        val nowMillis = clockProvider.nowMillis()
        val maxTriggerMillis = triggerCalculator.computeRollingWindowMaxEpochMillis(
            horizonDays = ROLLING_HORIZON_DAYS,
            nowMillis = nowMillis,
        )
        val upcoming = reminderRepository.getUpcomingScheduledReminders(
            limit = MAX_WINDOW_ALARMS,
            maxTriggerEpochMillis = maxTriggerMillis,
        ).filter { it.triggerAtEpochMillis >= nowMillis - RECENT_TRIGGER_TOLERANCE_MILLIS }

        val nextIds = upcoming.mapTo(LinkedHashSet(upcoming.size)) { it.id }

        val displacedIds = synchronized(registeredReminderIds) {
            registeredReminderIds.filter { it !in nextIds }
        }
        displacedIds.forEach(::cancelAlarm)

        upcoming.forEach(::scheduleSingleAlarm)
    }

    @SuppressLint("ScheduleExactAlarm")
    fun scheduleSingleAlarm(reminder: TaskReminder) {
        val pendingIntent = pendingIntentFactory.createAlarmPendingIntent(
            reminderId = reminder.id,
            taskId = reminder.taskId,
            scheduleVersion = reminder.scheduleVersion,
        )

        try {
            if (exactAlarmPermissionChecker.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminder.triggerAtEpochMillis,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminder.triggerAtEpochMillis,
                    pendingIntent,
                )
            }
            registeredReminderIds.add(reminder.id)
        } catch (_: SecurityException) {
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    reminder.triggerAtEpochMillis,
                    pendingIntent,
                )
                registeredReminderIds.add(reminder.id)
            }
        }
    }

    fun cancelAlarm(reminderId: Long) {
        val existing = pendingIntentFactory.findExistingAlarmPendingIntent(reminderId)
        if (existing != null) {
            runCatching { alarmManager.cancel(existing) }
            runCatching { existing.cancel() }
        }
        registeredReminderIds.remove(reminderId)
    }

    fun cancelAlarms(reminderIds: Collection<Long>) {
        reminderIds.distinct().forEach(::cancelAlarm)
    }

    companion object {
        const val MAX_WINDOW_ALARMS = 100
        const val ROLLING_HORIZON_DAYS = 14L
        private const val RECENT_TRIGGER_TOLERANCE_MILLIS = 60_000L
    }
}
