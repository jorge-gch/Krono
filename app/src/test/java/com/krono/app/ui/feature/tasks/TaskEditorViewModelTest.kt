package com.krono.app.ui.feature.tasks

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.scheduler.NotificationPermissionChecker
import com.krono.app.domain.usecase.category.ObserveCategoriesUseCase
import com.krono.app.domain.usecase.task.ObserveTaskDetailUseCase
import com.krono.app.domain.usecase.task.SaveTaskCommand
import com.krono.app.domain.usecase.task.SaveTaskUseCase
import com.krono.app.domain.usecase.task.ValidateTaskUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CompletableDeferred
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
class TaskEditorViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var validateTaskUseCase: ValidateTaskUseCase
    private lateinit var saveTaskUseCase: SaveTaskUseCase
    private lateinit var observeTaskDetailUseCase: ObserveTaskDetailUseCase
    private lateinit var observeCategoriesUseCase: ObserveCategoriesUseCase
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var notificationPermissionChecker: NotificationPermissionChecker
    private lateinit var clockProvider: FakeClockProvider

    private val today = LocalDate.of(2026, 12, 11)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        validateTaskUseCase = ValidateTaskUseCase()
        saveTaskUseCase = mockk()
        observeTaskDetailUseCase = mockk()
        observeCategoriesUseCase = mockk()
        settingsRepository = mockk()
        notificationPermissionChecker = mockk()
        clockProvider = FakeClockProvider(today, LocalTime.of(9, 0))

        every { observeCategoriesUseCase.observeCategories() } returns flowOf(
            listOf(
                Category(id = 1L, name = "Personal", colorHex = 0xFF6366F1L, isDefault = true),
            ),
        )
        coEvery { settingsRepository.getPreferences() } returns UserPreferences(
            notificationsEnabled = true,
            defaultReminderHour = 9,
            defaultReminderMinute = 0,
            defaultReminderOffsetsMinutes = listOf(15, 0),
            autoPersistentForUrgent = true,
        )
        every { notificationPermissionChecker.hasPostNotificationsPermission() } returns false
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
    ): TaskEditorViewModel = TaskEditorViewModel(
        savedStateHandle = savedStateHandle,
        validateTaskUseCase = validateTaskUseCase,
        saveTaskUseCase = saveTaskUseCase,
        observeTaskDetailUseCase = observeTaskDetailUseCase,
        observeCategoriesUseCase = observeCategoriesUseCase,
        settingsRepository = settingsRepository,
        notificationPermissionChecker = notificationPermissionChecker,
        clockProvider = clockProvider,
    )

    @Test
    fun `preselected date applies default reminder offsets`() = runTest(testDispatcher) {
        val targetDate = today.plusDays(2)
        val handle = SavedStateHandle(
            mapOf(TaskEditorViewModel.ARG_INITIAL_DATE_EPOCH_DAY to targetDate.toEpochDay()),
        )

        val viewModel = createViewModel(handle)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isEditMode).isFalse()
        assertThat(state.dueDate).isEqualTo(targetDate)
        assertThat(state.selectedBeforeOffsets).containsExactly(15)
        assertThat(state.includeAtDueReminder).isTrue()
    }

    @Test
    fun `saving blank title surfaces inline validation error without calling SaveTaskUseCase`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.onEvent(TaskEditorUiEvent.Save)
            advanceUntilIdle()

            assertThat(viewModel.uiState.value.titleError).isNotNull()
            coVerify(exactly = 0) { saveTaskUseCase(any()) }
        }

    @Test
    fun `saving new task with reminder emits Saved effect requesting notification permission`() =
        runTest(testDispatcher) {
            val commandSlot = slot<SaveTaskCommand>()
            coEvery { saveTaskUseCase(capture(commandSlot)) } returns AppResult.Success(42L)

            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.effects.test {
                viewModel.onEvent(TaskEditorUiEvent.TitleChanged("Comprar medicina"))
                viewModel.onEvent(TaskEditorUiEvent.DateSelected(today))
                viewModel.onEvent(TaskEditorUiEvent.PrioritySelected(TaskPriority.URGENT))
                viewModel.onEvent(TaskEditorUiEvent.Save)
                advanceUntilIdle()

                val effect = awaitItem() as TaskEditorUiEffect.Saved
                assertThat(effect.taskId).isEqualTo(42L)
                assertThat(effect.requestNotificationPermission).isTrue()

                assertThat(commandSlot.captured.title).isEqualTo("Comprar medicina")
                assertThat(commandSlot.captured.priority).isEqualTo(TaskPriority.URGENT)
                assertThat(commandSlot.captured.isPersistentReminder).isTrue()
                assertThat(commandSlot.captured.includeAtDueReminder).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `double tap save is ignored while saving is in progress`() = runTest(testDispatcher) {
        val deferred = CompletableDeferred<AppResult<Long>>()
        coEvery { saveTaskUseCase(any()) } coAnswers { deferred.await() }

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(TaskEditorUiEvent.TitleChanged("Estudiar parcial"))
        viewModel.onEvent(TaskEditorUiEvent.Save)
        testDispatcher.scheduler.runCurrent()

        assertThat(viewModel.uiState.value.isSaving).isTrue()

        // Second tap while first save is still suspended
        viewModel.onEvent(TaskEditorUiEvent.Save)
        testDispatcher.scheduler.runCurrent()

        deferred.complete(AppResult.Success(7L))
        advanceUntilIdle()

        coVerify(exactly = 1) { saveTaskUseCase(any()) }
        assertThat(viewModel.uiState.value.isSaving).isFalse()
    }

    @Test
    fun `draft survives ViewModel recreation through SavedStateHandle`() = runTest(testDispatcher) {
        val sharedHandle = SavedStateHandle()
        val firstVm = createViewModel(sharedHandle)
        advanceUntilIdle()

        firstVm.onEvent(TaskEditorUiEvent.TitleChanged("Borrador resistente"))
        firstVm.onEvent(TaskEditorUiEvent.DescriptionChanged("Notas importantes"))
        firstVm.onEvent(TaskEditorUiEvent.DateSelected(today.plusDays(1)))
        firstVm.onEvent(TaskEditorUiEvent.TimeSelected(LocalTime.of(14, 30)))
        firstVm.onEvent(TaskEditorUiEvent.ToggleBeforeOffset(30))

        // Recreate ViewModel with the same SavedStateHandle (simulating rotation / process death)
        val recreatedVm = createViewModel(sharedHandle)
        advanceUntilIdle()

        val restored = recreatedVm.uiState.value
        assertThat(restored.title).isEqualTo("Borrador resistente")
        assertThat(restored.description).isEqualTo("Notas importantes")
        assertThat(restored.dueDate).isEqualTo(today.plusDays(1))
        assertThat(restored.dueTime).isEqualTo(LocalTime.of(14, 30))
        assertThat(restored.selectedBeforeOffsets).contains(30)
        assertThat(restored.hasUnsavedChanges).isTrue()
    }

    @Test
    fun `edit mode loads existing task and shows discard dialog when modified`() =
        runTest(testDispatcher) {
            every { observeTaskDetailUseCase(99L) } returns flowOf(
                TaskWithDetails(
                    task = Task(
                        id = 99L,
                        title = "Cita médica",
                        description = "Llevar exámenes",
                        priority = TaskPriority.HIGH,
                        dueDate = today,
                        dueTime = LocalTime.of(11, 0),
                    ),
                    category = null,
                    reminders = listOf(
                        TaskReminder(
                            id = 1L,
                            taskId = 99L,
                            kind = ReminderKind.BEFORE_DUE,
                            offsetMinutes = 30,
                            triggerAtEpochMillis = 0L,
                        ),
                    ),
                ),
            )

            val handle = SavedStateHandle(mapOf(TaskEditorViewModel.ARG_TASK_ID to 99L))
            val viewModel = createViewModel(handle)
            advanceUntilIdle()

            assertThat(viewModel.uiState.value.isEditMode).isTrue()
            assertThat(viewModel.uiState.value.title).isEqualTo("Cita médica")
            assertThat(viewModel.uiState.value.selectedBeforeOffsets).containsExactly(30)
            assertThat(viewModel.uiState.value.hasUnsavedChanges).isFalse()

            viewModel.onEvent(TaskEditorUiEvent.TitleChanged("Cita médica actualizada"))
            viewModel.onEvent(TaskEditorUiEvent.RequestClose)

            assertThat(viewModel.uiState.value.showDiscardDialog).isTrue()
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
