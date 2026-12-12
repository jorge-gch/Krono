package com.krono.app.notifications

import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.domain.usecase.reminder.SnoozeReminderUseCase
import com.krono.app.testutil.FakeClockProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class SnoozeReminderUseCaseTest {

    private val zone = ZoneId.of("America/Bogota")
    private val nowInstant = ZonedDateTime.of(2026, 5, 20, 14, 55, 0, 0, zone).toInstant()
    private val nowMillis = nowInstant.toEpochMilli()
    private val dueMillis = ZonedDateTime.of(2026, 5, 20, 15, 0, 0, 0, zone).toInstant().toEpochMilli()

    private lateinit var taskRepository: TaskRepository
    private lateinit var reminderRepository: ReminderRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var reminderScheduler: ReminderScheduler
    private lateinit var notificationDispatcher: NotificationDispatcher
    private lateinit var clockProvider: FakeClockProvider
    private lateinit var useCase: SnoozeReminderUseCase

    @Before
    fun setUp() {
        taskRepository = mockk(relaxed = true)
        reminderRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        reminderScheduler = mockk(relaxed = true)
        notificationDispatcher = mockk(relaxed = true)
        clockProvider = FakeClockProvider(initialInstant = nowInstant, zone = zone)

        coEvery { taskRepository.runInTransaction(any<suspend () -> Any?>()) } coAnswers {
            firstArg<suspend () -> Any?>().invoke()
        }
        coEvery { settingsRepository.getPreferences() } returns UserPreferences(
            notificationsEnabled = true,
            defaultSnoozeMinutes = 10,
            persistentRepeatIntervalMinutes = 15,
            persistentMaxRepeats = 5,
        )

        useCase = SnoozeReminderUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            settingsRepository = settingsRepository,
            reminderScheduler = reminderScheduler,
            notificationDispatcher = notificationDispatcher,
            clockProvider = clockProvider,
        )
    }

    @Test
    fun snoozingBeforeDueAcrossPersistentAtDueCoalescesInheritsPersistenceAndSyncsTask() = runTest {
        val task = Task(
            id = 42L,
            title = "Pagar matrícula",
            dueDate = LocalDate.of(2026, 5, 20),
            dueTime = LocalTime.of(15, 0),
            dueAtEpochMillis = dueMillis,
            isPersistentReminder = true,
        )
        val before5 = TaskReminder(
            id = 101L,
            taskId = 42L,
            kind = ReminderKind.BEFORE_DUE,
            offsetMinutes = 5,
            triggerAtEpochMillis = nowMillis,
            status = ReminderStatus.FIRED,
            isPersistent = false,
        )
        val persistentAtDue = TaskReminder(
            id = 102L,
            taskId = 42L,
            kind = ReminderKind.AT_DUE,
            offsetMinutes = 0,
            triggerAtEpochMillis = dueMillis, // 15:00 <= 15:05 snoozeUntil
            status = ReminderStatus.SCHEDULED,
            isPersistent = true,
        )

        coEvery { taskRepository.getTaskById(42L) } returns task
        coEvery { reminderRepository.getRemindersForTask(42L) } returns listOf(before5, persistentAtDue)

        val result = useCase(taskId = 42L, reminderId = 101L)

        val expectedSnoozeUntil = nowMillis + 10 * 60_000L
        assertThat(result).isEqualTo(AppResult.Success(expectedSnoozeUntil))

        // Coalesced AT_DUE is marked DISMISSED and its OS alarm cancelled
        coVerify(exactly = 1) { reminderRepository.markRemindersDismissed(listOf(102L), nowMillis) }
        verify(exactly = 1) { reminderScheduler.cancelAlarms(listOf(102L)) }

        // Snoozed reminder inherits isPersistent = true from coalesced AT_DUE
        coVerify(exactly = 1) {
            reminderRepository.snoozeReminder(
                reminderId = 101L,
                snoozeUntilMillis = expectedSnoozeUntil,
                inheritedPersistent = true,
                repeatIntervalMinutes = 15,
                maxRepeats = 5,
                updatedAtMillis = nowMillis,
            )
        }

        // Task snooze state synced without clearing overdueNotifiedAtMillis
        coVerify(exactly = 1) {
            taskRepository.updateTaskSnooze(
                taskId = 42L,
                snoozedUntilMillis = expectedSnoozeUntil,
                incrementPostpone = true,
                updatedAtMillis = nowMillis,
            )
        }
        coVerify(exactly = 0) { taskRepository.updateTaskOverdueNotifiedAt(any(), any(), any()) }
        verify(exactly = 1) { notificationDispatcher.cancelTaskNotification(42L) }
        coVerify(exactly = 1) { reminderScheduler.syncWindow() }
    }

    @Test
    fun snoozeWithNullReminderIdCreatesAtDueSlotWhenTaskHasDueDateAndNoReminders() = runTest {
        val task = Task(
            id = 55L,
            title = "Comprar medicinas",
            dueDate = LocalDate.of(2026, 5, 20),
            dueTime = LocalTime.of(15, 0),
            dueAtEpochMillis = dueMillis,
            isPersistentReminder = false,
        )
        coEvery { taskRepository.getTaskById(55L) } returns task
        coEvery { reminderRepository.getRemindersForTask(55L) } returns emptyList()
        coEvery { reminderRepository.upsertReminder(any()) } returns 999L

        val result = useCase(taskId = 55L, reminderId = null)

        val expectedSnoozeUntil = nowMillis + 10 * 60_000L
        assertThat(result).isEqualTo(AppResult.Success(expectedSnoozeUntil))
        coVerify(exactly = 1) {
            reminderRepository.upsertReminder(
                match { it.taskId == 55L && it.kind == ReminderKind.AT_DUE && it.offsetMinutes == 0 },
            )
        }
        coVerify(exactly = 1) {
            reminderRepository.snoozeReminder(
                reminderId = 999L,
                snoozeUntilMillis = expectedSnoozeUntil,
                inheritedPersistent = false,
                repeatIntervalMinutes = 15,
                maxRepeats = 5,
                updatedAtMillis = nowMillis,
            )
        }
    }

    @Test
    fun snoozeRejectsCompletedTask() = runTest {
        val completedTask = Task(
            id = 77L,
            title = "Ya hecha",
            status = TaskStatus.COMPLETED,
        )
        coEvery { taskRepository.getTaskById(77L) } returns completedTask

        val result = useCase(taskId = 77L)

        assertThat(result).isInstanceOf(AppResult.Error::class.java)
        coVerify(exactly = 0) { reminderRepository.snoozeReminder(any(), any(), any(), any(), any(), any()) }
    }
}
