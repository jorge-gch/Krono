package com.krono.app.ui.feature.settings

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.krono.app.BuildConfig
import com.krono.app.core.common.AppResult
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.domain.model.BackupImportSummary
import com.krono.app.domain.model.NotificationChannelStatus
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.scheduler.ExactAlarmPermissionChecker
import com.krono.app.domain.scheduler.NotificationChannelInspector
import com.krono.app.domain.scheduler.NotificationPermissionChecker
import com.krono.app.domain.usecase.settings.ClearAllDataUseCase
import com.krono.app.domain.usecase.settings.ExportDataUseCase
import com.krono.app.domain.usecase.settings.ImportDataUseCase
import com.krono.app.domain.usecase.settings.UpdatePreferencesUseCase
import com.krono.app.testutil.FakeClockProvider
import com.krono.app.testutil.TestDispatcherProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var settingsRepository: SettingsRepository
    private lateinit var updatePreferencesUseCase: UpdatePreferencesUseCase
    private lateinit var exportDataUseCase: ExportDataUseCase
    private lateinit var importDataUseCase: ImportDataUseCase
    private lateinit var clearAllDataUseCase: ClearAllDataUseCase
    private lateinit var notificationPermissionChecker: NotificationPermissionChecker
    private lateinit var exactAlarmPermissionChecker: ExactAlarmPermissionChecker
    private lateinit var notificationChannelInspector: NotificationChannelInspector
    private lateinit var clockProvider: FakeClockProvider
    private lateinit var dispatcherProvider: TestDispatcherProvider

    private lateinit var preferencesFlow: MutableStateFlow<UserPreferences>

    private val normalChannel = NotificationChannelStatus(
        channelId = NotificationChannelStatus.CHANNEL_REMINDERS_NORMAL,
        name = "Recordatorios de tareas",
        description = "Avisos anticipados",
        isEnabled = true,
        importance = 4,
        hasSound = true,
        hasVibration = true,
    )

    private val urgentChannel = NotificationChannelStatus(
        channelId = NotificationChannelStatus.CHANNEL_REMINDERS_URGENT,
        name = "Recordatorios urgentes",
        description = "Avisos prioritarios",
        isEnabled = true,
        importance = 4,
        hasSound = true,
        hasVibration = true,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        preferencesFlow = MutableStateFlow(UserPreferences(userDisplayName = "Jorge"))

        settingsRepository = mockk()
        updatePreferencesUseCase = mockk(relaxed = true)
        exportDataUseCase = mockk()
        importDataUseCase = mockk()
        clearAllDataUseCase = mockk()
        notificationPermissionChecker = mockk()
        exactAlarmPermissionChecker = mockk()
        notificationChannelInspector = mockk()
        clockProvider = FakeClockProvider().apply {
            setLocalDateTime(
                LocalDate.of(2026, 12, 11),
                LocalTime.of(14, 30),
                ZoneId.of("UTC"),
            )
        }
        dispatcherProvider = TestDispatcherProvider(testDispatcher)

        every { settingsRepository.preferences } returns preferencesFlow
        every { notificationPermissionChecker.hasPostNotificationsPermission() } returns true
        every { notificationPermissionChecker.areNotificationsEnabled() } returns true
        every { notificationPermissionChecker.isIgnoringBatteryOptimizations() } returns false
        every { exactAlarmPermissionChecker.canScheduleExactAlarms() } returns true
        every { notificationChannelInspector.getChannelStatuses() } returns listOf(normalChannel)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): SettingsViewModel = SettingsViewModel(
        settingsRepository = settingsRepository,
        updatePreferencesUseCase = updatePreferencesUseCase,
        exportDataUseCase = exportDataUseCase,
        importDataUseCase = importDataUseCase,
        clearAllDataUseCase = clearAllDataUseCase,
        notificationPermissionChecker = notificationPermissionChecker,
        exactAlarmPermissionChecker = exactAlarmPermissionChecker,
        notificationChannelInspector = notificationChannelInspector,
        clockProvider = clockProvider,
        dispatcherProvider = dispatcherProvider,
    )

    @Test
    fun `updates theme display name reminder time and first day of week`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.effects.test {
                viewModel.uiState.test {
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().isLoading).isFalse()

                    // Theme mode
                    viewModel.onEvent(SettingsUiEvent.UpdateThemeMode(ThemeMode.DARK))
                    advanceUntilIdle()
                    coVerify(exactly = 1) { updatePreferencesUseCase.updateThemeMode(ThemeMode.DARK) }

                    // Display name via dialog
                    viewModel.onEvent(SettingsUiEvent.OpenEditDisplayName)
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().activeDialog)
                        .isEqualTo(SettingsDialog.EditDisplayName("Jorge"))

                    viewModel.onEvent(SettingsUiEvent.DisplayNameDraftChanged("  Sofía  "))
                    viewModel.onEvent(SettingsUiEvent.SaveDisplayName)
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().activeDialog).isNull()
                    coVerify(exactly = 1) { updatePreferencesUseCase.updateUserDisplayName("Sofía") }

                    // Default reminder time
                    viewModel.onEvent(SettingsUiEvent.OpenDefaultReminderTimePicker)
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().activeDialog)
                        .isEqualTo(SettingsDialog.PickDefaultReminderTime)

                    viewModel.onEvent(SettingsUiEvent.UpdateDefaultReminderTime(8, 15))
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().activeDialog).isNull()
                    coVerify(exactly = 1) { updatePreferencesUseCase.updateDefaultReminderTime(8, 15) }

                    // First day of week
                    viewModel.onEvent(SettingsUiEvent.UpdateFirstDayOfWeek(DayOfWeek.SUNDAY))
                    advanceUntilIdle()
                    coVerify(exactly = 1) {
                        updatePreferencesUseCase.updateFirstDayOfWeek(DayOfWeek.SUNDAY)
                    }

                    cancelAndIgnoreRemainingEvents()
                }

                val nameEffect = awaitItem() as SettingsUiEffect.ShowSnackbar
                assertThat(nameEffect.message).contains("Nombre")
                val timeEffect = awaitItem() as SettingsUiEffect.ShowSnackbar
                assertThat(timeEffect.message).contains("Horario")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `refresh system status updates permissions and notification channels`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.uiState.test {
                advanceUntilIdle()
                val initial = expectMostRecentItem()
                assertThat(initial.systemPermissions.notificationsGranted).isTrue()
                assertThat(initial.systemPermissions.canScheduleExactAlarms).isTrue()
                assertThat(initial.systemPermissions.isIgnoringBatteryOptimizations).isFalse()
                assertThat(initial.channels).containsExactly(normalChannel)

                val mutedNormal = normalChannel.copy(isEnabled = false, hasSound = false)
                every { notificationPermissionChecker.hasPostNotificationsPermission() } returns false
                every { notificationPermissionChecker.isIgnoringBatteryOptimizations() } returns true
                every { exactAlarmPermissionChecker.canScheduleExactAlarms() } returns false
                every { notificationChannelInspector.getChannelStatuses() } returns listOf(
                    mutedNormal,
                    urgentChannel,
                )

                viewModel.onEvent(SettingsUiEvent.RefreshSystemStatus)
                advanceUntilIdle()

                val refreshed = expectMostRecentItem()
                assertThat(refreshed.systemPermissions.notificationsGranted).isFalse()
                assertThat(refreshed.systemPermissions.canScheduleExactAlarms).isFalse()
                assertThat(refreshed.systemPermissions.isIgnoringBatteryOptimizations).isTrue()
                assertThat(refreshed.channels).containsExactly(mutedNormal, urgentChannel).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `export backup requests SAF document and writes exported json`() =
        runTest(testDispatcher) {
            val expectedFilename = DateTimeFormatters.formatBackupFilename(
                instant = clockProvider.now(),
                zoneId = clockProvider.zoneId(),
            )
            coEvery { exportDataUseCase(BuildConfig.VERSION_NAME) } returns AppResult.Success("{\"schemaVersion\":1}")

            val viewModel = createViewModel()
            var writtenJson: String? = null

            viewModel.effects.test {
                viewModel.uiState.test {
                    advanceUntilIdle()

                    viewModel.onEvent(SettingsUiEvent.RequestExportBackup)
                    advanceUntilIdle()

                    viewModel.exportBackup { json ->
                        writtenJson = json
                        AppResult.Success(Unit)
                    }
                    advanceUntilIdle()

                    assertThat(expectMostRecentItem().isBackupInProgress).isFalse()
                    cancelAndIgnoreRemainingEvents()
                }

                val launchEffect = awaitItem() as SettingsUiEffect.LaunchExportDocument
                assertThat(launchEffect.suggestedFilename).isEqualTo(expectedFilename)

                val snackbarEffect = awaitItem() as SettingsUiEffect.ShowSnackbar
                assertThat(snackbarEffect.message).contains("exportada")
                assertThat(writtenJson).isEqualTo("{\"schemaVersion\":1}")
                coVerify(exactly = 1) { exportDataUseCase(BuildConfig.VERSION_NAME) }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `import backup opens confirmation dialog before executing ImportDataUseCase`() =
        runTest(testDispatcher) {
            val rawJson = "{\"schemaVersion\":1,\"tasks\":[]}"
            val summary = BackupImportSummary(
                categoriesImported = 6,
                tasksImported = 4,
                remindersScheduled = 7,
            )
            coEvery { importDataUseCase(rawJson) } returns AppResult.Success(summary)

            val viewModel = createViewModel()

            viewModel.effects.test {
                viewModel.uiState.test {
                    advanceUntilIdle()

                    viewModel.onEvent(SettingsUiEvent.RequestImportBackup)
                    advanceUntilIdle()

                    viewModel.importBackupFromSource { AppResult.Success(rawJson) }
                    advanceUntilIdle()

                    val confirmState = expectMostRecentItem()
                    assertThat(confirmState.activeDialog)
                        .isEqualTo(SettingsDialog.ConfirmImportBackup(rawJson))
                    coVerify(exactly = 0) { importDataUseCase(any()) }

                    // Dismissing cancels import without executing use case
                    viewModel.onEvent(SettingsUiEvent.DismissDialog)
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().activeDialog).isNull()
                    coVerify(exactly = 0) { importDataUseCase(any()) }

                    // Re-prepare and confirm
                    viewModel.onEvent(SettingsUiEvent.PrepareImportBackup(rawJson))
                    advanceUntilIdle()
                    viewModel.onEvent(SettingsUiEvent.ConfirmImportBackup)
                    advanceUntilIdle()

                    val afterConfirm = expectMostRecentItem()
                    assertThat(afterConfirm.activeDialog).isNull()
                    assertThat(afterConfirm.isBackupInProgress).isFalse()
                    coVerify(exactly = 1) { importDataUseCase(rawJson) }
                    cancelAndIgnoreRemainingEvents()
                }

                assertThat(awaitItem()).isEqualTo(SettingsUiEffect.LaunchImportDocument)
                val snackbar = awaitItem() as SettingsUiEffect.ShowSnackbar
                assertThat(snackbar.message).contains("4 tareas")
                assertThat(snackbar.message).contains("6 categorías")
                assertThat(snackbar.message).contains("7 recordatorios")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `clear all data requires confirmation and invokes ClearAllDataUseCase`() =
        runTest(testDispatcher) {
            coEvery { clearAllDataUseCase() } returns AppResult.Success(Unit)

            val viewModel = createViewModel()

            viewModel.effects.test {
                viewModel.uiState.test {
                    advanceUntilIdle()

                    viewModel.onEvent(SettingsUiEvent.RequestClearAllData)
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().activeDialog)
                        .isEqualTo(SettingsDialog.ConfirmClearAllData)
                    coVerify(exactly = 0) { clearAllDataUseCase() }

                    viewModel.onEvent(SettingsUiEvent.DismissDialog)
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().activeDialog).isNull()
                    coVerify(exactly = 0) { clearAllDataUseCase() }

                    viewModel.onEvent(SettingsUiEvent.RequestClearAllData)
                    advanceUntilIdle()
                    viewModel.onEvent(SettingsUiEvent.ConfirmClearAllData)
                    advanceUntilIdle()

                    val finalState = expectMostRecentItem()
                    assertThat(finalState.activeDialog).isNull()
                    assertThat(finalState.isClearingData).isFalse()
                    coVerify(exactly = 1) { clearAllDataUseCase() }
                    cancelAndIgnoreRemainingEvents()
                }

                val snackbar = awaitItem() as SettingsUiEffect.ShowSnackbar
                assertThat(snackbar.message).contains("eliminaron")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `preferences error exposes errorMessage and retry recovers`() =
        runTest(testDispatcher) {
            var shouldFail = true
            every { settingsRepository.preferences } answers {
                if (shouldFail) {
                    flow { throw IllegalStateException("Error leyendo DataStore") }
                } else {
                    preferencesFlow
                }
            }

            val viewModel = createViewModel()
            viewModel.uiState.test {
                advanceUntilIdle()
                val errorState = expectMostRecentItem()
                assertThat(errorState.isLoading).isFalse()
                assertThat(errorState.errorMessage).isEqualTo("Error leyendo DataStore")

                shouldFail = false
                viewModel.onEvent(SettingsUiEvent.Retry)
                advanceUntilIdle()

                val recovered = expectMostRecentItem()
                assertThat(recovered.errorMessage).isNull()
                assertThat(recovered.preferences.userDisplayName).isEqualTo("Jorge")
                cancelAndIgnoreRemainingEvents()
            }
        }
}
