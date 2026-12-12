package com.krono.app.ui.feature.tasks

import androidx.compose.runtime.Immutable
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.TaskFilter
import com.krono.app.domain.model.TaskSortOrder
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class TasksUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val selectedFilter: TaskFilter = TaskFilter.TODAY,
    val selectedSort: TaskSortOrder = TaskSortOrder.DUE_DATE,
    val selectedCategoryId: Long? = null,
    val searchQuery: String = "",
    val isSearchExpanded: Boolean = false,
    val categories: ImmutableList<Category> = persistentListOf(),
    val tasks: ImmutableList<TaskWithDetails> = persistentListOf(),
    val today: LocalDate = LocalDate.now(),
    val nowTime: LocalTime = LocalTime.now(),
    val defaultReminderTime: LocalTime = LocalTime.of(
        UserPreferences.DEFAULT_REMINDER_HOUR,
        UserPreferences.DEFAULT_REMINDER_MINUTE,
    ),
    val defaultSnoozeMinutes: Int = UserPreferences.DEFAULT_SNOOZE_MINUTES,
    val taskPendingPostpone: TaskWithDetails? = null,
    val taskPendingDelete: TaskWithDetails? = null,
) {
    val isEmpty: Boolean
        get() = !isLoading && errorMessage == null && tasks.isEmpty()

    val selectedCategory: Category?
        get() = selectedCategoryId?.let { id -> categories.firstOrNull { it.id == id } }
}

sealed interface TasksUiEvent {
    data class SelectFilter(val filter: TaskFilter) : TasksUiEvent
    data class SelectSort(val sortOrder: TaskSortOrder) : TasksUiEvent
    data class SelectCategory(val categoryId: Long?) : TasksUiEvent
    data class SearchQueryChanged(val query: String) : TasksUiEvent
    data class ToggleSearch(val expanded: Boolean) : TasksUiEvent
    data class ToggleTaskCompletion(val taskWithDetails: TaskWithDetails) : TasksUiEvent
    data class UndoCompleteTask(val taskId: Long) : TasksUiEvent
    data class RequestPostpone(val taskWithDetails: TaskWithDetails) : TasksUiEvent
    data object DismissPostpone : TasksUiEvent
    data class ConfirmSnoozeReminder(val taskId: Long) : TasksUiEvent
    data class ConfirmRescheduleTask(
        val taskId: Long,
        val newDate: LocalDate,
        val newTime: LocalTime?,
    ) : TasksUiEvent
    data class RequestDelete(val taskWithDetails: TaskWithDetails) : TasksUiEvent
    data object DismissDelete : TasksUiEvent
    data object ConfirmDelete : TasksUiEvent
    data object Retry : TasksUiEvent
}

sealed interface TasksUiEffect {
    data class ShowSnackbar(
        val message: String,
        val undoTaskId: Long? = null,
    ) : TasksUiEffect
}
