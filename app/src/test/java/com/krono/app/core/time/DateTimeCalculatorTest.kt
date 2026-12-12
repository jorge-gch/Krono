package com.krono.app.core.time

import com.google.common.truth.Truth.assertThat
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.TaskStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Test

class DateTimeCalculatorTest {

    private val newYork = ZoneId.of("America/New_York")
    private val bogota = ZoneId.of("America/Bogota")

    @Test
    fun toEpochMillis_handlesDstSpringForwardGapWithoutCrashing() {
        // 2026-03-08 02:30 does not exist in America/New_York (clocks jump 02:00 -> 03:00 EDT/-04:00)
        val millis = DateTimeCalculator.toEpochMillis(
            date = LocalDate.of(2026, 3, 8),
            time = LocalTime.of(2, 30),
            zoneId = newYork,
        )
        val resolved = Instant.ofEpochMilli(millis).atZone(newYork)

        assertThat(resolved.toLocalDate()).isEqualTo(LocalDate.of(2026, 3, 8))
        assertThat(resolved.toLocalTime()).isEqualTo(LocalTime.of(3, 30))
        assertThat(resolved.offset).isEqualTo(ZoneOffset.ofHours(-4))
    }

    @Test
    fun toEpochMillis_handlesDstFallBackOverlapPickingEarlierOffset() {
        // 2026-11-01 01:30 occurs twice in America/New_York: first EDT (-04:00), then EST (-05:00)
        val millis = DateTimeCalculator.toEpochMillis(
            date = LocalDate.of(2026, 11, 1),
            time = LocalTime.of(1, 30),
            zoneId = newYork,
        )
        val resolved = Instant.ofEpochMilli(millis).atZone(newYork)

        assertThat(resolved.toLocalDate()).isEqualTo(LocalDate.of(2026, 11, 1))
        assertThat(resolved.toLocalTime()).isEqualTo(LocalTime.of(1, 30))
        assertThat(resolved.offset).isEqualTo(ZoneOffset.ofHours(-4))
    }

    @Test
    fun computeDueAtEpochMillis_allDayTaskEndsAtLastMillisecondOfDay() {
        val dueDate = LocalDate.of(2026, 5, 20)
        val dueEpoch = DateTimeCalculator.computeDueAtEpochMillis(
            dueDate = dueDate,
            dueTime = null,
            zoneId = bogota,
        )!!
        val startOfNextDay = DateTimeCalculator.startOfDayEpochMillis(dueDate.plusDays(1), bogota)

        assertThat(dueEpoch).isEqualTo(startOfNextDay - 1L)
        assertThat(DateTimeCalculator.computeDueAtEpochMillis(null, null, bogota)).isNull()
    }

    @Test
    fun computeReminderTriggerEpochMillis_handlesTimedAndAllDayTasks() {
        val dueDate = LocalDate.of(2026, 5, 20)
        val defaultTime = LocalTime.of(9, 0)

        // Timed task: 14:00
        val atDue = DateTimeCalculator.computeReminderTriggerEpochMillis(
            dueDate = dueDate,
            dueTime = LocalTime.of(14, 0),
            kind = ReminderKind.AT_DUE,
            offsetMinutes = 0,
            defaultReminderTime = defaultTime,
            zoneId = bogota,
        )
        val before15 = DateTimeCalculator.computeReminderTriggerEpochMillis(
            dueDate = dueDate,
            dueTime = LocalTime.of(14, 0),
            kind = ReminderKind.BEFORE_DUE,
            offsetMinutes = 15,
            defaultReminderTime = defaultTime,
            zoneId = bogota,
        )
        val overdue15 = DateTimeCalculator.computeReminderTriggerEpochMillis(
            dueDate = dueDate,
            dueTime = LocalTime.of(14, 0),
            kind = ReminderKind.OVERDUE,
            offsetMinutes = 15,
            defaultReminderTime = defaultTime,
            zoneId = bogota,
        )

        assertThat(atDue - before15).isEqualTo(15 * 60_000L)
        assertThat(overdue15 - atDue).isEqualTo(15 * 60_000L)

        // All-day task: AT_DUE uses defaultReminderTime (09:00), OVERDUE triggers next day at 09:00
        val allDayAtDue = DateTimeCalculator.computeReminderTriggerEpochMillis(
            dueDate = dueDate,
            dueTime = null,
            kind = ReminderKind.AT_DUE,
            offsetMinutes = 0,
            defaultReminderTime = defaultTime,
            zoneId = bogota,
        )
        val allDayOverdue = DateTimeCalculator.computeReminderTriggerEpochMillis(
            dueDate = dueDate,
            dueTime = null,
            kind = ReminderKind.OVERDUE,
            offsetMinutes = 15,
            defaultReminderTime = defaultTime,
            zoneId = bogota,
        )
        assertThat(allDayAtDue).isEqualTo(DateTimeCalculator.toEpochMillis(dueDate, defaultTime, bogota))
        assertThat(allDayOverdue).isEqualTo(
            DateTimeCalculator.toEpochMillis(dueDate.plusDays(1), defaultTime, bogota),
        )
    }

    @Test
    fun isTaskOverdue_respectsDateTimeAndCompletionStatus() {
        val today = LocalDate.of(2026, 5, 20)
        val nowTime = LocalTime.of(10, 0)

        // All-day task today is NOT overdue
        assertThat(
            DateTimeCalculator.isTaskOverdue(TaskStatus.PENDING, today, null, today, nowTime),
        ).isFalse()

        // All-day task yesterday IS overdue
        assertThat(
            DateTimeCalculator.isTaskOverdue(TaskStatus.PENDING, today.minusDays(1), null, today, nowTime),
        ).isTrue()

        // Timed task 09:59 today IS overdue; 10:00 is NOT yet overdue
        assertThat(
            DateTimeCalculator.isTaskOverdue(TaskStatus.PENDING, today, LocalTime.of(9, 59), today, nowTime),
        ).isTrue()
        assertThat(
            DateTimeCalculator.isTaskOverdue(TaskStatus.PENDING, today, LocalTime.of(10, 0), today, nowTime),
        ).isFalse()

        // Completed past task is NOT overdue
        assertThat(
            DateTimeCalculator.isTaskOverdue(TaskStatus.COMPLETED, today.minusDays(5), LocalTime.of(8, 0), today, nowTime),
        ).isFalse()
    }

    @Test
    fun startOfWeek_respectsMondaySundayAndSaturday() {
        // 2026-05-20 is a Wednesday
        val wednesday = LocalDate.of(2026, 5, 20)

        assertThat(DateTimeCalculator.startOfWeek(wednesday, DayOfWeek.MONDAY))
            .isEqualTo(LocalDate.of(2026, 5, 18))
        assertThat(DateTimeCalculator.startOfWeek(wednesday, DayOfWeek.SUNDAY))
            .isEqualTo(LocalDate.of(2026, 5, 17))
        assertThat(DateTimeCalculator.startOfWeek(wednesday, DayOfWeek.SATURDAY))
            .isEqualTo(LocalDate.of(2026, 5, 16))
    }
}
