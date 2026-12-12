package com.krono.app.ui.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.DashboardSummary
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.scheduler.ExactAlarmPermissionChecker
import com.krono.app.domain.scheduler.NotificationPermissionChecker
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.domain.usecase.dashboard.ObserveDashboardSummaryUseCase
import com.krono.app.domain.usecase.reminder.SnoozeReminderUseCase
import com.krono.app.domain.usecase.settings.UpdatePreferencesUseCase
import com.krono.app.domain.usecase.task.CompleteTaskUseCase
import com.krono.app.domain.usecase.task.DeleteTaskUseCase
import com.krono.app.domain.usecase.task.PostponeTaskUseCase
import com.krono.app.domain.usecase.task.ReopenTaskUseCase
import com.krono.app.ui.navigation.TaskFilterNavigator
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val observeDashboardSummaryUseCase: ObserveDashboardSummaryUseCase,
    private val completeTaskUseCase: CompleteTaskUseCase,
    private val reopenTaskUseCase: ReopenTaskUseCase,
    private val deleteTaskUseCase: DeleteTaskUseCase,
    private val postponeTaskUseCase: PostponeTaskUseCase,
    private val snoozeReminderUseCase: SnoozeReminderUseCase,
    settingsRepository: SettingsRepository,
    private val updatePreferencesUseCase: UpdatePreferencesUseCase,
    private val reminderScheduler: ReminderScheduler,
    private val clockProvider: ClockProvider,
    private val exactAlarmPermissionChecker: ExactAlarmPermissionChecker,
    private val notificationPermissionChecker: NotificationPermissionChecker,
    private val taskFilterNavigator: TaskFilterNavigator,
) : ViewModel() {

    private sealed interface SummaryLoadState {
        data object Loading : SummaryLoadState
        data class Content(val summary: DashboardSummary) : SummaryLoadState
        data class Error(val message: String) : SummaryLoadState
    }

    private data class OverlayState(
        val taskPendingPostpone: TaskWithDetails? = null,
        val taskPendingDelete: TaskWithDetails? = null,
    )

    private val retryTrigger = MutableStateFlow(0)
    private val permissionRefreshTrigger = MutableStateFlow(0)
    private val overlayState = MutableStateFlow(OverlayState())

    private var lastKnownExactAlarmGranted: Boolean = exactAlarmPermissionChecker.canScheduleExactAlarms()

    private val _effects = Channel<DashboardUiEffect>(Channel.BUFFERED)
    val effects: Flow<DashboardUiEffect> = _effects.receiveAsFlow()

    private val summaryLoadFlow: Flow<SummaryLoadState> = retryTrigger.flatMapLatest {
        observeDashboardSummaryUseCase()
            .map<DashboardSummary, SummaryLoadState> { SummaryLoadState.Content(it) }
            .onStart { emit(SummaryLoadState.Loading) }
            .catch { throwable ->
                emit(
                    SummaryLoadState.Error(
                        throwable.message?.takeIf { it.isNotBlank() }
                            ?: "No se pudo cargar el resumen diario.",
                    ),
                )
            }
    }

    private val preferencesFlow = settingsRepository.preferences
        .catch { emit(UserPreferences()) }

    val uiState: StateFlow<DashboardUiState> = combine(
        summaryLoadFlow,
        preferencesFlow,
        clockProvider.currentDate,
        permissionRefreshTrigger,
        overlayState,
    ) { loadState, prefs, today, _, overlay ->
        val nowTime = clockProvider.nowTime()
        when (loadState) {
            SummaryLoadState.Loading -> DashboardUiState(
                isLoading = true,
                userDisplayName = prefs.userDisplayName,
                today = today,
                nowTime = nowTime,
                defaultReminderTime = prefs.defaultReminderTime,
                defaultSnoozeMinutes = prefs.defaultSnoozeMinutes,
                notificationPermissionAskedOnce = prefs.notificationPermissionAskedOnce,
            )

            is SummaryLoadState.Error -> DashboardUiState(
                isLoading = false,
                errorMessage = loadState.message,
                userDisplayName = prefs.userDisplayName,
                today = today,
                nowTime = nowTime,
                defaultReminderTime = prefs.defaultReminderTime,
                defaultSnoozeMinutes = prefs.defaultSnoozeMinutes,
                notificationPermissionAskedOnce = prefs.notificationPermissionAskedOnce,
            )

            is SummaryLoadState.Content -> {
                val permissionNotice = resolvePermissionNotice(
                    preferences = prefs,
                    pendingCount = loadState.summary.pendingCount,
                    nowMillis = clockProvider.nowMillis(),
                )
                DashboardUiState.fromSummary(
                    summary = loadState.summary,
                    userDisplayName = prefs.userDisplayName,
                    today = today,
                    nowTime = nowTime,
                    preferences = prefs,
                    permissionNotice = permissionNotice,
                    taskPendingPostpone = overlay.taskPendingPostpone,
                    taskPendingDelete = overlay.taskPendingDelete,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState(
            today = clockProvider.today(),
            nowTime = clockProvider.nowTime(),
        ),
    )

    fun onEvent(event: DashboardUiEvent) {
        when (event) {
            DashboardUiEvent.RefreshPermissions -> refreshPermissions()
            DashboardUiEvent.DismissExactAlarmBanner -> dismissExactAlarmBanner()
            DashboardUiEvent.MarkNotificationPermissionAsked -> {
                viewModelScope.launch {
                    updatePreferencesUseCase.markNotificationPermissionAsked()
                    permissionRefreshTrigger.update { it + 1 }
                }
            }

            is DashboardUiEvent.OpenTasksWithFilter -> {
                taskFilterNavigator.navigateWithFilter(event.filter)
                viewModelScope.launch { _effects.send(DashboardUiEffect.NavigateToTasks) }
            }

            is DashboardUiEvent.ToggleTaskCompletion -> toggleTaskCompletion(event.taskWithDetails)
            is DashboardUiEvent.UndoCompleteTask -> reopenTask(event.taskId, "Tarea restaurada")
            is DashboardUiEvent.RequestPostpone -> {
                overlayState.update { it.copy(taskPendingPostpone = event.taskWithDetails) }
            }

            DashboardUiEvent.DismissPostpone -> {
                overlayState.update { it.copy(taskPendingPostpone = null) }
            }

            is DashboardUiEvent.ConfirmSnoozeReminder -> snoozeReminder(event.taskId)
            is DashboardUiEvent.ConfirmRescheduleTask -> {
                rescheduleTask(event.taskId, event.newDate, event.newTime)
            }

            is DashboardUiEvent.RequestDelete -> {
                overlayState.update { it.copy(taskPendingDelete = event.taskWithDetails) }
            }

            DashboardUiEvent.DismissDelete -> {
                overlayState.update { it.copy(taskPendingDelete = null) }
            }

            DashboardUiEvent.ConfirmDelete -> {
                val target = overlayState.value.taskPendingDelete ?: return
                deleteTask(target.task.id)
            }

            DashboardUiEvent.Retry -> retryTrigger.update { it + 1 }
        }
    }

    private fun refreshPermissions() {
        clockProvider.refresh()
        val exactGrantedNow = exactAlarmPermissionChecker.canScheduleExactAlarms()
        if (!lastKnownExactAlarmGranted && exactGrantedNow) {
            viewModelScope.launch {
                reminderScheduler.rescheduleAllPending(REASON_EXACT_ALARM_GRANTED)
            }
        }
        lastKnownExactAlarmGranted = exactGrantedNow
        permissionRefreshTrigger.update { it + 1 }
    }

    private fun dismissExactAlarmBanner() {
        val dismissedUntil = clockProvider.nowMillis() + EXACT_ALARM_BANNER_COOLDOWN_MILLIS
        viewModelScope.launch {
            updatePreferencesUseCase.updateExactAlarmBannerDismissedUntil(dismissedUntil)
            permissionRefreshTrigger.update { it + 1 }
        }
    }

    private fun resolvePermissionNotice(
        preferences: UserPreferences,
        pendingCount: Int,
        nowMillis: Long,
    ): DashboardPermissionNotice {
        if (!preferences.notificationsEnabled) return DashboardPermissionNotice.NONE

        val hasNotifications = notificationPermissionChecker.hasPostNotificationsPermission() &&
            notificationPermissionChecker.areNotificationsEnabled()
        if (!hasNotifications && (pendingCount > 0 || preferences.notificationPermissionAskedOnce)) {
            return DashboardPermissionNotice.POST_NOTIFICATIONS
        }

        val canScheduleExact = exactAlarmPermissionChecker.canScheduleExactAlarms()
        val cooldownExpired = nowMillis >= preferences.exactAlarmBannerDismissedUntilMillis
        if (!canScheduleExact && pendingCount > 0 && cooldownExpired) {
            return DashboardPermissionNotice.EXACT_ALARM
        }

        return DashboardPermissionNotice.NONE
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
                            DashboardUiEffect.ShowSnackbar(
                                message = "Tarea completada",
                                undoTaskId = task.id,
                            ),
                        )
                    }

                    is AppResult.Error -> {
                        _effects.send(DashboardUiEffect.ShowSnackbar(result.message))
                    }
                }
            }
        }
    }

    private fun reopenTask(taskId: Long, message: String) {
        viewModelScope.launch {
            when (val result = reopenTaskUseCase(taskId)) {
                is AppResult.Success -> _effects.send(DashboardUiEffect.ShowSnackbar(message))
                is AppResult.Error -> _effects.send(DashboardUiEffect.ShowSnackbar(result.message))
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
                        DashboardUiEffect.ShowSnackbar("Recordatorio pospuesto $snoozeMin min"),
                    )
                }

                is AppResult.Error -> {
                    _effects.send(DashboardUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    private fun rescheduleTask(taskId: Long, newDate: LocalDate, newTime: LocalTime?) {
        overlayState.update { it.copy(taskPendingPostpone = null) }
        viewModelScope.launch {
            when (val result = postponeTaskUseCase(taskId, newDate, newTime)) {
                is AppResult.Success -> {
                    _effects.send(DashboardUiEffect.ShowSnackbar("Fecha reprogramada"))
                }

                is AppResult.Error -> {
                    _effects.send(DashboardUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    private fun deleteTask(taskId: Long) {
        overlayState.update { it.copy(taskPendingDelete = null) }
        viewModelScope.launch {
            when (val result = deleteTaskUseCase(taskId)) {
                is AppResult.Success -> {
                    _effects.send(DashboardUiEffect.ShowSnackbar("Tarea eliminada"))
                }

                is AppResult.Error -> {
                    _effects.send(DashboardUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    companion object {
        val EXACT_ALARM_BANNER_COOLDOWN_MILLIS: Long = TimeUnit.DAYS.toMillis(7L)
        private const val REASON_EXACT_ALARM_GRANTED = "exact_alarm_granted"
    }
}
