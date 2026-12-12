package com.krono.app.ui.feature.tasks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.scheduler.NotificationPermissionChecker
import com.krono.app.domain.usecase.category.ObserveCategoriesUseCase
import com.krono.app.domain.usecase.task.ObserveTaskDetailUseCase
import com.krono.app.domain.usecase.task.SaveTaskCommand
import com.krono.app.domain.usecase.task.SaveTaskUseCase
import com.krono.app.domain.usecase.task.ValidateTaskUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class TaskEditorViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val validateTaskUseCase: ValidateTaskUseCase,
    private val saveTaskUseCase: SaveTaskUseCase,
    private val observeTaskDetailUseCase: ObserveTaskDetailUseCase,
    private val observeCategoriesUseCase: ObserveCategoriesUseCase,
    private val settingsRepository: SettingsRepository,
    private val notificationPermissionChecker: NotificationPermissionChecker,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private val editingTaskId: Long? = savedStateHandle.get<Long>(ARG_TASK_ID)?.takeIf { it > 0L }
    private val initialDateEpochDay: Long? = savedStateHandle.get<Long>(ARG_INITIAL_DATE_EPOCH_DAY)

    private var cachedPreferences: UserPreferences = UserPreferences()
    private var baselineSnapshot: DraftSnapshot? = null

    private val _uiState = MutableStateFlow(
        TaskEditorUiState(
            isEditMode = editingTaskId != null,
            isLoading = editingTaskId != null && !isDraftPersisted(),
            today = clockProvider.today(),
        ),
    )
    val uiState: StateFlow<TaskEditorUiState> = _uiState.asStateFlow()

    private val _effects = Channel<TaskEditorUiEffect>(Channel.BUFFERED)
    val effects: Flow<TaskEditorUiEffect> = _effects.receiveAsFlow()

    private data class DraftSnapshot(
        val title: String,
        val description: String,
        val categoryId: Long?,
        val priority: TaskPriority,
        val dueDate: LocalDate?,
        val dueTime: LocalTime?,
        val beforeOffsets: Set<Int>,
        val includeAtDue: Boolean,
        val isPersistent: Boolean,
    )

    init {
        observeCategories()
        observeCurrentDate()
        initializeDraft()
    }

    private fun observeCategories() {
        viewModelScope.launch {
            observeCategoriesUseCase.observeCategories()
                .catch { emit(emptyList()) }
                .collect { categories ->
                    _uiState.update { it.copy(categories = categories.toImmutableList()) }
                }
        }
    }

    private fun observeCurrentDate() {
        viewModelScope.launch {
            clockProvider.currentDate.collect { date ->
                _uiState.update { it.copy(today = date) }
            }
        }
    }

    private fun initializeDraft() {
        viewModelScope.launch {
            cachedPreferences = runCatching { settingsRepository.getPreferences() }
                .getOrDefault(UserPreferences())

            _uiState.update {
                it.copy(defaultReminderTime = cachedPreferences.defaultReminderTime)
            }

            if (isDraftPersisted()) {
                restoreDraftFromSavedState()
                return@launch
            }

            if (editingTaskId != null) {
                loadExistingTask(editingTaskId)
            } else {
                initializeNewTaskDraft(cachedPreferences)
            }
        }
    }

    private suspend fun loadExistingTask(taskId: Long) {
        val detail = observeTaskDetailUseCase(taskId)
            .catch { emit(null) }
            .firstOrNull()

        if (detail == null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "No se encontró la tarea para editar.",
                )
            }
            return
        }

        val task = detail.task
        val beforeOffsets = detail.reminders
            .filter { it.kind == ReminderKind.BEFORE_DUE && it.offsetMinutes > 0 }
            .map { it.offsetMinutes }
            .toSet()
        val includeAtDue = detail.reminders.any { it.kind == ReminderKind.AT_DUE } ||
            task.isPersistentReminder

        val snapshot = DraftSnapshot(
            title = task.title,
            description = task.description,
            categoryId = task.categoryId,
            priority = task.priority,
            dueDate = task.dueDate,
            dueTime = task.dueTime,
            beforeOffsets = beforeOffsets,
            includeAtDue = includeAtDue,
            isPersistent = task.isPersistentReminder,
        )
        baselineSnapshot = snapshot
        applyDraftSnapshot(snapshot, isLoading = false, hasUnsavedChanges = false)
        persistDraftToSavedState(snapshot, hasUnsavedChanges = false)
    }

    private fun initializeNewTaskDraft(preferences: UserPreferences) {
        val preselectedDate = initialDateEpochDay?.let { LocalDate.ofEpochDay(it) }
        val defaultBefore = if (preselectedDate != null) {
            preferences.defaultReminderOffsetsMinutes.filter { it > 0 }.toSet()
        } else {
            emptySet()
        }
        val defaultAtDue = preselectedDate != null &&
            preferences.defaultReminderOffsetsMinutes.contains(0)

        val snapshot = DraftSnapshot(
            title = "",
            description = "",
            categoryId = null,
            priority = TaskPriority.MEDIUM,
            dueDate = preselectedDate,
            dueTime = null,
            beforeOffsets = defaultBefore,
            includeAtDue = defaultAtDue,
            isPersistent = false,
        )
        baselineSnapshot = snapshot
        applyDraftSnapshot(snapshot, isLoading = false, hasUnsavedChanges = false)
        persistDraftToSavedState(snapshot, hasUnsavedChanges = false)
    }

    fun onEvent(event: TaskEditorUiEvent) {
        when (event) {
            is TaskEditorUiEvent.TitleChanged -> updateDraft { current ->
                current.copy(title = event.value)
            }.also {
                _uiState.update { it.copy(titleError = null, errorMessage = null) }
            }

            is TaskEditorUiEvent.DescriptionChanged -> updateDraft { current ->
                current.copy(description = event.value)
            }.also {
                _uiState.update { it.copy(descriptionError = null, errorMessage = null) }
            }

            is TaskEditorUiEvent.CategorySelected -> updateDraft { current ->
                current.copy(categoryId = event.categoryId)
            }

            is TaskEditorUiEvent.PrioritySelected -> updateDraft { current ->
                val autoPersist = event.priority == TaskPriority.URGENT &&
                    cachedPreferences.autoPersistentForUrgent &&
                    current.dueDate != null
                current.copy(
                    priority = event.priority,
                    isPersistent = if (autoPersist) true else current.isPersistent,
                    includeAtDue = if (autoPersist) true else current.includeAtDue,
                )
            }

            is TaskEditorUiEvent.DateSelected -> updateDraft { current ->
                if (event.date == null) {
                    current.copy(
                        dueDate = null,
                        dueTime = null,
                        beforeOffsets = emptySet(),
                        includeAtDue = false,
                        isPersistent = false,
                    )
                } else {
                    val wasUnscheduled = current.dueDate == null
                    val defaultBefore = if (wasUnscheduled && current.beforeOffsets.isEmpty() && !current.includeAtDue) {
                        cachedPreferences.defaultReminderOffsetsMinutes.filter { it > 0 }.toSet()
                    } else {
                        current.beforeOffsets
                    }
                    val defaultAtDue = if (wasUnscheduled && current.beforeOffsets.isEmpty() && !current.includeAtDue) {
                        cachedPreferences.defaultReminderOffsetsMinutes.contains(0)
                    } else {
                        current.includeAtDue
                    }
                    val autoPersist = wasUnscheduled &&
                        current.priority == TaskPriority.URGENT &&
                        cachedPreferences.autoPersistentForUrgent
                    current.copy(
                        dueDate = event.date,
                        beforeOffsets = defaultBefore,
                        includeAtDue = defaultAtDue || autoPersist,
                        isPersistent = current.isPersistent || autoPersist,
                    )
                }
            }

            is TaskEditorUiEvent.TimeSelected -> updateDraft { current ->
                val resolvedDate = if (event.time != null && current.dueDate == null) {
                    clockProvider.today()
                } else {
                    current.dueDate
                }
                current.copy(
                    dueDate = resolvedDate,
                    dueTime = event.time,
                )
            }

            is TaskEditorUiEvent.ToggleBeforeOffset -> updateDraft { current ->
                val updatedOffsets = if (event.offsetMinutes in current.beforeOffsets) {
                    current.beforeOffsets - event.offsetMinutes
                } else {
                    current.beforeOffsets + event.offsetMinutes
                }
                val resolvedDate = if (updatedOffsets.isNotEmpty() && current.dueDate == null) {
                    clockProvider.today()
                } else {
                    current.dueDate
                }
                current.copy(
                    dueDate = resolvedDate,
                    beforeOffsets = updatedOffsets,
                )
            }

            TaskEditorUiEvent.ToggleAtDueReminder -> updateDraft { current ->
                val nextIncludeAtDue = !current.includeAtDue
                val resolvedDate = if (nextIncludeAtDue && current.dueDate == null) {
                    clockProvider.today()
                } else {
                    current.dueDate
                }
                current.copy(
                    dueDate = resolvedDate,
                    includeAtDue = nextIncludeAtDue,
                    isPersistent = if (!nextIncludeAtDue) false else current.isPersistent,
                )
            }

            TaskEditorUiEvent.TogglePersistentReminder -> updateDraft { current ->
                val nextPersistent = !current.isPersistent
                val resolvedDate = if (nextPersistent && current.dueDate == null) {
                    clockProvider.today()
                } else {
                    current.dueDate
                }
                current.copy(
                    dueDate = resolvedDate,
                    includeAtDue = if (nextPersistent) true else current.includeAtDue,
                    isPersistent = nextPersistent,
                )
            }

            TaskEditorUiEvent.Save -> saveTask()

            TaskEditorUiEvent.RequestClose -> {
                if (_uiState.value.isSaving) return
                if (_uiState.value.hasUnsavedChanges) {
                    _uiState.update { it.copy(showDiscardDialog = true) }
                } else {
                    viewModelScope.launch { _effects.send(TaskEditorUiEffect.Dismissed) }
                }
            }

            TaskEditorUiEvent.DismissDiscardDialog -> {
                _uiState.update { it.copy(showDiscardDialog = false) }
            }

            TaskEditorUiEvent.ConfirmDiscard -> {
                _uiState.update { it.copy(showDiscardDialog = false) }
                viewModelScope.launch { _effects.send(TaskEditorUiEffect.Dismissed) }
            }
        }
    }

    private fun saveTask() {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) return

        val validation = validateTaskUseCase(state.title, state.description)
        if (!validation.isValid) {
            _uiState.update {
                it.copy(
                    titleError = validation.titleError,
                    descriptionError = validation.descriptionError,
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                isSaving = true,
                titleError = null,
                descriptionError = null,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            val command = SaveTaskCommand(
                taskId = editingTaskId,
                title = state.title,
                description = state.description,
                categoryId = state.categoryId,
                priority = state.priority,
                dueDate = state.dueDate,
                dueTime = state.dueTime,
                beforeOffsetsMinutes = state.selectedBeforeOffsets,
                includeAtDueReminder = state.includeAtDueReminder || state.isPersistentReminder,
                isPersistentReminder = state.isPersistentReminder,
            )
            when (val result = saveTaskUseCase(command)) {
                is AppResult.Success -> {
                    val shouldRequestPermission = editingTaskId == null &&
                        state.hasAnyReminder &&
                        cachedPreferences.notificationsEnabled &&
                        !notificationPermissionChecker.hasPostNotificationsPermission()

                    _uiState.update { it.copy(isSaving = false, hasUnsavedChanges = false) }
                    _effects.send(
                        TaskEditorUiEffect.Saved(
                            taskId = result.data,
                            requestNotificationPermission = shouldRequestPermission,
                        ),
                    )
                }

                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = result.message,
                        )
                    }
                    _effects.send(TaskEditorUiEffect.ShowError(result.message))
                }
            }
        }
    }

    private fun currentDraftSnapshot(): DraftSnapshot {
        val state = _uiState.value
        return DraftSnapshot(
            title = state.title,
            description = state.description,
            categoryId = state.categoryId,
            priority = state.priority,
            dueDate = state.dueDate,
            dueTime = state.dueTime,
            beforeOffsets = state.selectedBeforeOffsets,
            includeAtDue = state.includeAtDueReminder,
            isPersistent = state.isPersistentReminder,
        )
    }

    private fun updateDraft(transform: (DraftSnapshot) -> DraftSnapshot) {
        val next = transform(currentDraftSnapshot())
        val dirty = baselineSnapshot?.let { it != next } ?: true
        applyDraftSnapshot(next, isLoading = false, hasUnsavedChanges = dirty)
        persistDraftToSavedState(next, hasUnsavedChanges = dirty)
    }

    private fun applyDraftSnapshot(
        snapshot: DraftSnapshot,
        isLoading: Boolean,
        hasUnsavedChanges: Boolean,
    ) {
        _uiState.update {
            it.copy(
                isLoading = isLoading,
                title = snapshot.title,
                description = snapshot.description,
                categoryId = snapshot.categoryId,
                priority = snapshot.priority,
                dueDate = snapshot.dueDate,
                dueTime = snapshot.dueTime,
                selectedBeforeOffsets = snapshot.beforeOffsets.toImmutableSet(),
                includeAtDueReminder = snapshot.includeAtDue,
                isPersistentReminder = snapshot.isPersistent,
                hasUnsavedChanges = hasUnsavedChanges,
            )
        }
    }

    private fun isDraftPersisted(): Boolean =
        savedStateHandle.get<Boolean>(KEY_DRAFT_INITIALIZED) == true

    private fun persistDraftToSavedState(
        snapshot: DraftSnapshot,
        hasUnsavedChanges: Boolean,
    ) {
        savedStateHandle[KEY_DRAFT_INITIALIZED] = true
        savedStateHandle[KEY_DRAFT_TITLE] = snapshot.title
        savedStateHandle[KEY_DRAFT_DESCRIPTION] = snapshot.description
        savedStateHandle[KEY_DRAFT_CATEGORY_ID] = snapshot.categoryId ?: NO_ID
        savedStateHandle[KEY_DRAFT_PRIORITY] = snapshot.priority.name
        savedStateHandle[KEY_DRAFT_DUE_DATE_EPOCH_DAY] = snapshot.dueDate?.toEpochDay() ?: NO_DATE
        savedStateHandle[KEY_DRAFT_DUE_TIME_MINUTES] = snapshot.dueTime?.let {
            it.hour * 60 + it.minute
        } ?: NO_TIME
        savedStateHandle[KEY_DRAFT_BEFORE_OFFSETS] = snapshot.beforeOffsets
            .sorted()
            .joinToString(",")
        savedStateHandle[KEY_DRAFT_INCLUDE_AT_DUE] = snapshot.includeAtDue
        savedStateHandle[KEY_DRAFT_IS_PERSISTENT] = snapshot.isPersistent
        savedStateHandle[KEY_DRAFT_DIRTY] = hasUnsavedChanges
    }

    private fun restoreDraftFromSavedState() {
        val title = savedStateHandle.get<String>(KEY_DRAFT_TITLE).orEmpty()
        val description = savedStateHandle.get<String>(KEY_DRAFT_DESCRIPTION).orEmpty()
        val categoryId = savedStateHandle.get<Long>(KEY_DRAFT_CATEGORY_ID)?.takeIf { it > 0L }
        val priority = savedStateHandle.get<String>(KEY_DRAFT_PRIORITY)
            ?.let { TaskPriority.fromName(it) }
            ?: TaskPriority.MEDIUM
        val dueDate = savedStateHandle.get<Long>(KEY_DRAFT_DUE_DATE_EPOCH_DAY)
            ?.takeIf { it != NO_DATE }
            ?.let { LocalDate.ofEpochDay(it) }
        val dueTime = savedStateHandle.get<Int>(KEY_DRAFT_DUE_TIME_MINUTES)
            ?.takeIf { it in 0 until 24 * 60 }
            ?.let { LocalTime.of(it / 60, it % 60) }
        val offsets = savedStateHandle.get<String>(KEY_DRAFT_BEFORE_OFFSETS)
            .orEmpty()
            .split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it > 0 }
            .toSet()
        val includeAtDue = savedStateHandle.get<Boolean>(KEY_DRAFT_INCLUDE_AT_DUE) == true
        val isPersistent = savedStateHandle.get<Boolean>(KEY_DRAFT_IS_PERSISTENT) == true
        val dirty = savedStateHandle.get<Boolean>(KEY_DRAFT_DIRTY) == true

        val snapshot = DraftSnapshot(
            title = title,
            description = description,
            categoryId = categoryId,
            priority = priority,
            dueDate = dueDate,
            dueTime = dueTime,
            beforeOffsets = offsets,
            includeAtDue = includeAtDue,
            isPersistent = isPersistent,
        )
        applyDraftSnapshot(snapshot, isLoading = false, hasUnsavedChanges = dirty)
    }

    companion object {
        const val ARG_TASK_ID = "taskId"
        const val ARG_INITIAL_DATE_EPOCH_DAY = "initialDateEpochDay"

        private const val KEY_DRAFT_INITIALIZED = "editor_draft_initialized"
        private const val KEY_DRAFT_TITLE = "editor_draft_title"
        private const val KEY_DRAFT_DESCRIPTION = "editor_draft_description"
        private const val KEY_DRAFT_CATEGORY_ID = "editor_draft_category_id"
        private const val KEY_DRAFT_PRIORITY = "editor_draft_priority"
        private const val KEY_DRAFT_DUE_DATE_EPOCH_DAY = "editor_draft_due_date_epoch_day"
        private const val KEY_DRAFT_DUE_TIME_MINUTES = "editor_draft_due_time_minutes"
        private const val KEY_DRAFT_BEFORE_OFFSETS = "editor_draft_before_offsets"
        private const val KEY_DRAFT_INCLUDE_AT_DUE = "editor_draft_include_at_due"
        private const val KEY_DRAFT_IS_PERSISTENT = "editor_draft_is_persistent"
        private const val KEY_DRAFT_DIRTY = "editor_draft_dirty"
        private const val NO_ID = -1L
        private const val NO_DATE = Long.MIN_VALUE
        private const val NO_TIME = -1
    }
}
