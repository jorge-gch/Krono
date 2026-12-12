package com.krono.app.ui.feature.tasks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.TaskFilter
import com.krono.app.domain.model.TaskSortOrder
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
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TasksViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val getFilteredTasksUseCase: GetFilteredTasksUseCase,
    private val completeTaskUseCase: CompleteTaskUseCase,
    private val reopenTaskUseCase: ReopenTaskUseCase,
    private val deleteTaskUseCase: DeleteTaskUseCase,
    private val postponeTaskUseCase: PostponeTaskUseCase,
    private val snoozeReminderUseCase: SnoozeReminderUseCase,
    observeCategoriesUseCase: ObserveCategoriesUseCase,
    settingsRepository: SettingsRepository,
    private val taskFilterNavigator: TaskFilterNavigator,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private data class QueryParams(
        val filter: TaskFilter,
        val sortOrder: TaskSortOrder,
        val categoryId: Long?,
        val searchQuery: String,
        val retryEpoch: Int,
    )

    private sealed interface TasksLoadState {
        data object Loading : TasksLoadState
        data class Content(val tasks: List<TaskWithDetails>) : TasksLoadState
        data class Error(val message: String) : TasksLoadState
    }

    private data class TransientOverlayState(
        val isSearchExpanded: Boolean = false,
        val taskPendingPostpone: TaskWithDetails? = null,
        val taskPendingDelete: TaskWithDetails? = null,
    )

    private val selectedFilterFlow: StateFlow<TaskFilter> = savedStateHandle
        .getStateFlow(KEY_FILTER, TaskFilter.TODAY.name)
        .map { name -> TaskFilter.entries.firstOrNull { it.name == name } ?: TaskFilter.TODAY }
        .stateIn(viewModelScope, SharingStarted.Eagerly, TaskFilter.TODAY)

    private val selectedSortFlow: StateFlow<TaskSortOrder> = savedStateHandle
        .getStateFlow(KEY_SORT, TaskSortOrder.DUE_DATE.name)
        .map { name -> TaskSortOrder.entries.firstOrNull { it.name == name } ?: TaskSortOrder.DUE_DATE }
        .stateIn(viewModelScope, SharingStarted.Eagerly, TaskSortOrder.DUE_DATE)

    private val selectedCategoryIdFlow: StateFlow<Long?> = savedStateHandle
        .getStateFlow(KEY_CATEGORY_ID, NO_CATEGORY_ID)
        .map { raw -> raw.takeIf { it > 0L } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val searchQueryFlow: StateFlow<String> = savedStateHandle
        .getStateFlow(KEY_SEARCH_QUERY, "")

    private val retryTrigger = MutableStateFlow(0)
    private val overlayState = MutableStateFlow(TransientOverlayState())

    private val _effects = Channel<TasksUiEffect>(Channel.BUFFERED)
    val effects: Flow<TasksUiEffect> = _effects.receiveAsFlow()

    private val queryParamsFlow: Flow<QueryParams> = combine(
        selectedFilterFlow,
        selectedSortFlow,
        selectedCategoryIdFlow,
        searchQueryFlow,
        retryTrigger,
    ) { filter, sort, categoryId, query, retry ->
        QueryParams(
            filter = filter,
            sortOrder = sort,
            categoryId = categoryId,
            searchQuery = query,
            retryEpoch = retry,
        )
    }

    private val tasksLoadFlow: Flow<TasksLoadState> = queryParamsFlow.flatMapLatest { params ->
        getFilteredTasksUseCase(
            filter = params.filter,
            sortOrder = params.sortOrder,
            categoryId = params.categoryId,
            searchQuery = params.searchQuery,
        )
            .map<List<TaskWithDetails>, TasksLoadState> { TasksLoadState.Content(it) }
            .onStart { emit(TasksLoadState.Loading) }
            .catch { throwable ->
                emit(
                    TasksLoadState.Error(
                        throwable.message?.takeIf { it.isNotBlank() }
                            ?: "No se pudieron cargar las tareas.",
                    ),
                )
            }
    }

    private val categoriesFlow = observeCategoriesUseCase.observeCategories()
        .catch { emit(emptyList()) }

    private val preferencesFlow = settingsRepository.preferences
        .catch { emit(UserPreferences()) }

    private val headerAndMetaFlow = combine(
        queryParamsFlow,
        categoriesFlow,
        preferencesFlow,
        clockProvider.currentDate,
    ) { params, categories, prefs, today ->
        HeaderMeta(
            params = params,
            categories = categories,
            preferences = prefs,
            today = today,
        )
    }

    private data class HeaderMeta(
        val params: QueryParams,
        val categories: List<com.krono.app.domain.model.Category>,
        val preferences: UserPreferences,
        val today: LocalDate,
    )

    val uiState: StateFlow<TasksUiState> = combine(
        tasksLoadFlow,
        headerAndMetaFlow,
        overlayState,
    ) { loadState, meta, overlay ->
        TasksUiState(
            isLoading = loadState is TasksLoadState.Loading,
            errorMessage = (loadState as? TasksLoadState.Error)?.message,
            selectedFilter = meta.params.filter,
            selectedSort = meta.params.sortOrder,
            selectedCategoryId = meta.params.categoryId,
            searchQuery = meta.params.searchQuery,
            isSearchExpanded = overlay.isSearchExpanded || meta.params.searchQuery.isNotEmpty(),
            categories = meta.categories.toImmutableList(),
            tasks = (loadState as? TasksLoadState.Content)?.tasks.orEmpty().toImmutableList(),
            today = meta.today,
            nowTime = clockProvider.nowTime(),
            defaultReminderTime = meta.preferences.defaultReminderTime,
            defaultSnoozeMinutes = meta.preferences.defaultSnoozeMinutes,
            taskPendingPostpone = overlay.taskPendingPostpone,
            taskPendingDelete = overlay.taskPendingDelete,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TasksUiState(
            selectedFilter = selectedFilterFlow.value,
            selectedSort = selectedSortFlow.value,
            selectedCategoryId = selectedCategoryIdFlow.value,
            searchQuery = searchQueryFlow.value,
            today = clockProvider.today(),
            nowTime = clockProvider.nowTime(),
        ),
    )

    init {
        viewModelScope.launch {
            taskFilterNavigator.pendingFilter
                .filterNotNull()
                .collect {
                    val requested = taskFilterNavigator.consumePendingFilter() ?: return@collect
                    savedStateHandle[KEY_FILTER] = requested.name
                    savedStateHandle[KEY_CATEGORY_ID] = NO_CATEGORY_ID
                    savedStateHandle[KEY_SEARCH_QUERY] = ""
                    overlayState.update { it.copy(isSearchExpanded = false) }
                }
        }
    }

    fun onEvent(event: TasksUiEvent) {
        when (event) {
            is TasksUiEvent.SelectFilter -> {
                savedStateHandle[KEY_FILTER] = event.filter.name
            }

            is TasksUiEvent.SelectSort -> {
                savedStateHandle[KEY_SORT] = event.sortOrder.name
            }

            is TasksUiEvent.SelectCategory -> {
                savedStateHandle[KEY_CATEGORY_ID] = event.categoryId ?: NO_CATEGORY_ID
            }

            is TasksUiEvent.SearchQueryChanged -> {
                savedStateHandle[KEY_SEARCH_QUERY] = event.query
            }

            is TasksUiEvent.ToggleSearch -> {
                if (!event.expanded) {
                    savedStateHandle[KEY_SEARCH_QUERY] = ""
                }
                overlayState.update { it.copy(isSearchExpanded = event.expanded) }
            }

            is TasksUiEvent.ToggleTaskCompletion -> {
                toggleTaskCompletion(event.taskWithDetails)
            }

            is TasksUiEvent.UndoCompleteTask -> {
                reopenTask(event.taskId, snackbarMessage = "Tarea restaurada")
            }

            is TasksUiEvent.RequestPostpone -> {
                overlayState.update { it.copy(taskPendingPostpone = event.taskWithDetails) }
            }

            TasksUiEvent.DismissPostpone -> {
                overlayState.update { it.copy(taskPendingPostpone = null) }
            }

            is TasksUiEvent.ConfirmSnoozeReminder -> {
                snoozeReminder(event.taskId)
            }

            is TasksUiEvent.ConfirmRescheduleTask -> {
                rescheduleTask(event.taskId, event.newDate, event.newTime)
            }

            is TasksUiEvent.RequestDelete -> {
                overlayState.update { it.copy(taskPendingDelete = event.taskWithDetails) }
            }

            TasksUiEvent.DismissDelete -> {
                overlayState.update { it.copy(taskPendingDelete = null) }
            }

            TasksUiEvent.ConfirmDelete -> {
                val target = overlayState.value.taskPendingDelete ?: return
                deleteTask(target.task.id)
            }

            TasksUiEvent.Retry -> {
                retryTrigger.update { it + 1 }
            }
        }
    }

    private fun toggleTaskCompletion(taskWithDetails: TaskWithDetails) {
        val task = taskWithDetails.task
        if (task.isCompleted) {
            reopenTask(task.id, snackbarMessage = "Tarea marcada como pendiente")
        } else {
            viewModelScope.launch {
                when (val result = completeTaskUseCase(task.id)) {
                    is AppResult.Success -> {
                        _effects.send(
                            TasksUiEffect.ShowSnackbar(
                                message = "Tarea completada",
                                undoTaskId = task.id,
                            ),
                        )
                    }

                    is AppResult.Error -> {
                        _effects.send(TasksUiEffect.ShowSnackbar(result.message))
                    }
                }
            }
        }
    }

    private fun reopenTask(taskId: Long, snackbarMessage: String) {
        viewModelScope.launch {
            when (val result = reopenTaskUseCase(taskId)) {
                is AppResult.Success -> {
                    _effects.send(TasksUiEffect.ShowSnackbar(snackbarMessage))
                }

                is AppResult.Error -> {
                    _effects.send(TasksUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    private fun snoozeReminder(taskId: Long) {
        overlayState.update { it.copy(taskPendingPostpone = null) }
        val snoozeMinutes = uiState.value.defaultSnoozeMinutes
        viewModelScope.launch {
            when (val result = snoozeReminderUseCase(taskId = taskId)) {
                is AppResult.Success -> {
                    _effects.send(
                        TasksUiEffect.ShowSnackbar("Recordatorio pospuesto $snoozeMinutes min"),
                    )
                }

                is AppResult.Error -> {
                    _effects.send(TasksUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    private fun rescheduleTask(taskId: Long, newDate: LocalDate, newTime: LocalTime?) {
        overlayState.update { it.copy(taskPendingPostpone = null) }
        viewModelScope.launch {
            when (val result = postponeTaskUseCase(taskId, newDate, newTime)) {
                is AppResult.Success -> {
                    _effects.send(TasksUiEffect.ShowSnackbar("Fecha de vencimiento reprogramada"))
                }

                is AppResult.Error -> {
                    _effects.send(TasksUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    private fun deleteTask(taskId: Long) {
        overlayState.update { it.copy(taskPendingDelete = null) }
        viewModelScope.launch {
            when (val result = deleteTaskUseCase(taskId)) {
                is AppResult.Success -> {
                    _effects.send(TasksUiEffect.ShowSnackbar("Tarea eliminada"))
                }

                is AppResult.Error -> {
                    _effects.send(TasksUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    companion object {
        const val KEY_FILTER = "tasks_selected_filter"
        const val KEY_SORT = "tasks_selected_sort"
        const val KEY_CATEGORY_ID = "tasks_selected_category_id"
        const val KEY_SEARCH_QUERY = "tasks_search_query"
        private const val NO_CATEGORY_ID = -1L
    }
}
