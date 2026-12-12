package com.krono.app.ui.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.krono.app.BuildConfig
import com.krono.app.core.common.AppResult
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.core.common.DispatcherProvider
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.NotificationChannelStatus
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.scheduler.ExactAlarmPermissionChecker
import com.krono.app.domain.scheduler.NotificationChannelInspector
import com.krono.app.domain.scheduler.NotificationPermissionChecker
import com.krono.app.domain.usecase.settings.ClearAllDataUseCase
import com.krono.app.domain.usecase.settings.ExportDataUseCase
import com.krono.app.domain.usecase.settings.ImportDataUseCase
import com.krono.app.domain.usecase.settings.UpdatePreferencesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val updatePreferencesUseCase: UpdatePreferencesUseCase,
    private val exportDataUseCase: ExportDataUseCase,
    private val importDataUseCase: ImportDataUseCase,
    private val clearAllDataUseCase: ClearAllDataUseCase,
    private val notificationPermissionChecker: NotificationPermissionChecker,
    private val exactAlarmPermissionChecker: ExactAlarmPermissionChecker,
    private val notificationChannelInspector: NotificationChannelInspector,
    private val clockProvider: ClockProvider,
    private val dispatcherProvider: DispatcherProvider,
) : ViewModel() {

    private sealed interface PreferencesLoadState {
        data object Loading : PreferencesLoadState
        data class Content(val preferences: UserPreferences) : PreferencesLoadState
        data class Error(val message: String) : PreferencesLoadState
    }

    private data class SystemSnapshot(
        val permissions: SystemPermissionsStatus = SystemPermissionsStatus(),
        val channels: List<NotificationChannelStatus> = emptyList(),
    )

    private data class OverlayState(
        val activeDialog: SettingsDialog? = null,
        val isBackupInProgress: Boolean = false,
        val isClearingData: Boolean = false,
    ) {
        val isBusy: Boolean
            get() = isBackupInProgress || isClearingData
    }

    private val retryTrigger = MutableStateFlow(0)
    private val systemSnapshot = MutableStateFlow(SystemSnapshot())
    private val overlayState = MutableStateFlow(OverlayState())

    private val _effects = Channel<SettingsUiEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsUiEffect> = _effects.receiveAsFlow()

    private val preferencesLoadFlow: Flow<PreferencesLoadState> = retryTrigger.flatMapLatest {
        settingsRepository.preferences
            .map<UserPreferences, PreferencesLoadState> { PreferencesLoadState.Content(it) }
            .onStart { emit(PreferencesLoadState.Loading) }
            .catch { throwable ->
                emit(
                    PreferencesLoadState.Error(
                        throwable.message?.takeIf { it.isNotBlank() }
                            ?: "No se pudo cargar la configuración.",
                    ),
                )
            }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesLoadFlow,
        systemSnapshot,
        overlayState,
    ) { prefsState, system, overlay ->
        val preferences = (prefsState as? PreferencesLoadState.Content)?.preferences ?: UserPreferences()
        SettingsUiState(
            isLoading = prefsState is PreferencesLoadState.Loading,
            errorMessage = (prefsState as? PreferencesLoadState.Error)?.message,
            preferences = preferences,
            systemPermissions = system.permissions,
            channels = system.channels.toImmutableList(),
            activeDialog = overlay.activeDialog,
            isBackupInProgress = overlay.isBackupInProgress,
            isClearingData = overlay.isClearingData,
            zoneId = clockProvider.zoneId(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(zoneId = clockProvider.zoneId()),
    )

    init {
        refreshSystemStatus()
    }

    fun onEvent(event: SettingsUiEvent) {
        when (event) {
            SettingsUiEvent.RefreshSystemStatus -> refreshSystemStatus()

            SettingsUiEvent.OpenEditDisplayName -> {
                overlayState.update {
                    it.copy(
                        activeDialog = SettingsDialog.EditDisplayName(
                            draftName = uiState.value.preferences.userDisplayName,
                        ),
                    )
                }
            }

            is SettingsUiEvent.DisplayNameDraftChanged -> {
                overlayState.update { current ->
                    val dialog = current.activeDialog as? SettingsDialog.EditDisplayName ?: return@update current
                    current.copy(
                        activeDialog = dialog.copy(
                            draftName = event.value.take(MAX_DISPLAY_NAME_LENGTH),
                        ),
                    )
                }
            }

            SettingsUiEvent.SaveDisplayName -> saveDisplayName()

            is SettingsUiEvent.UpdateThemeMode -> runPreferenceUpdate {
                updatePreferencesUseCase.updateThemeMode(event.mode)
            }

            is SettingsUiEvent.UpdateUseDynamicColor -> runPreferenceUpdate {
                updatePreferencesUseCase.updateUseDynamicColor(event.enabled)
            }

            is SettingsUiEvent.UpdateNotificationsEnabled -> runPreferenceUpdate {
                updatePreferencesUseCase.updateNotificationsEnabled(event.enabled)
            }

            SettingsUiEvent.OpenDefaultReminderTimePicker -> {
                overlayState.update { it.copy(activeDialog = SettingsDialog.PickDefaultReminderTime) }
            }

            is SettingsUiEvent.UpdateDefaultReminderTime -> {
                overlayState.update { it.copy(activeDialog = null) }
                runPreferenceUpdate(successMessage = "Horario habitual actualizado") {
                    updatePreferencesUseCase.updateDefaultReminderTime(event.hour, event.minute)
                }
            }

            is SettingsUiEvent.ToggleDefaultReminderOffset -> toggleDefaultReminderOffset(event.offsetMinutes)

            is SettingsUiEvent.UpdateOverdueNotificationsEnabled -> runPreferenceUpdate {
                updatePreferencesUseCase.updateOverdueNotificationsEnabled(event.enabled)
            }

            SettingsUiEvent.OpenOverdueGracePicker -> {
                overlayState.update { it.copy(activeDialog = SettingsDialog.PickOverdueGraceMinutes) }
            }

            is SettingsUiEvent.UpdateOverdueGraceMinutes -> {
                overlayState.update { it.copy(activeDialog = null) }
                runPreferenceUpdate {
                    updatePreferencesUseCase.updateOverdueGraceMinutes(event.minutes)
                }
            }

            SettingsUiEvent.OpenSnoozePicker -> {
                overlayState.update { it.copy(activeDialog = SettingsDialog.PickDefaultSnoozeMinutes) }
            }

            is SettingsUiEvent.UpdateDefaultSnoozeMinutes -> {
                overlayState.update { it.copy(activeDialog = null) }
                runPreferenceUpdate {
                    updatePreferencesUseCase.updateDefaultSnoozeMinutes(event.minutes)
                }
            }

            SettingsUiEvent.OpenRepeatIntervalPicker -> {
                overlayState.update { it.copy(activeDialog = SettingsDialog.PickPersistentRepeatInterval) }
            }

            is SettingsUiEvent.UpdatePersistentRepeatIntervalMinutes -> {
                overlayState.update { it.copy(activeDialog = null) }
                runPreferenceUpdate {
                    updatePreferencesUseCase.updatePersistentRepeatIntervalMinutes(event.minutes)
                }
            }

            SettingsUiEvent.OpenMaxRepeatsPicker -> {
                overlayState.update { it.copy(activeDialog = SettingsDialog.PickPersistentMaxRepeats) }
            }

            is SettingsUiEvent.UpdatePersistentMaxRepeats -> {
                overlayState.update { it.copy(activeDialog = null) }
                runPreferenceUpdate {
                    updatePreferencesUseCase.updatePersistentMaxRepeats(event.maxRepeats)
                }
            }

            is SettingsUiEvent.UpdateAutoPersistentForUrgent -> runPreferenceUpdate {
                updatePreferencesUseCase.updateAutoPersistentForUrgent(event.enabled)
            }

            is SettingsUiEvent.UpdateFirstDayOfWeek -> runPreferenceUpdate {
                updatePreferencesUseCase.updateFirstDayOfWeek(event.dayOfWeek)
            }

            SettingsUiEvent.RequestExportBackup -> requestExportBackup()

            SettingsUiEvent.RequestImportBackup -> requestImportBackup()

            is SettingsUiEvent.PrepareImportBackup -> {
                overlayState.update {
                    it.copy(activeDialog = SettingsDialog.ConfirmImportBackup(event.rawJson))
                }
            }

            SettingsUiEvent.ConfirmImportBackup -> confirmImportBackup()

            SettingsUiEvent.RequestClearAllData -> {
                if (!overlayState.value.isBusy) {
                    overlayState.update { it.copy(activeDialog = SettingsDialog.ConfirmClearAllData) }
                }
            }

            SettingsUiEvent.ConfirmClearAllData -> confirmClearAllData()

            SettingsUiEvent.DismissDialog -> {
                if (!overlayState.value.isBusy) {
                    overlayState.update { it.copy(activeDialog = null) }
                }
            }

            SettingsUiEvent.Retry -> {
                retryTrigger.update { it + 1 }
                refreshSystemStatus()
            }
        }
    }

    fun exportBackup(
        appVersion: String = BuildConfig.VERSION_NAME,
        writeJson: suspend (String) -> AppResult<Unit>,
    ) {
        if (overlayState.value.isBusy) return
        overlayState.update { it.copy(isBackupInProgress = true) }

        viewModelScope.launch {
            try {
                when (val exportResult = exportDataUseCase(appVersion)) {
                    is AppResult.Error -> {
                        _effects.send(SettingsUiEffect.ShowSnackbar(exportResult.message))
                    }

                    is AppResult.Success -> {
                        val writeResult = withContext(dispatcherProvider.io) {
                            writeJson(exportResult.data)
                        }
                        when (writeResult) {
                            is AppResult.Success -> {
                                _effects.send(
                                    SettingsUiEffect.ShowSnackbar("Copia de seguridad exportada"),
                                )
                            }

                            is AppResult.Error -> {
                                _effects.send(SettingsUiEffect.ShowSnackbar(writeResult.message))
                            }
                        }
                    }
                }
            } finally {
                overlayState.update { it.copy(isBackupInProgress = false) }
            }
        }
    }

    fun importBackupFromSource(readJson: suspend () -> AppResult<String>) {
        if (overlayState.value.isBusy) return
        overlayState.update { it.copy(isBackupInProgress = true) }

        viewModelScope.launch {
            try {
                val readResult = withContext(dispatcherProvider.io) { readJson() }
                when (readResult) {
                    is AppResult.Success -> {
                        overlayState.update {
                            it.copy(
                                isBackupInProgress = false,
                                activeDialog = SettingsDialog.ConfirmImportBackup(readResult.data),
                            )
                        }
                    }

                    is AppResult.Error -> {
                        overlayState.update { it.copy(isBackupInProgress = false) }
                        _effects.send(SettingsUiEffect.ShowSnackbar(readResult.message))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                overlayState.update { it.copy(isBackupInProgress = false) }
                _effects.send(SettingsUiEffect.ShowSnackbar("No se pudo leer el archivo seleccionado."))
            }
        }
    }

    private fun refreshSystemStatus() {
        val permissions = SystemPermissionsStatus(
            hasPostNotificationsPermission = runCatching {
                notificationPermissionChecker.hasPostNotificationsPermission()
            }.getOrDefault(true),
            areSystemNotificationsEnabled = runCatching {
                notificationPermissionChecker.areNotificationsEnabled()
            }.getOrDefault(true),
            canScheduleExactAlarms = runCatching {
                exactAlarmPermissionChecker.canScheduleExactAlarms()
            }.getOrDefault(true),
            isIgnoringBatteryOptimizations = runCatching {
                notificationPermissionChecker.isIgnoringBatteryOptimizations()
            }.getOrDefault(false),
        )
        val channels = runCatching {
            notificationChannelInspector.getChannelStatuses()
        }.getOrDefault(emptyList())

        systemSnapshot.value = SystemSnapshot(
            permissions = permissions,
            channels = channels,
        )
    }

    private fun saveDisplayName() {
        val dialog = overlayState.value.activeDialog as? SettingsDialog.EditDisplayName ?: return
        val sanitized = dialog.draftName.trim()
        overlayState.update { it.copy(activeDialog = null) }
        runPreferenceUpdate(
            successMessage = if (sanitized.isEmpty()) {
                "Nombre eliminado del saludo"
            } else {
                "Nombre actualizado"
            },
        ) {
            updatePreferencesUseCase.updateUserDisplayName(sanitized)
        }
    }

    private fun toggleDefaultReminderOffset(offsetMinutes: Int) {
        val current = uiState.value.preferences.defaultReminderOffsetsMinutes.toMutableSet()
        if (!current.add(offsetMinutes)) {
            current.remove(offsetMinutes)
        }
        val ordered = current.sortedWith(
            compareBy<Int> { it == 0 }.thenByDescending { it },
        )
        runPreferenceUpdate {
            updatePreferencesUseCase.updateDefaultReminderOffsets(ordered)
        }
    }

    private fun requestExportBackup() {
        if (overlayState.value.isBusy) return
        val filename = DateTimeFormatters.formatBackupFilename(
            instant = clockProvider.now(),
            zoneId = clockProvider.zoneId(),
        )
        viewModelScope.launch {
            _effects.send(SettingsUiEffect.LaunchExportDocument(filename))
        }
    }

    private fun requestImportBackup() {
        if (overlayState.value.isBusy) return
        viewModelScope.launch {
            _effects.send(SettingsUiEffect.LaunchImportDocument)
        }
    }

    private fun confirmImportBackup() {
        val dialog = overlayState.value.activeDialog as? SettingsDialog.ConfirmImportBackup ?: return
        if (overlayState.value.isBusy) return
        overlayState.update {
            it.copy(
                activeDialog = null,
                isBackupInProgress = true,
            )
        }

        viewModelScope.launch {
            try {
                when (val result = importDataUseCase(dialog.rawJson)) {
                    is AppResult.Success -> {
                        val summary = result.data
                        _effects.send(
                            SettingsUiEffect.ShowSnackbar(
                                "Respaldo importado: ${summary.tasksImported} tareas, " +
                                    "${summary.categoriesImported} categorías y " +
                                    "${summary.remindersScheduled} recordatorios",
                            ),
                        )
                    }

                    is AppResult.Error -> {
                        _effects.send(SettingsUiEffect.ShowSnackbar(result.message))
                    }
                }
            } finally {
                overlayState.update { it.copy(isBackupInProgress = false) }
            }
        }
    }

    private fun confirmClearAllData() {
        if (overlayState.value.isBusy) return
        overlayState.update {
            it.copy(
                activeDialog = null,
                isClearingData = true,
            )
        }

        viewModelScope.launch {
            try {
                when (val result = clearAllDataUseCase()) {
                    is AppResult.Success -> {
                        refreshSystemStatus()
                        _effects.send(
                            SettingsUiEffect.ShowSnackbar("Se eliminaron todos los datos locales"),
                        )
                    }

                    is AppResult.Error -> {
                        _effects.send(SettingsUiEffect.ShowSnackbar(result.message))
                    }
                }
            } finally {
                overlayState.update { it.copy(isClearingData = false) }
            }
        }
    }

    private fun runPreferenceUpdate(
        successMessage: String? = null,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                block()
                if (successMessage != null) {
                    _effects.send(SettingsUiEffect.ShowSnackbar(successMessage))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _effects.send(
                    SettingsUiEffect.ShowSnackbar(
                        e.message?.takeIf { it.isNotBlank() }
                            ?: "No se pudo guardar el ajuste.",
                    ),
                )
            }
        }
    }

    companion object {
        const val MAX_DISPLAY_NAME_LENGTH = 40
    }
}
