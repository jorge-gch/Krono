package com.krono.app.domain.usecase.settings

import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.domain.model.BackupImportSummary
import com.krono.app.domain.model.BackupPayload
import com.krono.app.domain.model.BackupPreferencesSnapshot
import com.krono.app.domain.repository.BackupRepository
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.testutil.FakeClockProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class SettingsUseCasesTest {

    private lateinit var taskRepository: TaskRepository
    private lateinit var reminderRepository: ReminderRepository
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var backupRepository: BackupRepository
    private lateinit var reminderScheduler: ReminderScheduler
    private lateinit var notificationDispatcher: NotificationDispatcher
    private lateinit var clockProvider: FakeClockProvider

    @Before
    fun setUp() {
        taskRepository = mockk(relaxed = true)
        reminderRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        backupRepository = mockk(relaxed = true)
        reminderScheduler = mockk(relaxed = true)
        notificationDispatcher = mockk(relaxed = true)
        clockProvider = FakeClockProvider()
    }

    @Test
    fun updatePreferencesUseCase_disablingNotificationsCancelsAlarmsAndReschedules() = runTest {
        coEvery { reminderRepository.getActiveReminderIdsAndTaskIds() } returns (listOf(1L, 2L) to listOf(10L))
        val useCase = UpdatePreferencesUseCase(
            settingsRepository,
            reminderRepository,
            reminderScheduler,
            notificationDispatcher,
        )

        useCase.updateNotificationsEnabled(false)

        coVerify { settingsRepository.updateNotificationsEnabled(false) }
        verify { reminderScheduler.cancelAlarms(listOf(1L, 2L)) }
        verify { notificationDispatcher.cancelAllNotifications() }
        coVerify { reminderScheduler.rescheduleAllPending(UpdatePreferencesUseCase.REASON_PREFERENCES_UPDATED) }

        useCase.updateDefaultReminderTime(8, 15)
        coVerify { settingsRepository.updateDefaultReminderTime(8, 15) }
        coVerify(exactly = 2) { reminderScheduler.rescheduleAllPending(UpdatePreferencesUseCase.REASON_PREFERENCES_UPDATED) }
    }

    @Test
    fun exportDataUseCase_updatesLastBackupTimestampOnSuccess() = runTest {
        coEvery { backupRepository.exportToJson("1.0.0") } returns AppResult.Success("{}")
        val useCase = ExportDataUseCase(backupRepository, settingsRepository, clockProvider)

        val result = useCase("1.0.0")

        assertThat(result).isEqualTo(AppResult.Success("{}"))
        coVerify(exactly = 1) { settingsRepository.updateLastBackupEpochMillis(clockProvider.nowMillis()) }
    }

    @Test
    fun importDataUseCase_doesNotCancelAlarmsWhenValidationFails_andReschedulesOnSuccess() = runTest {
        val useCase = ImportDataUseCase(
            backupRepository,
            reminderRepository,
            reminderScheduler,
            notificationDispatcher,
        )

        coEvery { backupRepository.validateBackupJson("bad") } returns AppResult.Error("JSON inválido")
        assertThat(useCase("bad")).isInstanceOf(AppResult.Error::class.java)
        coVerify(exactly = 0) { reminderRepository.getActiveReminderIdsAndTaskIds() }
        verify(exactly = 0) { notificationDispatcher.cancelAllNotifications() }

        val validPayload = BackupPayload(
            appVersion = "1.0.0",
            exportedAtEpochMillis = 1_000L,
            exportZoneId = "UTC",
            preferences = BackupPreferencesSnapshot(),
            categories = emptyList(),
            tasks = emptyList(),
            reminders = emptyList(),
        )
        val summary = BackupImportSummary(categoriesImported = 6, tasksImported = 2, remindersScheduled = 3)
        coEvery { backupRepository.validateBackupJson("good") } returns AppResult.Success(validPayload)
        coEvery { reminderRepository.getActiveReminderIdsAndTaskIds() } returns (listOf(5L) to listOf(1L))
        coEvery { backupRepository.importFromJson("good") } returns AppResult.Success(summary)

        assertThat(useCase("good")).isEqualTo(AppResult.Success(summary))
        coVerifyOrder {
            backupRepository.validateBackupJson("good")
            reminderRepository.getActiveReminderIdsAndTaskIds()
            reminderScheduler.cancelAlarms(listOf(5L))
            notificationDispatcher.cancelAllNotifications()
            backupRepository.importFromJson("good")
            reminderScheduler.rescheduleAllPending(ImportDataUseCase.REASON_BACKUP_IMPORTED)
        }
    }

    @Test
    fun clearAllDataUseCase_cancelsAllAlarmsNotificationsAndWorkBeforeWipingRoom() = runTest {
        coEvery { reminderRepository.getActiveReminderIdsAndTaskIds() } returns (listOf(11L, 12L) to listOf(1L, 2L))
        val useCase = ClearAllDataUseCase(
            taskRepository,
            reminderRepository,
            settingsRepository,
            reminderScheduler,
            notificationDispatcher,
        )

        assertThat(useCase()).isEqualTo(AppResult.Success(Unit))

        coVerifyOrder {
            reminderRepository.getActiveReminderIdsAndTaskIds()
            reminderScheduler.cancelAlarms(listOf(11L, 12L))
            notificationDispatcher.cancelTaskNotifications(listOf(1L, 2L))
            notificationDispatcher.cancelAllNotifications()
            reminderScheduler.cancelAllScheduledWork()
            taskRepository.deleteAllUserDataAndReseed()
            settingsRepository.clearAllPreferences()
        }
    }
}
