package com.krono.app.core.time

import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.TaskStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

object DateTimeCalculator {

    private const val MILLIS_PER_MINUTE = 60_000L

    /**
     * Converts floating local date/time to UTC epoch millis using [zoneId].
     * - DST spring-forward gap: [ZonedDateTime.of] shifts forward to the next valid local instant.
     * - DST fall-back overlap: [ZonedDateTime.withEarlierOffsetAtOverlap] picks the first occurrence.
     */
    fun toEpochMillis(
        date: LocalDate,
        time: LocalTime,
        zoneId: ZoneId,
    ): Long = ZonedDateTime.of(date, time, zoneId)
        .withEarlierOffsetAtOverlap()
        .toInstant()
        .toEpochMilli()

    /**
     * Computes cached UTC epoch millis for task due ordering & overdue queries.
     * - Timed tasks: exact local due date + due time.
     * - All-day tasks (`dueTime == null`): end of [dueDate] (`startOfNextDay - 1 ms`) so the task
     *   remains pending throughout [dueDate] and becomes overdue on `dueDate + 1`.
     */
    fun computeDueAtEpochMillis(
        dueDate: LocalDate?,
        dueTime: LocalTime?,
        zoneId: ZoneId,
    ): Long? {
        if (dueDate == null) return null
        return if (dueTime != null) {
            toEpochMillis(dueDate, dueTime, zoneId)
        } else {
            startOfDayEpochMillis(dueDate.plusDays(1), zoneId) - 1L
        }
    }

    /**
     * Computes the exact UTC alarm trigger timestamp for a reminder slot.
     * For all-day tasks (`dueTime == null`), uses [defaultReminderTime] as the base wall-clock time;
     * for [ReminderKind.OVERDUE] on all-day tasks, triggers on `dueDate + 1` at [defaultReminderTime].
     */
    fun computeReminderTriggerEpochMillis(
        dueDate: LocalDate,
        dueTime: LocalTime?,
        kind: ReminderKind,
        offsetMinutes: Int,
        defaultReminderTime: LocalTime,
        zoneId: ZoneId,
    ): Long {
        val safeOffset = offsetMinutes.coerceAtLeast(0)
        return when (kind) {
            ReminderKind.BEFORE_DUE -> {
                val baseMillis = toEpochMillis(dueDate, dueTime ?: defaultReminderTime, zoneId)
                baseMillis - safeOffset * MILLIS_PER_MINUTE
            }

            ReminderKind.AT_DUE -> {
                toEpochMillis(dueDate, dueTime ?: defaultReminderTime, zoneId)
            }

            ReminderKind.OVERDUE -> {
                if (dueTime != null) {
                    toEpochMillis(dueDate, dueTime, zoneId) + safeOffset * MILLIS_PER_MINUTE
                } else {
                    toEpochMillis(dueDate.plusDays(1), defaultReminderTime, zoneId)
                }
            }
        }
    }

    fun isTaskOverdue(
        status: TaskStatus,
        dueDate: LocalDate?,
        dueTime: LocalTime?,
        nowDate: LocalDate,
        nowTime: LocalTime,
    ): Boolean {
        if (status != TaskStatus.PENDING || dueDate == null) return false
        return when {
            dueDate.isBefore(nowDate) -> true
            dueDate.isEqual(nowDate) && dueTime != null -> dueTime.isBefore(nowTime)
            else -> false
        }
    }

    fun startOfDayEpochMillis(date: LocalDate, zoneId: ZoneId): Long =
        date.atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun endOfDayExclusiveEpochMillis(date: LocalDate, zoneId: ZoneId): Long =
        date.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun epochMillisToLocalDate(epochMillis: Long, zoneId: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()

    fun startOfWeek(date: LocalDate, firstDayOfWeek: DayOfWeek): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
}
