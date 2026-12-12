package com.krono.app.notifications.alarm

import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.ReminderKind
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderTriggerCalculator @Inject constructor(
    private val clockProvider: ClockProvider,
) {

    fun computeTriggerEpochMillis(
        dueDate: LocalDate,
        dueTime: LocalTime?,
        kind: ReminderKind,
        offsetMinutes: Int,
        defaultReminderTime: LocalTime,
        zoneId: ZoneId = clockProvider.zoneId(),
    ): Long = DateTimeCalculator.computeReminderTriggerEpochMillis(
        dueDate = dueDate,
        dueTime = dueTime,
        kind = kind,
        offsetMinutes = offsetMinutes,
        defaultReminderTime = defaultReminderTime,
        zoneId = zoneId,
    )

    fun computeDueAtEpochMillis(
        dueDate: LocalDate?,
        dueTime: LocalTime?,
        zoneId: ZoneId = clockProvider.zoneId(),
    ): Long? = DateTimeCalculator.computeDueAtEpochMillis(
        dueDate = dueDate,
        dueTime = dueTime,
        zoneId = zoneId,
    )

    fun computeSnoozeTriggerEpochMillis(
        snoozeMinutes: Int,
        nowMillis: Long = clockProvider.nowMillis(),
    ): Long = nowMillis + snoozeMinutes.coerceAtLeast(1) * MILLIS_PER_MINUTE

    fun computeNextRepeatTriggerEpochMillis(
        repeatIntervalMinutes: Int,
        nowMillis: Long = clockProvider.nowMillis(),
    ): Long = nowMillis + repeatIntervalMinutes.coerceAtLeast(1) * MILLIS_PER_MINUTE

    fun computeRollingWindowMaxEpochMillis(
        horizonDays: Long = AlarmWindowScheduler.ROLLING_HORIZON_DAYS,
        nowMillis: Long = clockProvider.nowMillis(),
    ): Long = nowMillis + horizonDays.coerceAtLeast(1L) * MILLIS_PER_DAY

    companion object {
        private const val MILLIS_PER_MINUTE = 60_000L
        private const val MILLIS_PER_DAY = 86_400_000L
    }
}
