package com.krono.app.ui.feature.calendar

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.CalendarDaySummary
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
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    val gridGenerator: CalendarGridGenerator,
    private val observeCalendarMonthUseCase: ObserveCalendarMonthUseCase,
    private val observeTasksForDateUseCase: ObserveTasksForDateUseCase,
    private val completeTaskUseCase: CompleteTaskUseCase,
    private val reopenTaskUseCase: ReopenTaskUseCase,
    private val deleteTaskUseCase: DeleteTaskUseCase,
    private val postponeTaskUseCase: PostponeTaskUseCase,
    private val snoozeReminderUseCase: SnoozeReminderUseCase,
    settingsRepository: SettingsRepository,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private sealed interface DayTasksLoadState {
        data object Loading : DayTasksLoadState
        data class Content(val tasks: List<TaskWithDetails>) : DayTasksLoadState
        data class Error(val message: String) : DayTasksLoadState
    }

    private data class OverlayState(
        val taskPendingPostpone: TaskWithDetails? = null,
        val taskPendingDelete: TaskWithDetails? = null,
    )

    private val initialToday: LocalDate = clockProvider.today()

    private val selectedDateFlow: StateFlow<LocalDate> = savedStateHandle
        .getStateFlow(KEY_SELECTED_DATE_EPOCH_DAY, initialToday.toEpochDay())
        .map { LocalDate.ofEpochDay(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialToday)

    private val viewModeFlow: StateFlow<CalendarViewMode> = savedStateHandle
        .getStateFlow(KEY_VIEW_MODE, CalendarViewMode.MONTH.name)
        .map { name -> CalendarViewMode.entries.firstOrNull { it.name == name } ?: CalendarViewMode.MONTH }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CalendarViewMode.MONTH)

    private val visibleMonthFlow = MutableStateFlow(YearMonth.from(selectedDateFlow.value))
    private val retryTrigger = MutableStateFlow(0)
    private val overlayState = MutableStateFlow(OverlayState())

    private val _effects = Channel<CalendarUiEffect>(Channel.BUFFERED)
    val effects: Flow<CalendarUiEffect> = _effects.receiveAsFlow()

    private val daySummariesFlow: Flow<Map<LocalDate, CalendarDaySummary>> = combine(
        visibleMonthFlow,
        retryTrigger,
    ) { month, _ -> month }
        .flatMapLatest { month ->
            // +/- 1 month buffer keeps swipe transitions smooth without blank flashes
            val rangeStart = month.minusMonths(1).atDay(1)
            val rangeEnd = month.plusMonths(1).atEndOfMonth()
            observeCalendarMonthUseCase(startDate = rangeStart, endDate = rangeEnd)
                .catch { emit(emptyMap()) }
        }

    private val selectedDateTasksFlow: Flow<DayTasksLoadState> = combine(
        selectedDateFlow,
        retryTrigger,
    ) { date, _ -> date }
        .flatMapLatest { date ->
            observeTasksForDateUseCase(date)
                .map<List<TaskWithDetails>, DayTasksLoadState> { DayTasksLoadState.Content(it) }
                .onStart { emit(DayTasksLoadState.Loading) }
                .catch { throwable ->
                    emit(
                        DayTasksLoadState.Error(
                            throwable.message?.takeIf { it.isNotBlank() }
                                ?: "No se pudieron cargar las tareas del día.",
                        ),
                    )
                }
        }

    private val preferencesFlow = settingsRepository.preferences
        .catch { emit(UserPreferences()) }

    private val calendarMetaFlow = combine(
        viewModeFlow,
        selectedDateFlow,
        visibleMonthFlow,
        preferencesFlow,
        clockProvider.currentDate,
    ) { viewMode, selectedDate, visibleMonth, prefs, today ->
        CalendarMeta(
            viewMode = viewMode,
            selectedDate = selectedDate,
            visibleMonth = visibleMonth,
            preferences = prefs,
            today = today,
        )
    }

    private data class CalendarMeta(
        val viewMode: CalendarViewMode,
        val selectedDate: LocalDate,
        val visibleMonth: YearMonth,
        val preferences: UserPreferences,
        val today: LocalDate,
    )

    val uiState: StateFlow<CalendarUiState> = combine(
        calendarMetaFlow,
        daySummariesFlow,
        selectedDateTasksFlow,
        overlayState,
    ) { meta, summaries, tasksLoad, overlay ->
        CalendarUiState(
            isLoading = tasksLoad is DayTasksLoadState.Loading,
            errorMessage = (tasksLoad as? DayTasksLoadState.Error)?.message,
            viewMode = meta.viewMode,
            selectedDate = meta.selectedDate,
            visibleMonth = meta.visibleMonth,
            firstDayOfWeek = meta.preferences.firstDayOfWeek,
            today = meta.today,
            nowTime = clockProvider.nowTime(),
            daySummaries = summaries.toImmutableMap(),
            selectedDateTasks = (tasksLoad as? DayTasksLoadState.Content)?.tasks
                .orEmpty()
                .toImmutableList(),
            defaultReminderTime = meta.preferences.defaultReminderTime,
            defaultSnoozeMinutes = meta.preferences.defaultSnoozeMinutes,
            taskPendingPostpone = overlay.taskPendingPostpone,
            taskPendingDelete = overlay.taskPendingDelete,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CalendarUiState(
            viewMode = viewModeFlow.value,
            selectedDate = selectedDateFlow.value,
            visibleMonth = visibleMonthFlow.value,
            today = initialToday,
            nowTime = clockProvider.nowTime(),
        ),
    )

    fun onEvent(event: CalendarUiEvent) {
        when (event) {
            is CalendarUiEvent.SelectDate -> {
                savedStateHandle[KEY_SELECTED_DATE_EPOCH_DAY] = event.date.toEpochDay()
                visibleMonthFlow.value = YearMonth.from(event.date)
            }

            is CalendarUiEvent.SelectViewMode -> {
                savedStateHandle[KEY_VIEW_MODE] = event.mode.name
                visibleMonthFlow.value = YearMonth.from(selectedDateFlow.value)
            }

            is CalendarUiEvent.VisibleMonthChanged -> {
                visibleMonthFlow.value = event.yearMonth
            }

            CalendarUiEvent.JumpToToday -> {
                val today = clockProvider.today()
                savedStateHandle[KEY_SELECTED_DATE_EPOCH_DAY] = today.toEpochDay()
                visibleMonthFlow.value = YearMonth.from(today)
                viewModelScope.launch { _effects.send(CalendarUiEffect.ScrollToDate(today)) }
            }

            is CalendarUiEvent.ToggleTaskCompletion -> toggleTaskCompletion(event.taskWithDetails)
            is CalendarUiEvent.UndoCompleteTask -> reopenTask(event.taskId, "Tarea restaurada")

            is CalendarUiEvent.RequestPostpone -> {
                overlayState.update { it.copy(taskPendingPostpone = event.taskWithDetails) }
            }

            CalendarUiEvent.DismissPostpone -> {
                overlayState.update { it.copy(taskPendingPostpone = null) }
            }

            is CalendarUiEvent.ConfirmSnoozeReminder -> snoozeReminder(event.taskId)
            is CalendarUiEvent.ConfirmRescheduleTask -> {
                rescheduleTask(event.taskId, event.newDate, event.newTime)
            }

            is CalendarUiEvent.RequestDelete -> {
                overlayState.update { it.copy(taskPendingDelete = event.taskWithDetails) }
            }

            CalendarUiEvent.DismissDelete -> {
                overlayState.update { it.copy(taskPendingDelete = null) }
            }

            CalendarUiEvent.ConfirmDelete -> {
                val target = overlayState.value.taskPendingDelete ?: return
                deleteTask(target.task.id)
            }

            CalendarUiEvent.Retry -> retryTrigger.update { it + 1 }
        }
    }

    private fun toggleTaskCompletion(taskWithDetails: TaskWithDetails) {
        val task = taskWithDetails.task
        if (task.isCompleted) {
            reopenTask(task.id, "Tarea marcada como pendiente")
        } else {
            viewModelScope.launch {
                when (val result = completeTaskUseCase(task.id)) {
                    is AppResult.Success -> {
                        _effects.send(
                            CalendarUiEffect.ShowSnackbar(
                                message = "Tarea completada",
                                undoTaskId = task.id,
                            ),
                        )
                    }

                    is AppResult.Error -> {
                        _effects.send(CalendarUiEffect.ShowSnackbar(result.message))
                    }
                }
            }
        }
    }

    private fun reopenTask(taskId: Long, message: String) {
        viewModelScope.launch {
            when (val result = reopenTaskUseCase(taskId)) {
                is AppResult.Success -> _effects.send(CalendarUiEffect.ShowSnackbar(message))
                is AppResult.Error -> _effects.send(CalendarUiEffect.ShowSnackbar(result.message))
            }
        }
    }

    private fun snoozeReminder(taskId: Long) {
        overlayState.update { it.copy(taskPendingPostpone = null) }
        val snoozeMin = uiState.value.defaultSnoozeMinutes
        viewModelScope.launch {
            when (val result = snoozeReminderUseCase(taskId = taskId)) {
                is AppResult.Success -> {
                    _effects.send(
                        CalendarUiEffect.ShowSnackbar("Recordatorio pospuesto $snoozeMin min"),
                    )
                }

                is AppResult.Error -> {
                    _effects.send(CalendarUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    private fun rescheduleTask(taskId: Long, newDate: LocalDate, newTime: LocalTime?) {
        overlayState.update { it.copy(taskPendingPostpone = null) }
        viewModelScope.launch {
            when (val result = postponeTaskUseCase(taskId, newDate, newTime)) {
                is AppResult.Success -> {
                    _effects.send(CalendarUiEffect.ShowSnackbar("Fecha reprogramada"))
                }

                is AppResult.Error -> {
                    _effects.send(CalendarUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    private fun deleteTask(taskId: Long) {
        overlayState.update { it.copy(taskPendingDelete = null) }
        viewModelScope.launch {
            when (val result = deleteTaskUseCase(taskId)) {
                is AppResult.Success -> {
                    _effects.send(CalendarUiEffect.ShowSnackbar("Tarea eliminada"))
                }

                is AppResult.Error -> {
                    _effects.send(CalendarUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    companion object {
        const val KEY_SELECTED_DATE_EPOCH_DAY = "calendar_selected_date_epoch_day"
        const val KEY_VIEW_MODE = "calendar_view_mode"
    }
}
