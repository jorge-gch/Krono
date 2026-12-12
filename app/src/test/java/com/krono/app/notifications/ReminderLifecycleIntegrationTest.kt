package com.krono.app.notifications

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.core.common.getOrNull
import com.krono.app.data.local.database.KronoDatabase
import com.krono.app.data.local.database.KronoDatabaseCallback
import com.krono.app.data.repository.ReminderRepositoryImpl
import com.krono.app.data.repository.TaskRepositoryImpl
import com.krono.app.domain.model.BackupPreferencesSnapshot
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.scheduler.NotificationDispatcher
import com.krono.app.domain.scheduler.ReminderScheduler
import com.krono.app.domain.usecase.reminder.HandleReminderFiredUseCase
import com.krono.app.domain.usecase.reminder.ReconcileRemindersUseCase
import com.krono.app.domain.usecase.reminder.ReminderFireOutcome
import com.krono.app.domain.usecase.reminder.RescheduleAllRemindersUseCase
import com.krono.app.domain.usecase.reminder.ScheduleTaskRemindersUseCase
import com.krono.app.domain.usecase.reminder.SnoozeReminderUseCase
import com.krono.app.domain.usecase.task.CompleteTaskUseCase
import com.krono.app.domain.usecase.task.DeleteTaskUseCase
import com.krono.app.domain.usecase.task.ReopenTaskUseCase
import com.krono.app.domain.usecase.task.SaveTaskCommand
import com.krono.app.domain.usecase.task.SaveTaskUseCase
import com.krono.app.domain.usecase.task.ValidateTaskUseCase
import com.krono.app.notifications.worker.ReminderReconciliationWorker
import com.krono.app.notifications.worker.RescheduleRemindersWorker
import com.krono.app.testutil.FakeClockProvider
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ReminderLifecycleIntegrationTest {

    private val bogotaZone = ZoneId.of("America/Bogota")
    private val madridZone = ZoneId.of("Europe/Madrid")
    private val initialInstant = ZonedDateTime.of(2026, 5, 20, 14, 0, 0, 0, bogotaZone).toInstant()

    private lateinit var context: Application
    private lateinit var database: KronoDatabase
    private lateinit var taskRepository: TaskRepositoryImpl
    private lateinit var reminderRepository: ReminderRepositoryImpl
    private lateinit var settingsRepository: InMemorySettingsRepository
    private lateinit var fakeScheduler: RecordingReminderScheduler
    private lateinit var fakeDispatcher: RecordingNotificationDispatcher
    private lateinit var clockProvider: FakeClockProvider

    private lateinit var scheduleRemindersUseCase: ScheduleTaskRemindersUseCase
    private lateinit var saveTaskUseCase: SaveTaskUseCase
    private lateinit var completeTaskUseCase: CompleteTaskUseCase
    private lateinit var reopenTaskUseCase: ReopenTaskUseCase
    private lateinit var deleteTaskUseCase: DeleteTaskUseCase
    private lateinit var snoozeReminderUseCase: SnoozeReminderUseCase
    private lateinit var handleReminderFiredUseCase: HandleReminderFiredUseCase
    private lateinit var rescheduleAllRemindersUseCase: RescheduleAllRemindersUseCase
    private lateinit var reconcileRemindersUseCase: ReconcileRemindersUseCase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        clockProvider = FakeClockProvider(initialInstant = initialInstant, zone = bogotaZone)
        database = Room.inMemoryDatabaseBuilder(context, KronoDatabase::class.java)
            .addCallback(KronoDatabaseCallback())
            .allowMainThreadQueries()
            .build()

        taskRepository = TaskRepositoryImpl(
            database = database,
            taskDao = database.taskDao(),
            taskReminderDao = database.taskReminderDao(),
            categoryDao = database.categoryDao(),
            clockProvider = clockProvider,
        )
        reminderRepository = ReminderRepositoryImpl(
            database = database,
            taskReminderDao = database.taskReminderDao(),
        )
        settingsRepository = InMemorySettingsRepository()
        fakeScheduler = RecordingReminderScheduler()
        fakeDispatcher = RecordingNotificationDispatcher()

        scheduleRemindersUseCase = ScheduleTaskRemindersUseCase(
            reminderRepository = reminderRepository,
            settingsRepository = settingsRepository,
            reminderScheduler = fakeScheduler,
            notificationDispatcher = fakeDispatcher,
            clockProvider = clockProvider,
        )
        saveTaskUseCase = SaveTaskUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            settingsRepository = settingsRepository,
            scheduleTaskRemindersUseCase = scheduleRemindersUseCase,
            reminderScheduler = fakeScheduler,
            notificationDispatcher = fakeDispatcher,
            clockProvider = clockProvider,
            validateTaskUseCase = ValidateTaskUseCase(),
        )
        completeTaskUseCase = CompleteTaskUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            reminderScheduler = fakeScheduler,
            notificationDispatcher = fakeDispatcher,
            clockProvider = clockProvider,
        )
        reopenTaskUseCase = ReopenTaskUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            reminderScheduler = fakeScheduler,
            clockProvider = clockProvider,
        )
        deleteTaskUseCase = DeleteTaskUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            reminderScheduler = fakeScheduler,
            notificationDispatcher = fakeDispatcher,
        )
        snoozeReminderUseCase = SnoozeReminderUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            settingsRepository = settingsRepository,
            reminderScheduler = fakeScheduler,
            notificationDispatcher = fakeDispatcher,
            clockProvider = clockProvider,
        )
        handleReminderFiredUseCase = HandleReminderFiredUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            settingsRepository = settingsRepository,
            reminderScheduler = fakeScheduler,
            notificationDispatcher = fakeDispatcher,
            clockProvider = clockProvider,
        )
        rescheduleAllRemindersUseCase = RescheduleAllRemindersUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            settingsRepository = settingsRepository,
            reminderScheduler = fakeScheduler,
            notificationDispatcher = fakeDispatcher,
            clockProvider = clockProvider,
        )
        reconcileRemindersUseCase = ReconcileRemindersUseCase(
            taskRepository = taskRepository,
            reminderRepository = reminderRepository,
            settingsRepository = settingsRepository,
            reminderScheduler = fakeScheduler,
            notificationDispatcher = fakeDispatcher,
            clockProvider = clockProvider,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun fullLifecycle_createFireSnoozeCompleteReopenAndDeleteWithZeroDuplicates() = runTest {
        // 1. Create task due at 15:00 with 15m before, 5m before, and exact due time
        val dueDate = LocalDate.of(2026, 5, 20)
        val dueTime = LocalTime.of(15, 0)
        val taskId = saveTaskUseCase(
            SaveTaskCommand(
                title = "Entregar laboratorio",
                dueDate = dueDate,
                dueTime = dueTime,
                priority = TaskPriority.HIGH,
                beforeOffsetsMinutes = setOf(15, 5),
                includeAtDueReminder = true,
                isPersistentReminder = false,
            ),
        ).getOrNull()!!

        val createdReminders = reminderRepository.getRemindersForTask(taskId)
        assertThat(createdReminders.map { it.kind to it.offsetMinutes }).containsExactly(
            ReminderKind.BEFORE_DUE to 15,
            ReminderKind.BEFORE_DUE to 5,
            ReminderKind.AT_DUE to 0,
            ReminderKind.OVERDUE to 15,
        ).inOrder()
        assertThat(fakeScheduler.syncCalls).isEqualTo(1)

        // 2. Fire BEFORE_DUE(15m) at 14:45 -> fires once; duplicate call with same version is a no-op
        val before15 = createdReminders.first { it.kind == ReminderKind.BEFORE_DUE && it.offsetMinutes == 15 }
        clockProvider.setLocalDateTime(dueDate, LocalTime.of(14, 45), bogotaZone)

        assertThat(handleReminderFiredUseCase(before15.id, before15.scheduleVersion))
            .isEqualTo(ReminderFireOutcome.FIRED_NORMAL)
        assertThat(handleReminderFiredUseCase(before15.id, before15.scheduleVersion))
            .isEqualTo(ReminderFireOutcome.SKIPPED_REMINDER_MISSING_OR_STALE)
        assertThat(fakeDispatcher.shownTaskReminders).hasSize(1)

        // 3. Snooze +10 min at 14:46 -> snoozeUntil = 14:56 -> coalesces BEFORE_DUE(5m at 14:55)
        clockProvider.setLocalDateTime(dueDate, LocalTime.of(14, 46), bogotaZone)
        val snoozeResult = snoozeReminderUseCase(taskId = taskId, reminderId = before15.id)
        assertThat(snoozeResult).isInstanceOf(AppResult.Success::class.java)

        val before5AfterSnooze = reminderRepository.getRemindersForTask(taskId)
            .first { it.kind == ReminderKind.BEFORE_DUE && it.offsetMinutes == 5 }
        assertThat(before5AfterSnooze.status).isEqualTo(ReminderStatus.DISMISSED)
        assertThat(fakeScheduler.cancelledAlarmIds).contains(before5AfterSnooze.id)
        assertThat(fakeDispatcher.cancelledTaskIds).contains(taskId)

        val snoozedTask = taskRepository.getTaskById(taskId)!!
        assertThat(snoozedTask.postponeCount).isEqualTo(1)
        assertThat(snoozedTask.snoozedUntilEpochMillis).isEqualTo(snoozeResult.getOrNull())

        // 4. Complete task at 14:50 -> all active reminders CANCELLED
        clockProvider.setLocalDateTime(dueDate, LocalTime.of(14, 50), bogotaZone)
        assertThat(completeTaskUseCase(taskId)).isEqualTo(AppResult.Success(Unit))
        assertThat(taskRepository.getTaskById(taskId)!!.status).isEqualTo(TaskStatus.COMPLETED)
        val remindersAfterComplete = reminderRepository.getRemindersForTask(taskId)
        assertThat(remindersAfterComplete.none { it.status == ReminderStatus.SCHEDULED }).isTrue()

        // 5. Reopen task at 14:58 -> snoozed (14:56 <= 14:58) stays CANCELLED; AT_DUE (15:00) & OVERDUE (15:15) restore
        clockProvider.setLocalDateTime(dueDate, LocalTime.of(14, 58), bogotaZone)
        assertThat(reopenTaskUseCase(taskId)).isEqualTo(AppResult.Success(Unit))
        val afterReopen = reminderRepository.getRemindersForTask(taskId)
        assertThat(afterReopen.first { it.id == before15.id }.status).isEqualTo(ReminderStatus.CANCELLED)
        assertThat(afterReopen.first { it.kind == ReminderKind.AT_DUE }.status).isEqualTo(ReminderStatus.SCHEDULED)
        assertThat(afterReopen.first { it.kind == ReminderKind.OVERDUE }.status).isEqualTo(ReminderStatus.SCHEDULED)

        // 6. Delete task -> cancels all OS alarms BEFORE Room CASCADE removes rows
        val idsBeforeDelete = afterReopen.map { it.id }
        assertThat(deleteTaskUseCase(taskId)).isEqualTo(AppResult.Success(Unit))
        assertThat(fakeScheduler.cancelledAlarmIds).containsAtLeastElementsIn(idsBeforeDelete)
        assertThat(taskRepository.getTaskById(taskId)).isNull()
        assertThat(reminderRepository.getRemindersForTask(taskId)).isEmpty()
    }

    @Test
    fun rescheduleWorker_recalculatesTimezoneAndReconciliationWorkerCollapsesOverdueBurst() = runTest {
        val dueDate = LocalDate.of(2026, 5, 20)
        val taskId = saveTaskUseCase(
            SaveTaskCommand(
                title = "Llamada internacional",
                dueDate = dueDate,
                dueTime = LocalTime.of(18, 0),
                includeAtDueReminder = true,
            ),
        ).getOrNull()!!

        val beforeTzTrigger = reminderRepository.getRemindersForTask(taskId)
            .first { it.kind == ReminderKind.AT_DUE }.triggerAtEpochMillis

        // Travel from America/Bogota (UTC-5) to Europe/Madrid (UTC+2) and run RescheduleRemindersWorker
        clockProvider.setLocalDateTime(dueDate, LocalTime.of(14, 0), madridZone)
        val workerFactory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker? = when (workerClassName) {
                RescheduleRemindersWorker::class.java.name -> RescheduleRemindersWorker(
                    appContext = appContext,
                    params = workerParameters,
                    rescheduleAllRemindersUseCase = rescheduleAllRemindersUseCase,
                )

                ReminderReconciliationWorker::class.java.name -> ReminderReconciliationWorker(
                    appContext = appContext,
                    params = workerParameters,
                    reconcileRemindersUseCase = reconcileRemindersUseCase,
                )

                else -> null
            }
        }

        val rescheduleWorker = TestListenableWorkerBuilder
            .from(context, RescheduleRemindersWorker::class.java)
            .setWorkerFactory(workerFactory)
            .setInputData(
                workDataOf(
                    RescheduleRemindersWorker.KEY_REASON to RescheduleAllRemindersUseCase.REASON_TIMEZONE_CHANGED,
                ),
            )
            .build()

        assertThat(rescheduleWorker.doWork()).isEqualTo(ListenableWorker.Result.success())

        val afterTzReminder = reminderRepository.getRemindersForTask(taskId)
            .first { it.kind == ReminderKind.AT_DUE }
        assertThat(afterTzReminder.triggerAtEpochMillis).isNotEqualTo(beforeTzTrigger)
        assertThat(
            Instant.ofEpochMilli(afterTzReminder.triggerAtEpochMillis).atZone(madridZone).toLocalTime(),
        ).isEqualTo(LocalTime.of(18, 0))

        // Add 3 more tasks (total 4 tasks) and jump forward past due + overdue grace -> reconcile collapses into summary
        repeat(3) { idx ->
            saveTaskUseCase(
                SaveTaskCommand(
                    title = "Pendiente #$idx",
                    dueDate = dueDate,
                    dueTime = LocalTime.of(18, 0),
                    includeAtDueReminder = true,
                ),
            )
        }
        clockProvider.setLocalDateTime(dueDate, LocalTime.of(20, 0), madridZone)

        val reconcileWorker = TestListenableWorkerBuilder
            .from(context, ReminderReconciliationWorker::class.java)
            .setWorkerFactory(workerFactory)
            .build()

        assertThat(reconcileWorker.doWork()).isEqualTo(ListenableWorker.Result.success())
        assertThat(fakeDispatcher.shownOverdueSummaries).hasSize(1)
        assertThat(fakeDispatcher.shownOverdueSummaries.first()).hasSize(4)
        assertThat(fakeDispatcher.shownTaskReminders).isEmpty()
    }

    private class RecordingReminderScheduler : ReminderScheduler {
        var syncCalls = 0
        val cancelledAlarmIds = mutableListOf<Long>()
        val rescheduleReasons = mutableListOf<String>()

        override suspend fun syncWindow() {
            syncCalls++
        }

        override suspend fun rescheduleAllPending(reason: String) {
            rescheduleReasons += reason
        }

        override fun cancelAlarm(reminderId: Long) {
            cancelledAlarmIds += reminderId
        }

        override fun cancelAlarms(reminderIds: Collection<Long>) {
            cancelledAlarmIds += reminderIds
        }

        override fun cancelAllScheduledWork() = Unit
    }

    private class RecordingNotificationDispatcher : NotificationDispatcher {
        val shownTaskReminders = mutableListOf<Triple<TaskWithDetails, TaskReminder, Boolean>>()
        val shownOverdueSummaries = mutableListOf<List<TaskWithDetails>>()
        val cancelledTaskIds = mutableListOf<Long>()

        override fun showTaskReminder(
            taskWithDetails: TaskWithDetails,
            reminder: TaskReminder,
            isOverdueState: Boolean,
        ) {
            shownTaskReminders += Triple(taskWithDetails, reminder, isOverdueState)
        }

        override fun showOverdueSummary(overdueTasks: List<TaskWithDetails>) {
            shownOverdueSummaries += overdueTasks
        }

        override fun cancelTaskNotification(taskId: Long) {
            cancelledTaskIds += taskId
        }

        override fun cancelTaskNotifications(taskIds: Collection<Long>) {
            cancelledTaskIds += taskIds
        }

        override fun cancelAllNotifications() = Unit
    }

    private class InMemorySettingsRepository(
        initial: UserPreferences = UserPreferences(),
    ) : SettingsRepository {
        private val state = MutableStateFlow(initial)
        override val preferences: Flow<UserPreferences> = state
        override suspend fun getPreferences(): UserPreferences = state.value
        override suspend fun updateUserDisplayName(name: String) { state.value = state.value.copy(userDisplayName = name) }
        override suspend fun updateThemeMode(mode: ThemeMode) { state.value = state.value.copy(themeMode = mode) }
        override suspend fun updateUseDynamicColor(enabled: Boolean) { state.value = state.value.copy(useDynamicColor = enabled) }
        override suspend fun updateNotificationsEnabled(enabled: Boolean) { state.value = state.value.copy(notificationsEnabled = enabled) }
        override suspend fun updateDefaultReminderTime(hour: Int, minute: Int) {
            state.value = state.value.copy(defaultReminderHour = hour, defaultReminderMinute = minute)
        }
        override suspend fun updateDefaultReminderOffsets(offsetsMinutes: List<Int>) {
            state.value = state.value.copy(defaultReminderOffsetsMinutes = offsetsMinutes)
        }
        override suspend fun updateOverdueNotificationsEnabled(enabled: Boolean) {
            state.value = state.value.copy(overdueNotificationsEnabled = enabled)
        }
        override suspend fun updateOverdueGraceMinutes(minutes: Int) {
            state.value = state.value.copy(overdueGraceMinutes = minutes)
        }
        override suspend fun updateDefaultSnoozeMinutes(minutes: Int) {
            state.value = state.value.copy(defaultSnoozeMinutes = minutes)
        }
        override suspend fun updatePersistentRepeatIntervalMinutes(minutes: Int) {
            state.value = state.value.copy(persistentRepeatIntervalMinutes = minutes)
        }
        override suspend fun updatePersistentMaxRepeats(maxRepeats: Int) {
            state.value = state.value.copy(persistentMaxRepeats = maxRepeats)
        }
        override suspend fun updateAutoPersistentForUrgent(enabled: Boolean) {
            state.value = state.value.copy(autoPersistentForUrgent = enabled)
        }
        override suspend fun updateFirstDayOfWeek(dayOfWeek: DayOfWeek) {
            state.value = state.value.copy(firstDayOfWeek = dayOfWeek)
        }
        override suspend fun markNotificationPermissionAsked() {
            state.value = state.value.copy(notificationPermissionAskedOnce = true)
        }
        override suspend fun updateExactAlarmBannerDismissedUntil(untilEpochMillis: Long) {
            state.value = state.value.copy(exactAlarmBannerDismissedUntilMillis = untilEpochMillis)
        }
        override suspend fun updateLastBackupEpochMillis(epochMillis: Long) {
            state.value = state.value.copy(lastBackupEpochMillis = epochMillis)
        }
        override suspend fun applyBackupPreferences(snapshot: BackupPreferencesSnapshot) = Unit
        override suspend fun clearAllPreferences() { state.value = UserPreferences() }
    }
}
