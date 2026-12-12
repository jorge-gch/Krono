package com.krono.app.ui.feature.settings

import androidx.compose.runtime.Immutable
import com.krono.app.domain.model.NotificationChannelStatus
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import java.time.DayOfWeek
import java.time.ZoneId
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class SystemPermissionsStatus(
    val hasPostNotificationsPermission: Boolean = true,
    val areSystemNotificationsEnabled: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
    val isIgnoringBatteryOptimizations: Boolean = false,
) {
    val notificationsGranted: Boolean
        get() = hasPostNotificationsPermission && areSystemNotificationsEnabled
}

sealed interface SettingsDialog {
    data class EditDisplayName(val draftName: String) : SettingsDialog
    data object PickDefaultReminderTime : SettingsDialog
    data object PickOverdueGraceMinutes : SettingsDialog
    data object PickDefaultSnoozeMinutes : SettingsDialog
    data object PickPersistentRepeatInterval : SettingsDialog
    data object PickPersistentMaxRepeats : SettingsDialog
    data class ConfirmImportBackup(val rawJson: String) : SettingsDialog
    data object ConfirmClearAllData : SettingsDialog
}

@Immutable
data class SettingsUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val preferences: UserPreferences = UserPreferences(),
    val systemPermissions: SystemPermissionsStatus = SystemPermissionsStatus(),
    val channels: ImmutableList<NotificationChannelStatus> = persistentListOf(),
    val activeDialog: SettingsDialog? = null,
    val isBackupInProgress: Boolean = false,
    val isClearingData: Boolean = false,
    val zoneId: ZoneId = ZoneId.systemDefault(),
) {
    val isBusy: Boolean
        get() = isBackupInProgress || isClearingData
}

sealed interface SettingsUiEvent {
    data object RefreshSystemStatus : SettingsUiEvent
    data object OpenEditDisplayName : SettingsUiEvent
    data class DisplayNameDraftChanged(val value: String) : SettingsUiEvent
    data object SaveDisplayName : SettingsUiEvent
    data class UpdateThemeMode(val mode: ThemeMode) : SettingsUiEvent
    data class UpdateUseDynamicColor(val enabled: Boolean) : SettingsUiEvent
    data class UpdateNotificationsEnabled(val enabled: Boolean) : SettingsUiEvent
    data object OpenDefaultReminderTimePicker : SettingsUiEvent
    data class UpdateDefaultReminderTime(val hour: Int, val minute: Int) : SettingsUiEvent
    data class ToggleDefaultReminderOffset(val offsetMinutes: Int) : SettingsUiEvent
    data class UpdateOverdueNotificationsEnabled(val enabled: Boolean) : SettingsUiEvent
    data object OpenOverdueGracePicker : SettingsUiEvent
    data class UpdateOverdueGraceMinutes(val minutes: Int) : SettingsUiEvent
    data object OpenSnoozePicker : SettingsUiEvent
    data class UpdateDefaultSnoozeMinutes(val minutes: Int) : SettingsUiEvent
    data object OpenRepeatIntervalPicker : SettingsUiEvent
    data class UpdatePersistentRepeatIntervalMinutes(val minutes: Int) : SettingsUiEvent
    data object OpenMaxRepeatsPicker : SettingsUiEvent
    data class UpdatePersistentMaxRepeats(val maxRepeats: Int) : SettingsUiEvent
    data class UpdateAutoPersistentForUrgent(val enabled: Boolean) : SettingsUiEvent
    data class UpdateFirstDayOfWeek(val dayOfWeek: DayOfWeek) : SettingsUiEvent
    data object RequestExportBackup : SettingsUiEvent
    data object RequestImportBackup : SettingsUiEvent
    data class PrepareImportBackup(val rawJson: String) : SettingsUiEvent
    data object ConfirmImportBackup : SettingsUiEvent
    data object RequestClearAllData : SettingsUiEvent
    data object ConfirmClearAllData : SettingsUiEvent
    data object DismissDialog : SettingsUiEvent
    data object Retry : SettingsUiEvent
}

sealed interface SettingsUiEffect {
    data class ShowSnackbar(val message: String) : SettingsUiEffect
    data class LaunchExportDocument(val suggestedFilename: String) : SettingsUiEffect
    data object LaunchImportDocument : SettingsUiEffect
}
