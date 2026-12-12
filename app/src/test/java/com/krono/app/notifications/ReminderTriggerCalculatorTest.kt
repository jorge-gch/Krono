package com.krono.app.notifications

import com.google.common.truth.Truth.assertThat
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.domain.usecase.reminder.ScheduleTaskRemindersUseCase
import com.krono.app.notifications.alarm.ReminderTriggerCalculator
import com.krono.app.testutil.FakeClockProvider
import io.mockk.mockk
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Test

class ReminderTriggerCalculatorTest {

    private val bogotaZone = ZoneId.of("America/Bogota")
    private val newYorkZone = ZoneId.of("America/New_York")
    private val madridZone = ZoneId.of("Europe/Madrid")

    private val fakeClock = FakeClockProvider(
        initialInstant = ZonedDateTime.of(2026, 5, 20, 8, 0, 0, 0, bogotaZone).toInstant(),
        zone = bogotaZone,
    )
    private val calculator = ReminderTriggerCalculator(fakeClock)

    @Test
    fun computesStandardAdvanceAtDueAndOverdueOffsetsAccurately() {
        val dueDate = LocalDate.of(2026, 5, 20)
        val dueTime = LocalTime.of(15, 0)
        val defaultTime = LocalTime.of(9, 0)
        val dueMillis = ZonedDateTime.of(dueDate, dueTime, bogotaZone).toInstant().toEpochMilli()

        assertThat(
            calculator.computeTriggerEpochMillis(
                dueDate, dueTime, ReminderKind.BEFORE_DUE, 5, defaultTime, bogotaZone,
            ),
        ).isEqualTo(dueMillis - 5 * 60_000L)

        assertThat(
            calculator.computeTriggerEpochMillis(
                dueDate, dueTime, ReminderKind.BEFORE_DUE, 15, defaultTime, bogotaZone,
            ),
        ).isEqualTo(dueMillis - 15 * 60_000L)

        assertThat(
            calculator.computeTriggerEpochMillis(
                dueDate, dueTime, ReminderKind.BEFORE_DUE, 30, defaultTime, bogotaZone,
            ),
        ).isEqualTo(dueMillis - 30 * 60_000L)

        assertThat(
            calculator.computeTriggerEpochMillis(
                dueDate, dueTime, ReminderKind.BEFORE_DUE, 60, defaultTime, bogotaZone,
            ),
        ).isEqualTo(dueMillis - 60 * 60_000L)

        assertThat(
            calculator.computeTriggerEpochMillis(
                dueDate, dueTime, ReminderKind.AT_DUE, 0, defaultTime, bogotaZone,
            ),
        ).isEqualTo(dueMillis)

        assertThat(
            calculator.computeTriggerEpochMillis(
                dueDate, dueTime, ReminderKind.OVERDUE, 15, defaultTime, bogotaZone,
            ),
        ).isEqualTo(dueMillis + 15 * 60_000L)
    }

    @Test
    fun dateOnlyTaskUsesDefaultReminderTimeAndNextMorningForOverdue() {
        val dueDate = LocalDate.of(2026, 5, 20)
        val defaultTime = LocalTime.of(9, 30)

        val atDue = calculator.computeTriggerEpochMillis(
            dueDate = dueDate,
            dueTime = null,
            kind = ReminderKind.AT_DUE,
            offsetMinutes = 0,
            defaultReminderTime = defaultTime,
            zoneId = bogotaZone,
        )
        val expectedAtDue = ZonedDateTime.of(dueDate, defaultTime, bogotaZone).toInstant().toEpochMilli()
        assertThat(atDue).isEqualTo(expectedAtDue)

        val overdue = calculator.computeTriggerEpochMillis(
            dueDate = dueDate,
            dueTime = null,
            kind = ReminderKind.OVERDUE,
            offsetMinutes = 15,
            defaultReminderTime = defaultTime,
            zoneId = bogotaZone,
        )
        val expectedOverdue = ZonedDateTime.of(dueDate.plusDays(1), defaultTime, bogotaZone)
            .toInstant().toEpochMilli()
        assertThat(overdue).isEqualTo(expectedOverdue)
    }

    @Test
    fun dstSpringForwardGapShiftsDeterministicallyToNextValidInstant() {
        // America/New_York springs forward 2026-03-08 02:00 -> 03:00 EDT
        val springDate = LocalDate.of(2026, 3, 8)
        val nonexistentLocalTime = LocalTime.of(2, 30)

        val trigger = calculator.computeTriggerEpochMillis(
            dueDate = springDate,
            dueTime = nonexistentLocalTime,
            kind = ReminderKind.AT_DUE,
            offsetMinutes = 0,
            defaultReminderTime = LocalTime.of(9, 0),
            zoneId = newYorkZone,
        )

        val zoned = Instant.ofEpochMilli(trigger).atZone(newYorkZone)
        assertThat(zoned.toLocalDate()).isEqualTo(springDate)
        assertThat(zoned.toLocalTime()).isEqualTo(LocalTime.of(3, 30))
        assertThat(zoned.offset.totalSeconds).isEqualTo(-4 * 3600)
    }

