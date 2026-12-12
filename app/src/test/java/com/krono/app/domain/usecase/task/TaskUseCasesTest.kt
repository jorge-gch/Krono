package com.krono.app.domain.usecase.task

import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskFilter
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskSortOrder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.domain.usecase.reminder.ScheduleTaskRemindersUseCase
import com.krono.app.testutil.FakeClockProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class TaskUseCasesTest {

    private lateinit var taskRepository: TaskRepository
    private lateinit var reminderRepository: ReminderRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var scheduleTaskRemindersUseCase: ScheduleTaskRemindersUseCase
    private lateinit var reminderScheduler: ReminderScheduler
    private lateinit var notificationDispatcher: NotificationDispatcher
    private lateinit var clockProvider: FakeClockProvider
    private val validateTaskUseCase = ValidateTaskUseCase()

    @Before
    fun setUp() {
        taskRepository = mockk(relaxed = true)
        reminderRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        scheduleTaskRemindersUseCase = mockk(relaxed = true)
        reminderScheduler = mockk(relaxed = true)
        notificationDispatcher = mockk(relaxed = true)
        clockProvider = FakeClockProvider()
        clockProvider.setLocalDateTime(LocalDate.of(2026, 5, 20), LocalTime.of(10, 0))

        coEvery { settingsRepository.getPreferences() } returns UserPreferences()
        coEvery { taskRepository.runInTransaction(any<suspend () -> Any>()) } coAnswers {
            firstArg<suspend () -> Any>().invoke()
        }
    }

    @Test
    fun validateTaskUseCase_rejectsBlankAndOverlongInputs() {
        assertThat(validateTaskUseCase("   ", "").isValid).isFalse()
        assertThat(validateTaskUseCase("a".repeat(Task.MAX_TITLE_LENGTH + 1), "").isValid).isFalse()
        assertThat(validateTaskUseCase("Válida", "b".repeat(Task.MAX_DESCRIPTION_LENGTH + 1)).isValid)
            .isFalse()
        assertThat(validateTaskUseCase("Entregar informe", "Revisar fuentes").isValid).isTrue()
    }

    @Test
    fun saveTaskUseCase_forcesAtDueAnchorWhenPersistentAndSyncsWindow() = runTest {
        val includeAtDueSlot = slot<Boolean>()
        val builtReminders = listOf(
            TaskReminder(
                taskId = 0L,
                kind = ReminderKind.AT_DUE,
                offsetMinutes = 0,
                triggerAtEpochMillis = clockProvider.nowMillis() + 3_600_000L,
                isPersistent = true,
            ),
        )
        every {
            scheduleTaskRemindersUseCase.buildRemindersForTask(
                task = any(),
                beforeOffsetsMinutes = any(),
                includeAtDue = capture(includeAtDueSlot),
                preferences = any(),
                nowMillis = any(),
                zoneId = any(),
            )
        } returns builtReminders
        coEvery { taskRepository.saveTaskWithReminders(any(), any()) } returns 42L

        val useCase = SaveTaskUseCase(
            taskRepository,
            reminderRepository,
            settingsRepository,
            scheduleTaskRemindersUseCase,
            reminderScheduler,
            notificationDispatcher,
            clockProvider,
            validateTaskUseCase,
        )

        val result = useCase(
            SaveTaskCommand(
                title = "Tomar medicina",
                dueDate = LocalDate.of(2026, 5, 20),
                dueTime = LocalTime.of(11, 0),
                beforeOffsetsMinutes = setOf(15),
                includeAtDueReminder = false,
                isPersistentReminder = true,
            ),
        )

        assertThat(result).isEqualTo(AppResult.Success(42L))
        assertThat(includeAtDueSlot.captured).isTrue()
        coVerify(exactly = 1) { taskRepository.saveTaskWithReminders(any(), builtReminders) }
        coVerify(exactly = 1) { reminderScheduler.syncWindow() }
    }

    @Test
    fun saveTaskUseCase_editMovingToFutureResetsOverdueAndCancelsOldNotification() = runTest {
        val existingTask = Task(
            id = 7L,
            title = "Antigua",
            dueDate = LocalDate.of(2026, 5, 18),
            dueTime = LocalTime.of(9, 0),
            overdueNotifiedAtMillis = 123_456L,
            postponeCount = 2,
            createdAtMillis = 1_000L,
            updatedAtMillis = 2_000L,
        )
        coEvery { taskRepository.getTaskById(7L) } returns existingTask
        coEvery { reminderRepository.getRemindersForTask(7L) } returns listOf(
            TaskReminder(id = 101L, taskId = 7L, kind = ReminderKind.AT_DUE, triggerAtEpochMillis = 5_000L),
        )
        every {
            scheduleTaskRemindersUseCase.buildRemindersForTask(any(), any(), any(), any(), any(), any())
        } returns emptyList()
        val savedTaskSlot = slot<Task>()
        coEvery { taskRepository.saveTaskWithReminders(capture(savedTaskSlot), any()) } returns 7L

        val useCase = SaveTaskUseCase(
            taskRepository,
            reminderRepository,
            settingsRepository,
            scheduleTaskRemindersUseCase,
            reminderScheduler,
            notificationDispatcher,
            clockProvider,
            validateTaskUseCase,
        )

        val result = useCase(
            SaveTaskCommand(
                taskId = 7L,
                title = "Reprogramada",
                dueDate = LocalDate.of(2026, 5, 25),
                dueTime = LocalTime.of(15, 0),
            ),
        )

        assertThat(result).isEqualTo(AppResult.Success(7L))
        assertThat(savedTaskSlot.captured.overdueNotifiedAtMillis).isNull()
        assertThat(savedTaskSlot.captured.createdAtMillis).isEqualTo(1_000L)
        assertThat(savedTaskSlot.captured.postponeCount).isEqualTo(2)
        verify(exactly = 1) { reminderScheduler.cancelAlarms(listOf(101L)) }
        verify(exactly = 1) { notificationDispatcher.cancelTaskNotification(7L) }
    }

    @Test
    fun completeAndReopenTaskUseCases_coordinateRoomAlarmsAndNotifications() = runTest {
        val task = Task(id = 10L, title = "Enviar reporte")
        coEvery { taskRepository.getTaskById(10L) } returns task
        coEvery { reminderRepository.getScheduledReminderIdsForTask(10L) } returns listOf(201L, 202L)

        val completeUseCase = CompleteTaskUseCase(
            taskRepository,
            reminderRepository,
            reminderScheduler,
            notificationDispatcher,
            clockProvider,
        )
        assertThat(completeUseCase(10L)).isEqualTo(AppResult.Success(Unit))
        verify { reminderScheduler.cancelAlarms(listOf(201L, 202L)) }
        verify { notificationDispatcher.cancelTaskNotification(10L) }
        coVerify { taskRepository.markTaskCompleted(10L, clockProvider.nowMillis(), clockProvider.nowMillis()) }
        coVerify { reminderRepository.markRemindersCancelledForTask(10L, clockProvider.nowMillis()) }
        coVerify { reminderScheduler.syncWindow() }

        val reopenUseCase = ReopenTaskUseCase(
            taskRepository,
            reminderRepository,
            reminderScheduler,
            clockProvider,
        )
        assertThat(reopenUseCase(10L)).isEqualTo(AppResult.Success(Unit))
        coVerify { taskRepository.markTaskPending(10L, clockProvider.nowMillis()) }
        coVerify {
            reminderRepository.restoreFutureCancelledRemindersForTask(
                10L,
                clockProvider.nowMillis(),
                clockProvider.nowMillis(),
            )
        }
    }

    @Test
    fun deleteTaskUseCase_cancelsAlarmsBeforeDeletingTask() = runTest {
        coEvery { reminderRepository.getRemindersForTask(15L) } returns listOf(
            TaskReminder(id = 301L, taskId = 15L, kind = ReminderKind.AT_DUE, triggerAtEpochMillis = 999L),
        )
        val deleteUseCase = DeleteTaskUseCase(
            taskRepository,
            reminderRepository,
            reminderScheduler,
            notificationDispatcher,
        )

        val result = deleteUseCase(15L)
        assertThat(result).isEqualTo(AppResult.Success(Unit))

        coVerifyOrder {
            reminderRepository.getRemindersForTask(15L)
            reminderScheduler.cancelAlarms(listOf(301L))
            notificationDispatcher.cancelTaskNotification(15L)
            taskRepository.deleteTask(15L)
            reminderScheduler.syncWindow()
        }
    }

    @Test
    fun postponeTaskUseCase_rebuildsRemindersAndIncrementsPostponeCount() = runTest {
        val original = Task(
            id = 20L,
            title = "Llamar banco",
            dueDate = LocalDate.of(2026, 5, 19),
            dueTime = LocalTime.of(9, 0),
            overdueNotifiedAtMillis = 555L,
            postponeCount = 1,
        )
        val existingReminders = listOf(
            TaskReminder(id = 401L, taskId = 20L, kind = ReminderKind.BEFORE_DUE, offsetMinutes = 15, triggerAtEpochMillis = 100L),
            TaskReminder(id = 402L, taskId = 20L, kind = ReminderKind.AT_DUE, offsetMinutes = 0, triggerAtEpochMillis = 200L),
        )
        coEvery { taskRepository.getTaskWithDetails(20L) } returns TaskWithDetails(original, null, existingReminders)
        every {
            scheduleTaskRemindersUseCase.buildRemindersForTask(any(), setOf(15), true, any(), any(), any())
        } returns emptyList()
        val updatedTaskSlot = slot<Task>()
        coEvery { taskRepository.saveTaskWithReminders(capture(updatedTaskSlot), any()) } returns 20L

        val postponeUseCase = PostponeTaskUseCase(
            taskRepository,
            settingsRepository,
            scheduleTaskRemindersUseCase,
            reminderScheduler,
            notificationDispatcher,
            clockProvider,
        )

        val result = postponeUseCase(20L, LocalDate.of(2026, 5, 21), LocalTime.of(9, 0))
        assertThat(result).isEqualTo(AppResult.Success(Unit))
        assertThat(updatedTaskSlot.captured.dueDate).isEqualTo(LocalDate.of(2026, 5, 21))
        assertThat(updatedTaskSlot.captured.overdueNotifiedAtMillis).isNull()
        assertThat(updatedTaskSlot.captured.postponeCount).isEqualTo(2)
        verify { reminderScheduler.cancelAlarms(listOf(401L, 402L)) }
        verify { notificationDispatcher.cancelTaskNotification(20L) }
    }

    @Test
    fun getFilteredTasksUseCase_appliesAllSevenFiltersSearchAndCategorySort() = runTest {
        val catWork = Category(id = 1L, name = "Trabajo", colorHex = 0xFF0284C7L, sortOrder = 2)
        val catPersonal = Category(id = 2L, name = "Personal", colorHex = 0xFF6366F1L, sortOrder = 0)
        val today = LocalDate.of(2026, 5, 20)

        val overdueTimed = TaskWithDetails(
            Task(id = 1L, title = "Vencida hoy", categoryId = 1L, priority = TaskPriority.URGENT, dueDate = today, dueTime = LocalTime.of(9, 0)),
            catWork,
            emptyList(),
        )
        val todayPending = TaskWithDetails(
            Task(id = 2L, title = "Pendiente hoy", description = "Buscar facturas", categoryId = 2L, priority = TaskPriority.MEDIUM, dueDate = today, dueTime = LocalTime.of(14, 0)),
            catPersonal,
            emptyList(),
        )
        val todayCompleted = TaskWithDetails(
            Task(id = 3L, title = "Completada hoy", categoryId = 1L, status = TaskStatus.COMPLETED, dueDate = today, completedAtMillis = 9_000L),
            catWork,
            emptyList(),
        )
        val tomorrowTask = TaskWithDetails(
            Task(id = 4L, title = "Mañana", categoryId = 2L, priority = TaskPriority.HIGH, dueDate = today.plusDays(1)),
            catPersonal,
            emptyList(),
        )
        val day6Task = TaskWithDetails(
            Task(id = 5L, title = "Día 6", categoryId = 1L, dueDate = today.plusDays(6)),
            catWork,
            emptyList(),
        )
        val day7Task = TaskWithDetails(
            Task(id = 6L, title = "Día 7 fuera", categoryId = 1L, dueDate = today.plusDays(7)),
            catWork,
            emptyList(),
        )
        val yesterdayOverdue = TaskWithDetails(
            Task(id = 7L, title = "Ayer vencida", categoryId = 1L, dueDate = today.minusDays(1)),
            catWork,
            emptyList(),
        )
        val olderCompleted = TaskWithDetails(
            Task(id = 8L, title = "Completada vieja", categoryId = 2L, status = TaskStatus.COMPLETED, completedAtMillis = 5_000L),
            catPersonal,
            emptyList(),
        )

        every { taskRepository.observeAllTasksWithDetails() } returns flowOf(
            listOf(overdueTimed, todayPending, todayCompleted, tomorrowTask, day6Task, day7Task, yesterdayOverdue, olderCompleted),
        )

        val useCase = GetFilteredTasksUseCase(taskRepository, clockProvider)

        // TODAY: pending first, completed at end
        val todayResult = useCase(TaskFilter.TODAY, TaskSortOrder.DUE_DATE).first()
        assertThat(todayResult.map { it.task.id }).containsExactly(1L, 2L, 3L).inOrder()

        // NEXT_7_DAYS: inclusive today..today+6, excludes yesterdayOverdue and day7Task
        val next7Result = useCase(TaskFilter.NEXT_7_DAYS, TaskSortOrder.DUE_DATE).first()
        assertThat(next7Result.map { it.task.id }).containsExactly(1L, 2L, 4L, 5L, 3L).inOrder()

        // OVERDUE: yesterday + today 09:00 (now is 10:00)
        val overdueResult = useCase(TaskFilter.OVERDUE, TaskSortOrder.DUE_DATE).first()
        assertThat(overdueResult.map { it.task.id }).containsExactly(7L, 1L).inOrder()

        // COMPLETED: ordered by completedAtMillis DESC
        val completedResult = useCase(TaskFilter.COMPLETED, TaskSortOrder.DUE_DATE).first()
        assertThat(completedResult.map { it.task.id }).containsExactly(3L, 8L).inOrder()

        // Search query matches description case-insensitively
        val searchResult = useCase(TaskFilter.ALL, TaskSortOrder.DUE_DATE, searchQuery = "FACTURAS").first()
        assertThat(searchResult.map { it.task.id }).containsExactly(2L)

        // Sort by CATEGORY orders by sortOrder (Personal=0 before Trabajo=2)
        val catSortResult = useCase(TaskFilter.TODAY, TaskSortOrder.CATEGORY).first()
        assertThat(catSortResult.map { it.task.id }).containsExactly(2L, 1L, 3L).inOrder()
    }
}
