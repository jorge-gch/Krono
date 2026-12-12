package com.krono.app.ui.feature.tasks

import androidx.compose.runtime.Immutable
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.UserPreferences
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

@Immutable
data class TaskEditorUiState(
    val isEditMode: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val title: String = "",
    val description: String = "",
    val titleError: String? = null,
    val descriptionError: String? = null,
    val categoryId: Long? = null,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val selectedBeforeOffsets: ImmutableSet<Int> = persistentSetOf(),
    val includeAtDueReminder: Boolean = false,
    val isPersistentReminder: Boolean = false,
    val categories: ImmutableList<Category> = persistentListOf(),
    val defaultReminderTime: LocalTime = LocalTime.of(
        UserPreferences.DEFAULT_REMINDER_HOUR,
        UserPreferences.DEFAULT_REMINDER_MINUTE,
    ),
    val today: LocalDate = LocalDate.now(),
    val hasUnsavedChanges: Boolean = false,
    val showDiscardDialog: Boolean = false,
    val errorMessage: String? = null,
) {
    val hasAnyReminder: Boolean
        get() = includeAtDueReminder || selectedBeforeOffsets.isNotEmpty() || isPersistentReminder
}

sealed interface TaskEditorUiEvent {
    data class TitleChanged(val value: String) : TaskEditorUiEvent
    data class DescriptionChanged(val value: String) : TaskEditorUiEvent
    data class CategorySelected(val categoryId: Long?) : TaskEditorUiEvent
    data class PrioritySelected(val priority: TaskPriority) : TaskEditorUiEvent
    data class DateSelected(val date: LocalDate?) : TaskEditorUiEvent
    data class TimeSelected(val time: LocalTime?) : TaskEditorUiEvent
    data class ToggleBeforeOffset(val offsetMinutes: Int) : TaskEditorUiEvent
    data object ToggleAtDueReminder : TaskEditorUiEvent
    data object TogglePersistentReminder : TaskEditorUiEvent
    data object Save : TaskEditorUiEvent
    data object RequestClose : TaskEditorUiEvent
    data object DismissDiscardDialog : TaskEditorUiEvent
    data object ConfirmDiscard : TaskEditorUiEvent
}

sealed interface TaskEditorUiEffect {
    data class Saved(
        val taskId: Long,
        val requestNotificationPermission: Boolean,
    ) : TaskEditorUiEffect

    data object Dismissed : TaskEditorUiEffect
    data class ShowError(val message: String) : TaskEditorUiEffect
}
