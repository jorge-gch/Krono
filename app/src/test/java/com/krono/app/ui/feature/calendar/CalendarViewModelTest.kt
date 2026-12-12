package com.krono.app.ui.feature.calendar

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.CalendarDaySummary
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.usecase.calendar.CalendarGridGenerator
import com.krono.app.domain.usecase.calendar.ObserveCalendarMonthUseCase
import com.krono.app.domain.usecase.calendar.ObserveTasksForDateUseCase
import com.krono.app.domain.usecase.reminder.SnoozeReminderUseCase
import com.krono.app.domain.usecase.task.CompleteTaskUseCase
import com.krono.app.domain.usecase.task.DeleteTaskUseCase
import com.krono.app.domain.usecase.task.PostponeTaskUseCase
import com.krono.app.domain.usecase.task.ReopenTaskUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var observeCalendarMonthUseCase: ObserveCalendarMonthUseCase
    private lateinit var observeTasksForDateUseCase: ObserveTasksForDateUseCase
    private lateinit var completeTaskUseCase: CompleteTaskUseCase
    private lateinit var reopenTaskUseCase: ReopenTaskUseCase
    private lateinit var deleteTaskUseCase: DeleteTaskUseCase
    private lateinit var postponeTaskUseCase: PostponeTaskUseCase
    private lateinit var snoozeReminderUseCase: SnoozeReminderUseCase
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var clockProvider: FakeClockProvider

    private val today = LocalDate.of(2026, 12, 11)
    private val sampleTask = TaskWithDetails(
        task = Task(
            id = 21L,
            title = "Examen final",
            priority = TaskPriority.URGENT,
            status = TaskStatus.PENDING,
            dueDate = today,
            dueTime = LocalTime.of(10, 0),
        ),
        category = null,
        reminders = emptyList(),
    )
    private val sampleSummary = CalendarDaySummary(
        date = today,
        pendingCount = 1,
        completedCount = 0,
        overdueCount = 0,
        hasOverdue = false,
        highestPriority = TaskPriority.URGENT,
        categoryColors = listOf(0xFF8B5CF6L),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        observeCalendarMonthUseCase = mockk()
        observeTasksForDateUseCase = mockk()
        completeTaskUseCase = mockk()
        reopenTaskUseCase = mockk()
        deleteTaskUseCase = mockk()
        postponeTaskUseCase = mockk()
        snoozeReminderUseCase = mockk()
        settingsRepository = mockk()
        clockProvider = FakeClockProvider(today, LocalTime.of(8, 0))

        every { observeCalendarMonthUseCase(any(), any()) } returns flowOf(mapOf(today to sampleSummary))
        every { observeTasksForDateUseCase(any()) } returns flowOf(listOf(sampleTask))
        every { settingsRepository.preferences } returns flowOf(
            UserPreferences(firstDayOfWeek = DayOfWeek.SUNDAY),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ): CalendarViewModel = CalendarViewModel(
        savedStateHandle = savedStateHandle,
        gridGenerator = CalendarGridGenerator(),
        observeCalendarMonthUseCase = observeCalendarMonthUseCase,
        observeTasksForDateUseCase = observeTasksForDateUseCase,
        completeTaskUseCase = completeTaskUseCase,
        reopenTaskUseCase = reopenTaskUseCase,
        deleteTaskUseCase = deleteTaskUseCase,
        postponeTaskUseCase = postponeTaskUseCase,
        snoozeReminderUseCase = snoozeReminderUseCase,
        settingsRepository = settingsRepository,
        clockProvider = clockProvider,
    )

    @Test
    fun `initial state loads summaries selected date tasks and configured firstDayOfWeek`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.uiState.test {
                advanceUntilIdle()
                val state = expectMostRecentItem()

                assertThat(state.isLoading).isFalse()
                assertThat(state.selectedDate).isEqualTo(today)
                assertThat(state.visibleMonth).isEqualTo(YearMonth.of(2026, 12))
                assertThat(state.firstDayOfWeek).isEqualTo(DayOfWeek.SUNDAY)
                assertThat(state.daySummaries[today]).isEqualTo(sampleSummary)
                assertThat(state.selectedDateTasks).containsExactly(sampleTask)

                verify {
                    observeCalendarMonthUseCase(
                        startDate = LocalDate.of(2026, 11, 1),
                        endDate = LocalDate.of(2027, 1, 31),
                    )
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `selecting date and toggling week mode persists across ViewModel recreation`() =
        runTest(testDispatcher) {
            val sharedHandle = SavedStateHandle()
            val targetDate = LocalDate.of(2026, 12, 20)
            val firstVm = createViewModel(sharedHandle)

            firstVm.uiState.test {
                advanceUntilIdle()
                firstVm.onEvent(CalendarUiEvent.SelectDate(targetDate))
                firstVm.onEvent(CalendarUiEvent.SelectViewMode(CalendarViewMode.WEEK))
                advanceUntilIdle()

                val updated = expectMostRecentItem()
                assertThat(updated.selectedDate).isEqualTo(targetDate)
                assertThat(updated.viewMode).isEqualTo(CalendarViewMode.WEEK)
                cancelAndIgnoreRemainingEvents()
            }

            // Simulate recreation with the same SavedStateHandle
            val recreatedVm = createViewModel(sharedHandle)
            recreatedVm.uiState.test {
                advanceUntilIdle()
                val restored = expectMostRecentItem()
                assertThat(restored.selectedDate).isEqualTo(targetDate)
                assertThat(restored.viewMode).isEqualTo(CalendarViewMode.WEEK)
                verify { observeTasksForDateUseCase(targetDate) }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `jumpToToday resets selectedDate visibleMonth and emits ScrollToDate effect`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.effects.test {
                viewModel.uiState.test {
                    advanceUntilIdle()
                    viewModel.onEvent(CalendarUiEvent.SelectDate(LocalDate.of(2027, 2, 5)))
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().visibleMonth).isEqualTo(YearMonth.of(2027, 2))

                    viewModel.onEvent(CalendarUiEvent.JumpToToday)
                    advanceUntilIdle()

                    val resetState = expectMostRecentItem()
                    assertThat(resetState.selectedDate).isEqualTo(today)
                    assertThat(resetState.visibleMonth).isEqualTo(YearMonth.of(2026, 12))
                    cancelAndIgnoreRemainingEvents()
                }
                assertThat(awaitItem()).isEqualTo(CalendarUiEffect.ScrollToDate(today))
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `task actions from calendar invoke complete reopen snooze reschedule and delete`() =
        runTest(testDispatcher) {
            coEvery { completeTaskUseCase(21L) } returns AppResult.Success(Unit)
            coEvery { reopenTaskUseCase(21L) } returns AppResult.Success(Unit)
            coEvery { snoozeReminderUseCase(taskId = 21L) } returns AppResult.Success(2_000L)
            coEvery {
                postponeTaskUseCase(21L, today.plusDays(1), LocalTime.of(9, 0))
            } returns AppResult.Success(Unit)
            coEvery { deleteTaskUseCase(21L) } returns AppResult.Success(Unit)

            val viewModel = createViewModel()
            viewModel.effects.test {
                viewModel.onEvent(CalendarUiEvent.ToggleTaskCompletion(sampleTask))
                advanceUntilIdle()
                val completed = awaitItem() as CalendarUiEffect.ShowSnackbar
                assertThat(completed.undoTaskId).isEqualTo(21L)

                viewModel.onEvent(CalendarUiEvent.UndoCompleteTask(21L))
                advanceUntilIdle()
                awaitItem()

                viewModel.onEvent(CalendarUiEvent.ConfirmSnoozeReminder(21L))
                advanceUntilIdle()
                awaitItem()

                viewModel.onEvent(
                    CalendarUiEvent.ConfirmRescheduleTask(21L, today.plusDays(1), LocalTime.of(9, 0)),
                )
                advanceUntilIdle()
                awaitItem()

                viewModel.onEvent(CalendarUiEvent.RequestDelete(sampleTask))
                viewModel.onEvent(CalendarUiEvent.ConfirmDelete)
                advanceUntilIdle()
                awaitItem()

                coVerify(exactly = 1) { completeTaskUseCase(21L) }
                coVerify(exactly = 1) { reopenTaskUseCase(21L) }
                coVerify(exactly = 1) { snoozeReminderUseCase(taskId = 21L) }
                coVerify(exactly = 1) {
                    postponeTaskUseCase(21L, today.plusDays(1), LocalTime.of(9, 0))
                }
                coVerify(exactly = 1) { deleteTaskUseCase(21L) }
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
