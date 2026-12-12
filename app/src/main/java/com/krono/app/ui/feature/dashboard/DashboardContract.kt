package com.krono.app.ui.feature.dashboard

import androidx.compose.runtime.Immutable
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.domain.model.DashboardSummary
import com.krono.app.domain.model.TaskFilter
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

enum class DashboardPermissionNotice {
    NONE,
    POST_NOTIFICATIONS,
    EXACT_ALARM,
}

@Immutable
data class DashboardUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val userDisplayName: String = "",
    val today: LocalDate = LocalDate.now(),
    val nowTime: LocalTime = LocalTime.now(),
    val pendingCount: Int = 0,
    val completedTodayCount: Int = 0,
    val overdueCount: Int = 0,
    val dueTodayTotalCount: Int = 0,
    val dueTodayCompletedCount: Int = 0,
    val extraCompletedTodayCount: Int = 0,
    val dailyProgress: Float = 0f,
    val upcomingTasks: ImmutableList<TaskWithDetails> = persistentListOf(),
    val defaultReminderTime: LocalTime = LocalTime.of(
        UserPreferences.DEFAULT_REMINDER_HOUR,
        UserPreferences.DEFAULT_REMINDER_MINUTE,
    ),
    val defaultSnoozeMinutes: Int = UserPreferences.DEFAULT_SNOOZE_MINUTES,
    val permissionNotice: DashboardPermissionNotice = DashboardPermissionNotice.NONE,
    val notificationPermissionAskedOnce: Boolean = false,
    val taskPendingPostpone: TaskWithDetails? = null,
    val taskPendingDelete: TaskWithDetails? = null,
) {
    val greeting: String
        get() {
            val prefix = when (nowTime.hour) {
                in 5..11 -> "Buenos días"
                in 12..18 -> "Buenas tardes"
                else -> "Buenas noches"
            }
            val cleanName = userDisplayName.trim()
            return if (cleanName.isNotEmpty()) "$prefix, $cleanName" else prefix
        }

    val formattedDate: String
        get() = DateTimeFormatters.formatFullDate(today)

    val isAllClear: Boolean
        get() = !isLoading && errorMessage == null && pendingCount == 0 && upcomingTasks.isEmpty()

    companion object {
        fun fromSummary(
            summary: DashboardSummary,
            userDisplayName: String,
            today: LocalDate,
            nowTime: LocalTime,
            preferences: UserPreferences,
            permissionNotice: DashboardPermissionNotice,
            taskPendingPostpone: TaskWithDetails?,
            taskPendingDelete: TaskWithDetails?,
        ): DashboardUiState = DashboardUiState(
            isLoading = false,
            errorMessage = null,
            userDisplayName = userDisplayName,
            today = today,
            nowTime = nowTime,
            pendingCount = summary.pendingCount,
            completedTodayCount = summary.completedTodayCount,
            overdueCount = summary.overdueCount,
            dueTodayTotalCount = summary.dueTodayTotalCount,
            dueTodayCompletedCount = summary.dueTodayCompletedCount,
            extraCompletedTodayCount = summary.extraCompletedTodayCount,
            dailyProgress = summary.dailyProgress,
            upcomingTasks = kotlinx.collections.immutable.persistentListOf<TaskWithDetails>()
                .addAll(summary.upcomingTasks),
            defaultReminderTime = preferences.defaultReminderTime,
            defaultSnoozeMinutes = preferences.defaultSnoozeMinutes,
            permissionNotice = permissionNotice,
            notificationPermissionAskedOnce = preferences.notificationPermissionAskedOnce,
            taskPendingPostpone = taskPendingPostpone,
            taskPendingDelete = taskPendingDelete,
        )
    }
}

sealed interface DashboardUiEvent {
    data object RefreshPermissions : DashboardUiEvent
    data object DismissExactAlarmBanner : DashboardUiEvent
    data object MarkNotificationPermissionAsked : DashboardUiEvent
    data class OpenTasksWithFilter(val filter: TaskFilter) : DashboardUiEvent
    data class ToggleTaskCompletion(val taskWithDetails: TaskWithDetails) : DashboardUiEvent
    data class UndoCompleteTask(val taskId: Long) : DashboardUiEvent
    data class RequestPostpone(val taskWithDetails: TaskWithDetails) : DashboardUiEvent
    data object DismissPostpone : DashboardUiEvent
    data class ConfirmSnoozeReminder(val taskId: Long) : DashboardUiEvent
    data class ConfirmRescheduleTask(
        val taskId: Long,
        val newDate: LocalDate,
        val newTime: LocalTime?,
    ) : DashboardUiEvent
    data class RequestDelete(val taskWithDetails: TaskWithDetails) : DashboardUiEvent
    data object DismissDelete : DashboardUiEvent
    data object ConfirmDelete : DashboardUiEvent
    data object Retry : DashboardUiEvent
}

sealed interface DashboardUiEffect {
    data class ShowSnackbar(
        val message: String,
        val undoTaskId: Long? = null,
    ) : DashboardUiEffect

    data object NavigateToTasks : DashboardUiEffect
}
