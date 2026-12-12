package com.krono.app.ui.feature.tasks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.usecase.reminder.SnoozeReminderUseCase
import com.krono.app.domain.usecase.task.CompleteTaskUseCase
import com.krono.app.domain.usecase.task.DeleteTaskUseCase
import com.krono.app.domain.usecase.task.ObserveTaskDetailUseCase
import com.krono.app.domain.usecase.task.PostponeTaskUseCase
import com.krono.app.domain.usecase.task.ReopenTaskUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TaskDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val observeTaskDetailUseCase: ObserveTaskDetailUseCase,
    private val completeTaskUseCase: CompleteTaskUseCase,
    private val reopenTaskUseCase: ReopenTaskUseCase,
    private val deleteTaskUseCase: DeleteTaskUseCase,
    private val postponeTaskUseCase: PostponeTaskUseCase,
    private val snoozeReminderUseCase: SnoozeReminderUseCase,
    settingsRepository: SettingsRepository,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val taskId: Long = savedStateHandle.get<Long>(ARG_TASK_ID) ?: INVALID_TASK_ID

    private sealed interface DetailLoadState {
        data object Loading : DetailLoadState
        data object NotFound : DetailLoadState
        data class Content(val detail: TaskWithDetails) : DetailLoadState
        data class Error(val message: String) : DetailLoadState
    }

    private data class DialogOverlay(
        val showPostponeSheet: Boolean = false,
        val showDeleteDialog: Boolean = false,
    )

    private val retryTrigger = MutableStateFlow(0)
    private val overlayState = MutableStateFlow(DialogOverlay())

    private val _effects = Channel<TaskDetailUiEffect>(Channel.BUFFERED)
    val effects: Flow<TaskDetailUiEffect> = _effects.receiveAsFlow()

    private val detailLoadFlow: Flow<DetailLoadState> = retryTrigger.flatMapLatest {
        if (taskId <= 0L) {
            flowOf(DetailLoadState.NotFound)
        } else {
            observeTaskDetailUseCase(taskId)
                .map { detail ->
                    if (detail == null) {
                        DetailLoadState.NotFound
                    } else {
                        DetailLoadState.Content(detail)
                    }
                }
                .onStart { emit(DetailLoadState.Loading) }
                .catch { throwable ->
                    emit(
                        DetailLoadState.Error(
                            throwable.message?.takeIf { it.isNotBlank() }
                                ?: "No se pudo cargar el detalle de la tarea.",
                        ),
                    )
                }
        }
    }

    private val preferencesFlow = settingsRepository.preferences
        .catch { emit(UserPreferences()) }

    val uiState: StateFlow<TaskDetailUiState> = combine(
        detailLoadFlow,
        preferencesFlow,
        clockProvider.currentDate,
        overlayState,
    ) { loadState, prefs, today, overlay ->
        TaskDetailUiState(
            isLoading = loadState is DetailLoadState.Loading,
            isNotFound = loadState is DetailLoadState.NotFound,
            errorMessage = (loadState as? DetailLoadState.Error)?.message,
            taskWithDetails = (loadState as? DetailLoadState.Content)?.detail,
            today = today,
            nowTime = clockProvider.nowTime(),
            zoneId = clockProvider.zoneId(),
            defaultReminderTime = prefs.defaultReminderTime,
            defaultSnoozeMinutes = prefs.defaultSnoozeMinutes,
            showPostponeSheet = overlay.showPostponeSheet,
            showDeleteDialog = overlay.showDeleteDialog,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TaskDetailUiState(
            today = clockProvider.today(),
            nowTime = clockProvider.nowTime(),
            zoneId = clockProvider.zoneId(),
        ),
    )

    fun onEvent(event: TaskDetailUiEvent) {
        when (event) {
            TaskDetailUiEvent.ToggleComplete -> toggleComplete()
            TaskDetailUiEvent.OpenPostpone -> {
                overlayState.update { it.copy(showPostponeSheet = true) }
            }

            TaskDetailUiEvent.DismissPostpone -> {
                overlayState.update { it.copy(showPostponeSheet = false) }
            }

            TaskDetailUiEvent.ConfirmSnoozeReminder -> snoozeReminder()
            is TaskDetailUiEvent.ConfirmRescheduleDue -> {
                rescheduleDue(event.newDate, event.newTime)
            }

            TaskDetailUiEvent.RequestDelete -> {
                overlayState.update { it.copy(showDeleteDialog = true) }
            }

            TaskDetailUiEvent.DismissDelete -> {
                overlayState.update { it.copy(showDeleteDialog = false) }
            }

            TaskDetailUiEvent.ConfirmDelete -> confirmDelete()
            TaskDetailUiEvent.Retry -> retryTrigger.update { it + 1 }
        }
    }

    private fun toggleComplete() {
        val current = uiState.value.taskWithDetails?.task ?: return
        viewModelScope.launch {
            val result = if (current.isCompleted) {
                reopenTaskUseCase(current.id)
            } else {
                completeTaskUseCase(current.id)
            }
            when (result) {
                is AppResult.Success -> {
                    val message = if (current.isCompleted) {
                        "Tarea marcada como pendiente"
                    } else {
                        "Tarea completada"
                    }
                    _effects.send(TaskDetailUiEffect.ShowSnackbar(message))
                }

                is AppResult.Error -> {
                    _effects.send(TaskDetailUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    private fun snoozeReminder() {
        val current = uiState.value.taskWithDetails?.task ?: return
        val minutes = uiState.value.defaultSnoozeMinutes
        overlayState.update { it.copy(showPostponeSheet = false) }
        viewModelScope.launch {
            when (val result = snoozeReminderUseCase(taskId = current.id)) {
                is AppResult.Success -> {
                    _effects.send(
                        TaskDetailUiEffect.ShowSnackbar("Recordatorio pospuesto $minutes min"),
                    )
                }

                is AppResult.Error -> {
                    _effects.send(TaskDetailUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    private fun rescheduleDue(newDate: LocalDate, newTime: LocalTime?) {
        val current = uiState.value.taskWithDetails?.task ?: return
        overlayState.update { it.copy(showPostponeSheet = false) }
        viewModelScope.launch {
            when (val result = postponeTaskUseCase(current.id, newDate, newTime)) {
                is AppResult.Success -> {
                    _effects.send(TaskDetailUiEffect.ShowSnackbar("Fecha reprogramada"))
                }

                is AppResult.Error -> {
                    _effects.send(TaskDetailUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    private fun confirmDelete() {
        val current = uiState.value.taskWithDetails?.task ?: return
        overlayState.update { it.copy(showDeleteDialog = false) }
        viewModelScope.launch {
            when (val result = deleteTaskUseCase(current.id)) {
                is AppResult.Success -> {
                    _effects.send(TaskDetailUiEffect.NavigateBack)
                }

                is AppResult.Error -> {
                    _effects.send(TaskDetailUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    companion object {
        const val ARG_TASK_ID = "taskId"
        private const val INVALID_TASK_ID = -1L
    }
}