    @Test
    fun dstFallBackOverlapPicksEarlierOffsetDeterministically() {
        // America/New_York falls back 2026-11-01 02:00 EDT -> 01:00 EST (01:30 occurs twice)
        val fallDate = LocalDate.of(2026, 11, 1)
        val ambiguousLocalTime = LocalTime.of(1, 30)

        val trigger = calculator.computeTriggerEpochMillis(
            dueDate = fallDate,
            dueTime = ambiguousLocalTime,
            kind = ReminderKind.AT_DUE,
            offsetMinutes = 0,
            defaultReminderTime = LocalTime.of(9, 0),
            zoneId = newYorkZone,
        )

        val zoned = Instant.ofEpochMilli(trigger).atZone(newYorkZone)
        assertThat(zoned.toLocalTime()).isEqualTo(ambiguousLocalTime)
        // Earlier offset at overlap is EDT (-04:00), avoiding duplicate second trigger
        assertThat(zoned.offset.totalSeconds).isEqualTo(-4 * 3600)
    }

    @Test
    fun timezoneTravelPreservesFloatingWallClockTimeInNewZone() {
        val dueDate = LocalDate.of(2026, 6, 15)
        val dueTime = LocalTime.of(15, 0)

        val bogotaTrigger = calculator.computeTriggerEpochMillis(
            dueDate, dueTime, ReminderKind.AT_DUE, 0, LocalTime.of(9, 0), bogotaZone,
        )
        val madridTrigger = calculator.computeTriggerEpochMillis(
            dueDate, dueTime, ReminderKind.AT_DUE, 0, LocalTime.of(9, 0), madridZone,
        )

        assertThat(Instant.ofEpochMilli(bogotaTrigger).atZone(bogotaZone).toLocalTime())
            .isEqualTo(LocalTime.of(15, 0))
        assertThat(Instant.ofEpochMilli(madridTrigger).atZone(madridZone).toLocalTime())
            .isEqualTo(LocalTime.of(15, 0))
        // Madrid in June is UTC+2, Bogota is UTC-5 -> 7 hours apart
        assertThat(bogotaTrigger - madridTrigger).isEqualTo(7 * 3_600_000L)
    }

    @Test
    fun buildRemindersForTask_omitsPastBeforeDue_anchorsPersistentAtDue_andSuppressesOverdueCollision() {
        val useCase = ScheduleTaskRemindersUseCase(
            reminderRepository = mockk(relaxed = true),
            settingsRepository = mockk(relaxed = true),
            reminderScheduler = mockk(relaxed = true),
            notificationDispatcher = mockk(relaxed = true),
            clockProvider = fakeClock,
        )

        val now = ZonedDateTime.of(2026, 5, 20, 14, 50, 0, 0, bogotaZone).toInstant().toEpochMilli()
        val dueDate = LocalDate.of(2026, 5, 20)
        val dueTime = LocalTime.of(15, 0)
        val preferences = UserPreferences(
            overdueNotificationsEnabled = true,
            overdueGraceMinutes = 15,
            persistentRepeatIntervalMinutes = 15,
            persistentMaxRepeats = 5,
        )

        // Task due in 10 min with persistence enabled and includeAtDue = false
        val persistentTask = Task(
            id = 42L,
            title = "Enviar informe urgente",
            dueDate = dueDate,
            dueTime = dueTime,
            isPersistentReminder = true,
        )

        val persistentReminders = useCase.buildRemindersForTask(
            task = persistentTask,
            beforeOffsetsMinutes = setOf(5, 15, 30, 60),
            includeAtDue = false,
            preferences = preferences,
            nowMillis = now,
            zoneId = bogotaZone,
        )

        // 15, 30, 60 min before are <= now -> omitted; only 5m BEFORE_DUE (non-persistent) and forced AT_DUE (persistent)
        assertThat(persistentReminders).hasSize(2)
        val before5 = persistentReminders.first { it.kind == ReminderKind.BEFORE_DUE }
        val atDue = persistentReminders.first { it.kind == ReminderKind.AT_DUE }

        assertThat(before5.offsetMinutes).isEqualTo(5)
        assertThat(before5.isPersistent).isFalse()
        assertThat(atDue.offsetMinutes).isEqualTo(0)
        assertThat(atDue.isPersistent).isTrue()
        // No OVERDUE slot when task is persistent (prevents collision at dueAt + 15m)
        assertThat(persistentReminders.none { it.kind == ReminderKind.OVERDUE }).isTrue()

        // Non-persistent task receives OVERDUE slot cleanly
        val normalTask = persistentTask.copy(isPersistentReminder = false)
        val normalReminders = useCase.buildRemindersForTask(
            task = normalTask,
            beforeOffsetsMinutes = setOf(5),
            includeAtDue = true,
            preferences = preferences,
            nowMillis = now,
            zoneId = bogotaZone,
        )
        assertThat(normalReminders.map { it.kind }).containsExactly(
            ReminderKind.BEFORE_DUE,
            ReminderKind.AT_DUE,
            ReminderKind.OVERDUE,
        ).inOrder()
        assertThat(normalReminders.all { !it.isPersistent }).isTrue()
    }
}
