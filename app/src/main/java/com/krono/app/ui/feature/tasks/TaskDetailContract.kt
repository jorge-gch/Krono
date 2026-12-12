package com.krono.app.ui.feature.tasks

import androidx.compose.runtime.Immutable
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Immutable
data class TaskDetailUiState(
    val isLoading: Boolean = true,
    val isNotFound: Boolean = false,
    val errorMessage: String? = null,
    val taskWithDetails: TaskWithDetails? = null,
    val today: LocalDate = LocalDate.now(),
    val nowTime: LocalTime = LocalTime.now(),
    val zoneId: ZoneId = ZoneId.systemDefault(),
    val defaultReminderTime: LocalTime = LocalTime.of(
        UserPreferences.DEFAULT_REMINDER_HOUR,
        UserPreferences.DEFAULT_REMINDER_MINUTE,
    ),
    val defaultSnoozeMinutes: Int = UserPreferences.DEFAULT_SNOOZE_MINUTES,
    val showPostponeSheet: Boolean = false,
    val showDeleteDialog: Boolean = false,
)

sealed interface TaskDetailUiEvent {
    data object ToggleComplete : TaskDetailUiEvent
    data object OpenPostpone : TaskDetailUiEvent
    data object DismissPostpone : TaskDetailUiEvent
    data object ConfirmSnoozeReminder : TaskDetailUiEvent
    data class ConfirmRescheduleDue(
        val newDate: LocalDate,
        val newTime: LocalTime?,
    ) : TaskDetailUiEvent
    data object RequestDelete : TaskDetailUiEvent
    data object DismissDelete : TaskDetailUiEvent
    data object ConfirmDelete : TaskDetailUiEvent
    data object Retry : TaskDetailUiEvent
}

sealed interface TaskDetailUiEffect {
    data class ShowSnackbar(val message: String) : TaskDetailUiEffect
    data object NavigateBack : TaskDetailUiEffect
}
