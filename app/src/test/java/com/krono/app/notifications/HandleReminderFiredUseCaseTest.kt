package com.krono.app.notifications

import com.google.common.truth.Truth.assertThat
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.domain.usecase.reminder.HandleReminderFiredUseCase
import com.krono.app.domain.usecase.reminder.ReconcileRemindersUseCase
import com.krono.app.domain.usecase.reminder.ReminderFireOutcome
import com.krono.app.testutil.FakeClockProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class HandleReminderFiredUseCaseTest {

    private val zone = ZoneId.of("America/Bogota")
    private val baseDueInstant = ZonedDateTime.of(2026, 5, 20, 15, 0, 0, 0, zone).toInstant()
    private val baseDueMillis = baseDueInstant.toEpochMilli()

    private lateinit var taskRepository: TaskRepository
    private lateinit var reminderRepository: ReminderRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var reminderScheduler: ReminderScheduler
    private lateinit var notificationDispatcher: NotificationDispatcher
    private lateinit var clockProvider: FakeClockProvider
    private lateinit var useCase: HandleReminderFiredUseCase

    @Before
    fun setUp() {
        taskRepository = mockk(relaxed = true)
        reminderRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        reminderScheduler = mockk(relaxed = true)
        notificationDispatcher = mockk(relaxed = true)
        clockProvider = FakeClockProvider(initialInstant = baseDueInstant, zone = zone)

        coEvery { taskRepository.runInTransaction(any<suspend () -> Any?>()) } coAnswers {
            firstArg<suspend () -> Any?>().invoke()
        }
        coEvery { settingsRepository.getPreferences() } returns UserPreferences(
            notificationsEnabled = true,
            overdueNotificationsEnabled = true,
            overdueGraceMinutes = 15,
            persistentRepeatIntervalMinutes = 15,
            persistentMaxRepeats = 5,
        )

        useCase = HandleReminderFiredUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            settingsRepository = settingsRepository,
            reminderScheduler = reminderScheduler,
            notificationDispatcher = notificationDispatcher,
            clockProvider = clockProvider,
        )
    }

    @Test
    fun atomicCasPreventsDuplicateNotificationWhenTwoReceiversRace() = runTest {
        val task = sampleTask(id = 10L)
        val reminder = sampleReminder(id = 100L, taskId = 10L, version = 1)

        coEvery { reminderRepository.getReminderById(100L) } returns reminder
        coEvery { taskRepository.getTaskWithDetails(10L) } returns TaskWithDetails(task, null, listOf(reminder))
        coEvery { reminderRepository.markFiredIfScheduled(100L, 1, baseDueMillis) } returnsMany listOf(true, false)

        val firstOutcome = useCase(reminderId = 100L, expectedScheduleVersion = 1)
        val secondOutcome = useCase(reminderId = 100L, expectedScheduleVersion = 1)

        assertThat(firstOutcome).isEqualTo(ReminderFireOutcome.FIRED_NORMAL)
        assertThat(secondOutcome).isEqualTo(ReminderFireOutcome.SKIPPED_REMINDER_MISSING_OR_STALE)
        verify(exactly = 1) { notificationDispatcher.showTaskReminder(any(), any(), false) }
        coVerify(exactly = 1) { reminderScheduler.syncWindow() }
    }

    @Test
    fun staleScheduleVersionIsIgnoredWithoutNotifying() = runTest {
        val reminder = sampleReminder(id = 100L, taskId = 10L, version = 3)
        coEvery { reminderRepository.getReminderById(100L) } returns reminder

        val outcome = useCase(reminderId = 100L, expectedScheduleVersion = 2)

        assertThat(outcome).isEqualTo(ReminderFireOutcome.SKIPPED_REMINDER_MISSING_OR_STALE)
        verify(exactly = 0) { notificationDispatcher.showTaskReminder(any(), any(), any()) }
    }

    @Test
    fun clockRollbackGuardReschedulesWithoutFiringEarly() = runTest {
        val task = sampleTask(id = 10L)
        val reminder = sampleReminder(id = 100L, taskId = 10L, triggerMillis = baseDueMillis)
        // Clock moved backwards by 5 minutes (> 60s tolerance)
        clockProvider.setInstant(Instant.ofEpochMilli(baseDueMillis - 5 * 60_000L), zone)

        coEvery { reminderRepository.getReminderById(100L) } returns reminder
        coEvery { taskRepository.getTaskWithDetails(10L) } returns TaskWithDetails(task, null, listOf(reminder))

        val outcome = useCase(reminderId = 100L, expectedScheduleVersion = 1)

        assertThat(outcome).isEqualTo(ReminderFireOutcome.RESCHEDULED_CLOCK_MOVED_BACKWARD)
        verify(exactly = 0) { notificationDispatcher.showTaskReminder(any(), any(), any()) }
        coVerify(exactly = 1) { reminderScheduler.syncWindow() }
    }

    @Test
    fun overdueSlotIsSuppressedWhenActivePersistentReminderExists() = runTest {
        val nowOverdue = baseDueMillis + 15 * 60_000L
        clockProvider.setInstant(Instant.ofEpochMilli(nowOverdue), zone)

        val task = sampleTask(id = 10L, isPersistent = true)
        val overdueReminder = sampleReminder(
            id = 200L,
            taskId = 10L,
            kind = ReminderKind.OVERDUE,
            offsetMinutes = 15,
            triggerMillis = nowOverdue,
            isPersistent = false,
        )

        coEvery { reminderRepository.getReminderById(200L) } returns overdueReminder
        coEvery { taskRepository.getTaskWithDetails(10L) } returns TaskWithDetails(task, null, listOf(overdueReminder))
        coEvery { reminderRepository.hasActivePersistentReminder(10L) } returns true

        val outcome = useCase(reminderId = 200L, expectedScheduleVersion = 1)

        assertThat(outcome).isEqualTo(ReminderFireOutcome.SKIPPED_OVERDUE_SUPPRESSED_BY_PERSISTENT)
        coVerify(exactly = 1) { reminderRepository.markRemindersDismissed(listOf(200L), nowOverdue) }
        verify(exactly = 0) { notificationDispatcher.showTaskReminder(any(), any(), any()) }
    }

    @Test
    fun persistentReminderRepeatsUpToMaxRepeatsMarksOverdueThenStops() = runTest {
        val task = sampleTask(id = 10L, isPersistent = true, priority = TaskPriority.URGENT)

        // Repeat #1 at due + 15 min (repeatCount = 1, maxRepeats = 2 -> schedules repeat #2)
        val firstRepeatTime = baseDueMillis + 15 * 60_000L
        clockProvider.setInstant(Instant.ofEpochMilli(firstRepeatTime), zone)
        val repeat1 = sampleReminder(
            id = 300L,
            taskId = 10L,
            kind = ReminderKind.AT_DUE,
            triggerMillis = firstRepeatTime,
            isPersistent = true,
            repeatCount = 1,
            maxRepeats = 2,
            version = 2,
        )
        coEvery { reminderRepository.getReminderById(300L) } returns repeat1
        coEvery { taskRepository.getTaskWithDetails(10L) } returns TaskWithDetails(task, null, listOf(repeat1))
        coEvery {
            reminderRepository.reschedulePersistentRepeatIfScheduled(
                reminderId = 300L,
                expectedVersion = 2,
                nextTriggerMillis = firstRepeatTime + 15 * 60_000L,
                firedAtMillis = firstRepeatTime,
            )
        } returns true

        val outcome1 = useCase(reminderId = 300L, expectedScheduleVersion = 2)
        assertThat(outcome1).isEqualTo(ReminderFireOutcome.FIRED_PERSISTENT_REPEAT_SCHEDULED)
        coVerify(exactly = 1) { taskRepository.updateTaskOverdueNotifiedAt(10L, firstRepeatTime, firstRepeatTime) }
        verify(exactly = 1) { notificationDispatcher.showTaskReminder(any(), any(), true) }

        // Final repeat at repeatCount == maxRepeats (2 == 2 -> marks FIRED and stops)
        val finalRepeatTime = baseDueMillis + 30 * 60_000L
        clockProvider.setInstant(Instant.ofEpochMilli(finalRepeatTime), zone)
        val repeatFinal = repeat1.copy(
            triggerAtEpochMillis = finalRepeatTime,
            repeatCount = 2,
            scheduleVersion = 3,
        )
        coEvery { reminderRepository.getReminderById(300L) } returns repeatFinal
        coEvery { taskRepository.getTaskWithDetails(10L) } returns TaskWithDetails(
            task.copy(overdueNotifiedAtMillis = firstRepeatTime),
            null,
            listOf(repeatFinal),
        )
        coEvery { reminderRepository.markFiredIfScheduled(300L, 3, finalRepeatTime) } returns true

        val outcomeFinal = useCase(reminderId = 300L, expectedScheduleVersion = 3)
        assertThat(outcomeFinal).isEqualTo(ReminderFireOutcome.FIRED_PERSISTENT_FINAL)
    }

    @Test
    fun notificationSwipeDismissDoesNotCancelActivePersistentRepeatButDismissesNormal() = runTest {
        val activePersistent = sampleReminder(
            id = 500L,
            taskId = 10L,
            isPersistent = true,
            status = ReminderStatus.SCHEDULED,
        )
        val normalFired = sampleReminder(
            id = 501L,
            taskId = 11L,
            isPersistent = false,
            status = ReminderStatus.FIRED,
        )
        coEvery { reminderRepository.getReminderById(500L) } returns activePersistent
        coEvery { reminderRepository.getReminderById(501L) } returns normalFired

        useCase.handleNotificationDismissed(500L)
        useCase.handleNotificationDismissed(501L)

        coVerify(exactly = 0) { reminderRepository.markRemindersDismissed(listOf(500L), any()) }
        coVerify(exactly = 1) { reminderRepository.markRemindersDismissed(listOf(501L), baseDueMillis) }
    }

    @Test
    fun antiFloodOverdueThresholdCollapsesMoreThanThreeTasksIntoSingleSummary() = runTest {
        val nowAfterOutage = baseDueMillis + 2 * 3_600_000L
        clockProvider.setInstant(Instant.ofEpochMilli(nowAfterOutage), zone)

        val overdueTasks = (1L..4L).map { id ->
            val task = sampleTask(id = id, title = "Tarea vencida $id")
            TaskWithDetails(task, null, emptyList())
        }
        coEvery { reminderRepository.getAllScheduledReminders() } returns emptyList()
        coEvery { reminderRepository.getDueOrPastScheduledReminders(nowAfterOutage) } returns emptyList()
        coEvery { taskRepository.getOverduePendingTasksNotNotified(nowAfterOutage) } returns overdueTasks
        coEvery { reminderRepository.hasActivePersistentReminder(any()) } returns false

        val reconcileUseCase = ReconcileRemindersUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            settingsRepository = settingsRepository,
            reminderScheduler = reminderScheduler,
            notificationDispatcher = notificationDispatcher,
            clockProvider = clockProvider,
        )

        reconcileUseCase()

        verify(exactly = 1) { notificationDispatcher.showOverdueSummary(match { it.size == 4 }) }
        verify(exactly = 0) { notificationDispatcher.showTaskReminder(any(), any(), true) }
        coVerify(exactly = 4) { taskRepository.updateTaskOverdueNotifiedAt(any(), nowAfterOutage, nowAfterOutage) }
        coVerify(exactly = 1) { reminderScheduler.syncWindow() }
    }

    private fun sampleTask(
        id: Long,
        title: String = "Preparar presentación",
        isPersistent: Boolean = false,
        priority: TaskPriority = TaskPriority.MEDIUM,
        status: TaskStatus = TaskStatus.PENDING,
    ): Task = Task(
        id = id,
        title = title,
        priority = priority,
        status = status,
        dueDate = LocalDate.of(2026, 5, 20),
        dueTime = LocalTime.of(15, 0),
        dueAtEpochMillis = baseDueMillis,
        isPersistentReminder = isPersistent,
        createdAtMillis = baseDueMillis - 3_600_000L,
        updatedAtMillis = baseDueMillis - 3_600_000L,
    )

    private fun sampleReminder(
        id: Long,
        taskId: Long,
        kind: ReminderKind = ReminderKind.AT_DUE,
        offsetMinutes: Int = 0,
        triggerMillis: Long = baseDueMillis,
        status: ReminderStatus = ReminderStatus.SCHEDULED,
        isPersistent: Boolean = false,
        repeatCount: Int = 0,
        maxRepeats: Int = 5,
        version: Int = 1,
    ): TaskReminder = TaskReminder(
        id = id,
        taskId = taskId,
        kind = kind,
        offsetMinutes = offsetMinutes,
        triggerAtEpochMillis = triggerMillis,
        status = status,
        isPersistent = isPersistent,
        repeatIntervalMinutes = 15,
        repeatCount = repeatCount,
        maxRepeats = maxRepeats,
        scheduleVersion = version,
        createdAtMillis = baseDueMillis - 3_600_000L,
        updatedAtMillis = baseDueMillis - 3_600_000L,
    )
}
