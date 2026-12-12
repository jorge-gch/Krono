package com.krono.app.ui.feature.dashboard

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.DashboardSummary
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskFilter
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.scheduler.ExactAlarmPermissionChecker
import com.krono.app.domain.scheduler.NotificationPermissionChecker
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.domain.usecase.dashboard.ObserveDashboardSummaryUseCase
import com.krono.app.domain.usecase.reminder.SnoozeReminderUseCase
import com.krono.app.domain.usecase.settings.UpdatePreferencesUseCase
import com.krono.app.domain.usecase.task.CompleteTaskUseCase
import com.krono.app.domain.usecase.task.DeleteTaskUseCase
import com.krono.app.domain.usecase.task.PostponeTaskUseCase
import com.krono.app.domain.usecase.task.ReopenTaskUseCase
import com.krono.app.ui.navigation.TaskFilterNavigator
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var observeDashboardSummaryUseCase: ObserveDashboardSummaryUseCase
    private lateinit var completeTaskUseCase: CompleteTaskUseCase
    private lateinit var reopenTaskUseCase: ReopenTaskUseCase
    private lateinit var deleteTaskUseCase: DeleteTaskUseCase
    private lateinit var postponeTaskUseCase: PostponeTaskUseCase
    private lateinit var snoozeReminderUseCase: SnoozeReminderUseCase
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var updatePreferencesUseCase: UpdatePreferencesUseCase
    private lateinit var reminderScheduler: ReminderScheduler
    private lateinit var exactAlarmPermissionChecker: ExactAlarmPermissionChecker
    private lateinit var notificationPermissionChecker: NotificationPermissionChecker
    private lateinit var taskFilterNavigator: TaskFilterNavigator
    private lateinit var clockProvider: FakeClockProvider

    private val today = LocalDate.of(2026, 12, 11)
    private val prefsFlow = MutableStateFlow(UserPreferences(userDisplayName = "Jorge"))
    private val summaryFlow = MutableStateFlow(DashboardSummary())

    private val sampleUpcoming = TaskWithDetails(
        task = Task(
            id = 5L,
            title = "Enviar entrega",
            priority = TaskPriority.HIGH,
            status = TaskStatus.PENDING,
            dueDate = today,
            dueTime = LocalTime.of(16, 0),
        ),
        category = null,
        reminders = emptyList(),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        observeDashboardSummaryUseCase = mockk()
        completeTaskUseCase = mockk()
        reopenTaskUseCase = mockk()
        deleteTaskUseCase = mockk()
        postponeTaskUseCase = mockk()
        snoozeReminderUseCase = mockk()
        settingsRepository = mockk()
        updatePreferencesUseCase = mockk(relaxed = true)
        reminderScheduler = mockk(relaxed = true)
        exactAlarmPermissionChecker = mockk()
        notificationPermissionChecker = mockk()
        taskFilterNavigator = TaskFilterNavigator()
        clockProvider = FakeClockProvider(today, LocalTime.of(9, 30))

        every { observeDashboardSummaryUseCase(any()) } returns summaryFlow
        every { settingsRepository.preferences } returns prefsFlow
        every { notificationPermissionChecker.hasPostNotificationsPermission() } returns true
        every { notificationPermissionChecker.areNotificationsEnabled() } returns true
        every { exactAlarmPermissionChecker.canScheduleExactAlarms() } returns true
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): DashboardViewModel = DashboardViewModel(
        observeDashboardSummaryUseCase = observeDashboardSummaryUseCase,
        completeTaskUseCase = completeTaskUseCase,
        reopenTaskUseCase = reopenTaskUseCase,
        deleteTaskUseCase = deleteTaskUseCase,
        postponeTaskUseCase = postponeTaskUseCase,
        snoozeReminderUseCase = snoozeReminderUseCase,
        settingsRepository = settingsRepository,
        updatePreferencesUseCase = updatePreferencesUseCase,
        reminderScheduler = reminderScheduler,
        clockProvider = clockProvider,
        exactAlarmPermissionChecker = exactAlarmPermissionChecker,
        notificationPermissionChecker = notificationPermissionChecker,
        taskFilterNavigator = taskFilterNavigator,
    )

    @Test
    fun `loads personalized greeting progress and counters from summary`() = runTest(testDispatcher) {
        summaryFlow.value = DashboardSummary(
            pendingCount = 4,
            completedTodayCount = 3,
            completedTotalCount = 10,
            overdueCount = 1,
            dueTodayTotalCount = 4,
            dueTodayCompletedCount = 2,
            upcomingTasks = listOf(sampleUpcoming),
        )

        val viewModel = createViewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            val state = expectMostRecentItem()

            assertThat(state.isLoading).isFalse()
            assertThat(state.greeting).isEqualTo("Buenos días, Jorge")
            assertThat(state.pendingCount).isEqualTo(4)
            assertThat(state.completedTodayCount).isEqualTo(3)
            assertThat(state.overdueCount).isEqualTo(1)
            assertThat(state.dailyProgress).isWithin(0.001f).of(0.5f)
            assertThat(state.extraCompletedTodayCount).isEqualTo(1)
            assertThat(state.upcomingTasks).containsExactly(sampleUpcoming)
            assertThat(state.permissionNotice).isEqualTo(DashboardPermissionNotice.NONE)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `surfaces exact alarm banner when denied and dismiss stores 7-day cooldown`() =
        runTest(testDispatcher) {
            summaryFlow.value = DashboardSummary(pendingCount = 2)
            every { exactAlarmPermissionChecker.canScheduleExactAlarms() } returns false

            val viewModel = createViewModel()
            viewModel.uiState.test {
                advanceUntilIdle()
                assertThat(expectMostRecentItem().permissionNotice)
                    .isEqualTo(DashboardPermissionNotice.EXACT_ALARM)

                viewModel.onEvent(DashboardUiEvent.DismissExactAlarmBanner)
                advanceUntilIdle()

                val expectedUntil = clockProvider.nowMillis() +
                    DashboardViewModel.EXACT_ALARM_BANNER_COOLDOWN_MILLIS
                coVerify(exactly = 1) {
                    updatePreferencesUseCase.updateExactAlarmBannerDismissedUntil(expectedUntil)
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `refreshPermissions triggers reschedule when exact alarm transitions to granted`() =
        runTest(testDispatcher) {
            var exactGranted = false
            every { exactAlarmPermissionChecker.canScheduleExactAlarms() } answers { exactGranted }

            val viewModel = createViewModel()
            advanceUntilIdle()

            exactGranted = true
            viewModel.onEvent(DashboardUiEvent.RefreshPermissions)
            advanceUntilIdle()

            coVerify(exactly = 1) { reminderScheduler.rescheduleAllPending(any()) }
        }

    @Test
    fun `clicking counter sets filter in TaskFilterNavigator and emits NavigateToTasks`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.effects.test {
                viewModel.onEvent(DashboardUiEvent.OpenTasksWithFilter(TaskFilter.OVERDUE))
                advanceUntilIdle()

                assertThat(awaitItem()).isEqualTo(DashboardUiEffect.NavigateToTasks)
                assertThat(taskFilterNavigator.pendingFilter.value).isEqualTo(TaskFilter.OVERDUE)
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `completing task emits undo snackbar and undo reopens task`() = runTest(testDispatcher) {
        coEvery { completeTaskUseCase(5L) } returns AppResult.Success(Unit)
        coEvery { reopenTaskUseCase(5L) } returns AppResult.Success(Unit)

        val viewModel = createViewModel()
        viewModel.effects.test {
            viewModel.onEvent(DashboardUiEvent.ToggleTaskCompletion(sampleUpcoming))
            advanceUntilIdle()

            val snackbar = awaitItem() as DashboardUiEffect.ShowSnackbar
            assertThat(snackbar.undoTaskId).isEqualTo(5L)
            coVerify(exactly = 1) { completeTaskUseCase(5L) }

            viewModel.onEvent(DashboardUiEvent.UndoCompleteTask(5L))
            advanceUntilIdle()

            awaitItem()
            coVerify(exactly = 1) { reopenTaskUseCase(5L) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    private class FakeClockProvider(
        private val date: LocalDate,
        private val time: LocalTime,
        private val zone: ZoneId = ZoneId.of("UTC"),
    ) : ClockProvider {
        override val currentDate = MutableStateFlow(date)
        override fun now(): Instant = date.atTime(time).atZone(zone).toInstant()
        override fun today(): LocalDate = date
        override fun nowTime(): LocalTime = time
        override fun zoneId(): ZoneId = zone
        override fun refresh() = Unit
    }
}
