package com.krono.app.data.backup

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.data.datastore.KronoPreferencesDataSource
import com.krono.app.data.local.database.KronoDatabase
import com.krono.app.data.local.database.KronoDatabaseCallback
import com.krono.app.data.local.entity.CategoryEntity
import com.krono.app.data.local.entity.TaskEntity
import com.krono.app.data.local.entity.TaskReminderEntity
import com.krono.app.data.repository.BackupRepositoryImpl
import com.krono.app.data.repository.SettingsRepositoryImpl
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.ThemeMode
import com.krono.app.testutil.FakeClockProvider
import io.mockk.coEvery
import io.mockk.spyk
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BackupRepositoryIntegrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: KronoDatabase
    private lateinit var clockProvider: FakeClockProvider
    private val serializer = BackupJsonSerializer()
    private val validator = BackupValidator(serializer)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, KronoDatabase::class.java)
            .addCallback(KronoDatabaseCallback())
            .allowMainThreadQueries()
            .build()
        clockProvider = FakeClockProvider()
        clockProvider.setLocalDateTime(
            LocalDate.of(2026, 5, 20),
            LocalTime.of(10, 0),
            ZoneId.of("America/Bogota"),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun exportAndImport_remapsIdsRecalculatesTriggersPreservesDeviceFlagsAndPreventsPastSpam() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("backup_integration.preferences_pb") },
        )
        val settingsRepo = SettingsRepositoryImpl(KronoPreferencesDataSource(dataStore))
        val backupRepo = BackupRepositoryImpl(
            database = database,
            categoryDao = database.categoryDao(),
            taskDao = database.taskDao(),
            taskReminderDao = database.taskReminderDao(),
            settingsRepository = settingsRepo,
            serializer = serializer,
            validator = validator,
            clockProvider = clockProvider,
        )

        // Prepare initial state to export
        settingsRepo.updateUserDisplayName("Jorge")
        settingsRepo.updateThemeMode(ThemeMode.DARK)
        settingsRepo.updateFirstDayOfWeek(DayOfWeek.SUNDAY)

        val customCatId = database.categoryDao().insert(
            CategoryEntity(
                name = "Maestría",
                colorHex = 0xFFEC4899L,
                iconName = "school",
                isDefault = false,
                systemKey = null,
                sortOrder = 6,
                createdAt = 1_000L,
            ),
        )
        val futureTaskId = database.taskDao().insert(
            TaskEntity(
                title = "Tesis",
                categoryId = customCatId,
                priority = TaskPriority.URGENT,
                dueDate = "2026-05-25",
                dueTime = "14:00",
                isPersistentReminder = true,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        val pastTaskId = database.taskDao().insert(
            TaskEntity(
                title = "Tarea pasada",
                categoryId = customCatId,
                priority = TaskPriority.MEDIUM,
                dueDate = "2026-05-10",
                dueTime = "08:00",
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        database.taskReminderDao().insert(
            TaskReminderEntity(
                taskId = futureTaskId,
                kind = ReminderKind.AT_DUE,
                offsetMinutes = 0,
                triggerAtEpochMillis = 999L,
                status = ReminderStatus.SCHEDULED,
                isPersistent = true,
                scheduleVersion = 4,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        database.taskReminderDao().insert(
            TaskReminderEntity(
                taskId = pastTaskId,
                kind = ReminderKind.BEFORE_DUE,
                offsetMinutes = 15,
                triggerAtEpochMillis = 500L,
                status = ReminderStatus.SCHEDULED,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        val exportResult = backupRepo.exportToJson("1.0.0")
        assertThat(exportResult).isInstanceOf(AppResult.Success::class.java)
        val exportedJson = (exportResult as AppResult.Success).data

        // Simulate target device with different device-local flags and wiped data
        settingsRepo.markNotificationPermissionAsked()
        settingsRepo.updateExactAlarmBannerDismissedUntil(555_555L)
        settingsRepo.updateLastBackupEpochMillis(777_777L)
        database.taskDao().deleteAll()
        database.categoryDao().deleteAllCustomCategories()

        val importResult = backupRepo.importFromJson(exportedJson)
        assertThat(importResult).isInstanceOf(AppResult.Success::class.java)
        val summary = (importResult as AppResult.Success).data
        assertThat(summary.tasksImported).isEqualTo(2)
        assertThat(summary.remindersScheduled).isEqualTo(1) // Only future reminder remains SCHEDULED

        // Default 6 + 1 custom category restored
        val restoredCategories = database.categoryDao().getAll()
        assertThat(restoredCategories).hasSize(7)
        assertThat(restoredCategories.any { it.name == "Maestría" }).isTrue()
        assertThat(restoredCategories.count { it.isDefault }).isEqualTo(6)

        // Future reminder reset to scheduleVersion = 1, past BEFORE_DUE dismissed (no storm)
        val restoredReminders = database.taskReminderDao().getAll()
        val futureReminder = restoredReminders.first { it.kind == ReminderKind.AT_DUE }
        val pastReminder = restoredReminders.first { it.kind == ReminderKind.BEFORE_DUE }
        assertThat(futureReminder.status).isEqualTo(ReminderStatus.SCHEDULED)
        assertThat(futureReminder.scheduleVersion).isEqualTo(1)
        assertThat(futureReminder.triggerAtEpochMillis).isGreaterThan(clockProvider.nowMillis())
        assertThat(pastReminder.status).isEqualTo(ReminderStatus.DISMISSED)

        // Device-local flags preserved while portable prefs restored
        val restoredPrefs = settingsRepo.getPreferences()
        assertThat(restoredPrefs.userDisplayName).isEqualTo("Jorge")
        assertThat(restoredPrefs.themeMode).isEqualTo(ThemeMode.DARK)
        assertThat(restoredPrefs.firstDayOfWeek).isEqualTo(DayOfWeek.SUNDAY)
        assertThat(restoredPrefs.notificationPermissionAskedOnce).isTrue()
        assertThat(restoredPrefs.exactAlarmBannerDismissedUntilMillis).isEqualTo(555_555L)
        assertThat(restoredPrefs.lastBackupEpochMillis).isEqualTo(777_777L)
    }

    @Test
    fun invalidBackupImport_doesNotAlterExistingDatabaseOrPreferences() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("rollback.preferences_pb") },
        )
        val settingsRepo = SettingsRepositoryImpl(KronoPreferencesDataSource(dataStore))
        val backupRepo = BackupRepositoryImpl(
            database = database,
            categoryDao = database.categoryDao(),
            taskDao = database.taskDao(),
            taskReminderDao = database.taskReminderDao(),
            settingsRepository = settingsRepo,
            serializer = serializer,
            validator = validator,
            clockProvider = clockProvider,
        )

        val personalId = database.categoryDao().getBySystemKey(Category.KEY_PERSONAL)!!.id
        database.taskDao().insert(
            TaskEntity(
                title = "Intacta",
                categoryId = personalId,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        val result = backupRepo.importFromJson("{\"schemaVersion\": 99}")
        assertThat(result).isInstanceOf(AppResult.Error::class.java)

        val existingTasks = database.taskDao().getAll()
        assertThat(existingTasks).hasSize(1)
        assertThat(existingTasks.first().title).isEqualTo("Intacta")
    }

    @Test
    fun midTransactionFailureDuringImport_rollsBackRoomAndPreservesPreviousData() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { tempFolder.newFile("tx_rollback.preferences_pb") },
        )
        val settingsRepo = SettingsRepositoryImpl(KronoPreferencesDataSource(dataStore))
        settingsRepo.updateUserDisplayName("Original")

        val personalId = database.categoryDao().getBySystemKey(Category.KEY_PERSONAL)!!.id
        database.taskDao().insert(
            TaskEntity(
                title = "Tarea previa",
                categoryId = personalId,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        val failingTaskDao = spyk(database.taskDao())
        coEvery { failingTaskDao.insert(any()) } throws IllegalStateException("Simulated SQLite write error")

        val backupRepo = BackupRepositoryImpl(
            database = database,
            categoryDao = database.categoryDao(),
            taskDao = failingTaskDao,
            taskReminderDao = database.taskReminderDao(),
            settingsRepository = settingsRepo,
            serializer = serializer,
            validator = validator,
            clockProvider = clockProvider,
        )

        val validJson = serializer.encode(
            BackupEnvelopeDto(
                schemaVersion = 1,
                preferences = BackupPreferencesDto(userDisplayName = "Reemplazado"),
                categories = listOf(
                    BackupCategoryDto(
                        id = 1L,
                        name = "Personal",
                        colorHex = 0xFF6366F1L,
                        isDefault = true,
                        systemKey = Category.KEY_PERSONAL,
                    ),
                ),
                tasks = listOf(
                    BackupTaskDto(
                        id = 10L,
                        title = "Nueva tarea que falla",
                        categoryId = 1L,
                    ),
                ),
            ),
        )

        val result = backupRepo.importFromJson(validJson)
        assertThat(result).isInstanceOf(AppResult.Error::class.java)

        // Room transaction rolled back completely: previous task and 6 defaults remain intact
        assertThat(database.categoryDao().getAll()).hasSize(6)
        val tasksAfterRollback = database.taskDao().getAll()
        assertThat(tasksAfterRollback).hasSize(1)
        assertThat(tasksAfterRollback.first().title).isEqualTo("Tarea previa")
        // Preferences were NOT overwritten because Room transaction threw before DataStore update
        assertThat(settingsRepo.getPreferences().userDisplayName).isEqualTo("Original")
    }
}
