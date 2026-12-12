package com.krono.app.ui.feature.tasks

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskFilter
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskSortOrder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.usecase.category.ObserveCategoriesUseCase
import com.krono.app.domain.usecase.reminder.SnoozeReminderUseCase
import com.krono.app.domain.usecase.task.CompleteTaskUseCase
import com.krono.app.domain.usecase.task.DeleteTaskUseCase
import com.krono.app.domain.usecase.task.GetFilteredTasksUseCase
import com.krono.app.domain.usecase.task.PostponeTaskUseCase
import com.krono.app.domain.usecase.task.ReopenTaskUseCase
import com.krono.app.ui.navigation.TaskFilterNavigator
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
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
class TasksViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var getFilteredTasksUseCase: GetFilteredTasksUseCase
    private lateinit var completeTaskUseCase: CompleteTaskUseCase
    private lateinit var reopenTaskUseCase: ReopenTaskUseCase
    private lateinit var deleteTaskUseCase: DeleteTaskUseCase
    private lateinit var postponeTaskUseCase: PostponeTaskUseCase
    private lateinit var snoozeReminderUseCase: SnoozeReminderUseCase
    private lateinit var observeCategoriesUseCase: ObserveCategoriesUseCase
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var taskFilterNavigator: TaskFilterNavigator
    private lateinit var clockProvider: FakeClockProvider

    private val sampleDate = LocalDate.of(2026, 12, 11)
    private val sampleCategory = Category(
        id = 1L,
        name = "Trabajo",
        colorHex = 0xFF0284C7L,
        iconName = "work",
        isDefault = true,
    )
    private val sampleTask = TaskWithDetails(
        task = Task(
            id = 10L,
            title = "Revisar PR de Krono",
            priority = TaskPriority.HIGH,
            status = TaskStatus.PENDING,
            categoryId = 1L,
            dueDate = sampleDate,
            dueTime = LocalTime.of(15, 0),
        ),
        category = sampleCategory,
        reminders = emptyList(),
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        getFilteredTasksUseCase = mockk()
        completeTaskUseCase = mockk()
        reopenTaskUseCase = mockk()
        deleteTaskUseCase = mockk()
        postponeTaskUseCase = mockk()
        snoozeReminderUseCase = mockk()
        observeCategoriesUseCase = mockk()
        settingsRepository = mockk()
        taskFilterNavigator = TaskFilterNavigator()
        clockProvider = FakeClockProvider(sampleDate, LocalTime.of(10, 0))

        every {
            getFilteredTasksUseCase(any(), any(), any(), any())
        } returns flowOf(listOf(sampleTask))
        every { observeCategoriesUseCase.observeCategories() } returns flowOf(listOf(sampleCategory))
        every { settingsRepository.preferences } returns flowOf(UserPreferences())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ): TasksViewModel = TasksViewModel(
        savedStateHandle = savedStateHandle,
        getFilteredTasksUseCase = getFilteredTasksUseCase,
        completeTaskUseCase = completeTaskUseCase,
        reopenTaskUseCase = reopenTaskUseCase,
        deleteTaskUseCase = deleteTaskUseCase,
        postponeTaskUseCase = postponeTaskUseCase,
        snoozeReminderUseCase = snoozeReminderUseCase,
        observeCategoriesUseCase = observeCategoriesUseCase,
        settingsRepository = settingsRepository,
        taskFilterNavigator = taskFilterNavigator,
        clockProvider = clockProvider,
    )

    @Test
    fun `initial state loads today tasks and categories`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            val initial = awaitItem()
            assertThat(initial.selectedFilter).isEqualTo(TaskFilter.TODAY)

            advanceUntilIdle()
            val loaded = expectMostRecentItem()
            assertThat(loaded.isLoading).isFalse()
            assertThat(loaded.errorMessage).isNull()
            assertThat(loaded.tasks).containsExactly(sampleTask)
            assertThat(loaded.categories).containsExactly(sampleCategory)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `changing filter sort category and search persists to saved state and queries use case`() =
        runTest(testDispatcher) {
            val savedStateHandle = SavedStateHandle()
            val viewModel = createViewModel(savedStateHandle)

            viewModel.uiState.test {
                advanceUntilIdle()

                viewModel.onEvent(TasksUiEvent.SelectFilter(TaskFilter.NEXT_7_DAYS))
                viewModel.onEvent(TasksUiEvent.SelectSort(TaskSortOrder.PRIORITY))
                viewModel.onEvent(TasksUiEvent.SelectCategory(1L))
                viewModel.onEvent(TasksUiEvent.SearchQueryChanged("Krono"))
                advanceUntilIdle()

                val updated = expectMostRecentItem()
                assertThat(updated.selectedFilter).isEqualTo(TaskFilter.NEXT_7_DAYS)
                assertThat(updated.selectedSort).isEqualTo(TaskSortOrder.PRIORITY)
                assertThat(updated.selectedCategoryId).isEqualTo(1L)
                assertThat(updated.searchQuery).isEqualTo("Krono")
                assertThat(savedStateHandle.get<String>(TasksViewModel.KEY_FILTER))
                    .isEqualTo(TaskFilter.NEXT_7_DAYS.name)

                verify {
                    getFilteredTasksUseCase(
                        filter = TaskFilter.NEXT_7_DAYS,
                        sortOrder = TaskSortOrder.PRIORITY,
                        categoryId = 1L,
                        searchQuery = "Krono",
                    )
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `taskFilterNavigator applies overdue filter and clears search and category`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.uiState.test {
                advanceUntilIdle()
                viewModel.onEvent(TasksUiEvent.SelectCategory(1L))
                viewModel.onEvent(TasksUiEvent.SearchQueryChanged("algo"))
                advanceUntilIdle()

                taskFilterNavigator.navigateWithFilter(TaskFilter.OVERDUE)
                advanceUntilIdle()

                val updated = expectMostRecentItem()
                assertThat(updated.selectedFilter).isEqualTo(TaskFilter.OVERDUE)
                assertThat(updated.selectedCategoryId).isNull()
                assertThat(updated.searchQuery).isEmpty()
                assertThat(taskFilterNavigator.pendingFilter.value).isNull()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `completing task emits undo snackbar and undo calls reopen use case`() =
        runTest(testDispatcher) {
            coEvery { completeTaskUseCase(10L) } returns AppResult.Success(Unit)
            coEvery { reopenTaskUseCase(10L) } returns AppResult.Success(Unit)
            val viewModel = createViewModel()

            viewModel.effects.test {
                viewModel.onEvent(TasksUiEvent.ToggleTaskCompletion(sampleTask))
                advanceUntilIdle()

                val completedEffect = awaitItem() as TasksUiEffect.ShowSnackbar
                assertThat(completedEffect.undoTaskId).isEqualTo(10L)
                coVerify(exactly = 1) { completeTaskUseCase(10L) }

                viewModel.onEvent(TasksUiEvent.UndoCompleteTask(10L))
                advanceUntilIdle()

                val restoredEffect = awaitItem() as TasksUiEffect.ShowSnackbar
                assertThat(restoredEffect.undoTaskId).isNull()
                coVerify(exactly = 1) { reopenTaskUseCase(10L) }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `snooze reschedule and delete events invoke matching use cases`() =
        runTest(testDispatcher) {
            coEvery { snoozeReminderUseCase(taskId = 10L) } returns AppResult.Success(1_000L)
            coEvery {
                postponeTaskUseCase(10L, sampleDate.plusDays(1), LocalTime.of(9, 0))
            } returns AppResult.Success(Unit)
            coEvery { deleteTaskUseCase(10L) } returns AppResult.Success(Unit)

            val viewModel = createViewModel()
            viewModel.uiState.test {
                advanceUntilIdle()

                viewModel.onEvent(TasksUiEvent.RequestPostpone(sampleTask))
                advanceUntilIdle()
                assertThat(expectMostRecentItem().taskPendingPostpone).isEqualTo(sampleTask)

                viewModel.onEvent(TasksUiEvent.ConfirmSnoozeReminder(10L))
                advanceUntilIdle()
                assertThat(expectMostRecentItem().taskPendingPostpone).isNull()
                coVerify(exactly = 1) { snoozeReminderUseCase(taskId = 10L) }

                viewModel.onEvent(
                    TasksUiEvent.ConfirmRescheduleTask(
                        taskId = 10L,
                        newDate = sampleDate.plusDays(1),
                        newTime = LocalTime.of(9, 0),
                    ),
                )
                advanceUntilIdle()
                coVerify(exactly = 1) {
                    postponeTaskUseCase(10L, sampleDate.plusDays(1), LocalTime.of(9, 0))
                }

                viewModel.onEvent(TasksUiEvent.RequestDelete(sampleTask))
                advanceUntilIdle()
                assertThat(expectMostRecentItem().taskPendingDelete).isEqualTo(sampleTask)

                viewModel.onEvent(TasksUiEvent.ConfirmDelete)
                advanceUntilIdle()
                assertThat(expectMostRecentItem().taskPendingDelete).isNull()
                coVerify(exactly = 1) { deleteTaskUseCase(10L) }

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `error flow exposes error state and retry recovers`() = runTest(testDispatcher) {
        var shouldFail = true
        every { getFilteredTasksUseCase(any(), any(), any(), any()) } answers {
            if (shouldFail) {
                flow { throw IllegalStateException("Fallo Room") }
            } else {
                flowOf(listOf(sampleTask))
            }
        }

        val viewModel = createViewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            val errorState = expectMostRecentItem()
            assertThat(errorState.errorMessage).isEqualTo("Fallo Room")

            shouldFail = false
            viewModel.onEvent(TasksUiEvent.Retry)
            advanceUntilIdle()

            val recovered = expectMostRecentItem()
            assertThat(recovered.errorMessage).isNull()
            assertThat(recovered.tasks).containsExactly(sampleTask)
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
