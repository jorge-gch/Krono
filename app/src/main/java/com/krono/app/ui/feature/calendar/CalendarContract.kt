package com.krono.app.ui.feature.calendar

import androidx.compose.runtime.Immutable
import com.krono.app.domain.model.CalendarDaySummary
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

enum class CalendarViewMode {
    MONTH,
    WEEK,
}

@Immutable
data class CalendarUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val viewMode: CalendarViewMode = CalendarViewMode.MONTH,
    val selectedDate: LocalDate = LocalDate.now(),
    val visibleMonth: YearMonth = YearMonth.now(),
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
    val today: LocalDate = LocalDate.now(),
    val nowTime: LocalTime = LocalTime.now(),
    val daySummaries: ImmutableMap<LocalDate, CalendarDaySummary> = persistentMapOf(),
    val selectedDateTasks: ImmutableList<TaskWithDetails> = persistentListOf(),
    val defaultReminderTime: LocalTime = LocalTime.of(
        UserPreferences.DEFAULT_REMINDER_HOUR,
        UserPreferences.DEFAULT_REMINDER_MINUTE,
    ),
    val defaultSnoozeMinutes: Int = UserPreferences.DEFAULT_SNOOZE_MINUTES,
    val taskPendingPostpone: TaskWithDetails? = null,
    val taskPendingDelete: TaskWithDetails? = null,
)

sealed interface CalendarUiEvent {
    data class SelectDate(val date: LocalDate) : CalendarUiEvent
    data class SelectViewMode(val mode: CalendarViewMode) : CalendarUiEvent
    data class VisibleMonthChanged(val yearMonth: YearMonth) : CalendarUiEvent
    data object JumpToToday : CalendarUiEvent
    data class ToggleTaskCompletion(val taskWithDetails: TaskWithDetails) : CalendarUiEvent
    data class UndoCompleteTask(val taskId: Long) : CalendarUiEvent
    data class RequestPostpone(val taskWithDetails: TaskWithDetails) : CalendarUiEvent
    data object DismissPostpone : CalendarUiEvent
    data class ConfirmSnoozeReminder(val taskId: Long) : CalendarUiEvent
    data class ConfirmRescheduleTask(
        val taskId: Long,
        val newDate: LocalDate,
        val newTime: LocalTime?,
    ) : CalendarUiEvent
    data class RequestDelete(val taskWithDetails: TaskWithDetails) : CalendarUiEvent
    data object DismissDelete : CalendarUiEvent
    data object ConfirmDelete : CalendarUiEvent
    data object Retry : CalendarUiEvent
}

sealed interface CalendarUiEffect {
    data class ShowSnackbar(
        val message: String,
        val undoTaskId: Long? = null,
    ) : CalendarUiEffect

    data class ScrollToDate(val date: LocalDate) : CalendarUiEffect
}
