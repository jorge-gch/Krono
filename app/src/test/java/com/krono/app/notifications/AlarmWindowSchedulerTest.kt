package com.krono.app.notifications

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.repository.ReminderRepository
import com.krono.app.domain.scheduler.ExactAlarmPermissionChecker
import com.krono.app.notifications.alarm.AlarmWindowScheduler
import com.krono.app.notifications.alarm.ReminderPendingIntentFactory
import com.krono.app.notifications.alarm.ReminderTriggerCalculator
import com.krono.app.testutil.FakeClockProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AlarmWindowSchedulerTest {

    private val zone = ZoneId.of("America/Bogota")
    private val baseInstant = ZonedDateTime.of(2026, 5, 20, 10, 0, 0, 0, zone).toInstant()
    private val nowMillis = baseInstant.toEpochMilli()

    private lateinit var context: Application
    private lateinit var alarmManager: AlarmManager
    private lateinit var reminderRepository: ReminderRepository
    private lateinit var exactPermissionChecker: ExactAlarmPermissionChecker
    private lateinit var pendingIntentFactory: ReminderPendingIntentFactory
    private lateinit var clockProvider: FakeClockProvider
    private lateinit var scheduler: AlarmWindowScheduler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        alarmManager = mockk(relaxed = true)
        reminderRepository = mockk(relaxed = true)
        exactPermissionChecker = mockk(relaxed = true)
        pendingIntentFactory = ReminderPendingIntentFactory(context)
        clockProvider = FakeClockProvider(initialInstant = baseInstant, zone = zone)

        scheduler = AlarmWindowScheduler(
            alarmManager = alarmManager,
            reminderRepository = reminderRepository,
            exactAlarmPermissionChecker = exactPermissionChecker,
            pendingIntentFactory = pendingIntentFactory,
            triggerCalculator = ReminderTriggerCalculator(clockProvider),
            clockProvider = clockProvider,
        )
    }

    @Test
    fun syncWindow_capsAlarmsAt100AndUsesExactAlarmWhenPermitted() = runTest {
        every { exactPermissionChecker.canScheduleExactAlarms() } returns true
        val reminders = (1L..100L).map { idx ->
            sampleReminder(id = idx, taskId = idx, triggerMillis = nowMillis + idx * 60_000L)
        }
        val expectedMaxHorizon = nowMillis + AlarmWindowScheduler.ROLLING_HORIZON_DAYS * 86_400_000L
        coEvery {
            reminderRepository.getUpcomingScheduledReminders(
                limit = AlarmWindowScheduler.MAX_WINDOW_ALARMS,
                maxTriggerEpochMillis = expectedMaxHorizon,
            )
        } returns reminders

        scheduler.syncWindow()

        coVerify(exactly = 1) {
            reminderRepository.getUpcomingScheduledReminders(
                limit = 100,
                maxTriggerEpochMillis = expectedMaxHorizon,
            )
        }
        verify(exactly = 100) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, any(), any())
        }
        verify(exactly = 0) {
            alarmManager.setAndAllowWhileIdle(any(), any(), any())
        }
    }

    @Test
    fun scheduleSingleAlarm_degradesGracefullyWhenExactAlarmDeniedOrThrowsSecurityException() {
        val reminder = sampleReminder(id = 7L, taskId = 70L, triggerMillis = nowMillis + 300_000L)

        // Case 1: Permission explicitly denied -> uses setAndAllowWhileIdle directly
        every { exactPermissionChecker.canScheduleExactAlarms() } returns false
        scheduler.scheduleSingleAlarm(reminder)

        verify(exactly = 0) { alarmManager.setExactAndAllowWhileIdle(any(), any(), any()) }
        verify(exactly = 1) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtEpochMillis, any())
        }

        // Case 2: Permission race causes SecurityException -> catches and falls back safely
        every { exactPermissionChecker.canScheduleExactAlarms() } returns true
        every {
            alarmManager.setExactAndAllowWhileIdle(any(), any(), any())
        } throws SecurityException("Exact alarm revoked concurrently")

        scheduler.scheduleSingleAlarm(reminder.copy(id = 8L))

        verify(exactly = 1) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtEpochMillis, any())
        }
        verify(exactly = 2) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.triggerAtEpochMillis, any())
        }
    }

    @Test
    fun cancelAlarm_matchesExistingPendingIntentWithFlagNoCreateAndCancelsItCleanly() {
        every { exactPermissionChecker.canScheduleExactAlarms() } returns true
        val reminder = sampleReminder(id = 42L, taskId = 420L, triggerMillis = nowMillis + 600_000L)

        scheduler.scheduleSingleAlarm(reminder)
        assertThat(pendingIntentFactory.findExistingAlarmPendingIntent(42L)).isNotNull()

        scheduler.cancelAlarm(42L)

        verify(exactly = 1) { alarmManager.cancel(any<PendingIntent>()) }
        assertThat(pendingIntentFactory.findExistingAlarmPendingIntent(42L)).isNull()
    }

    @Test
    fun syncWindow_cancelsPreviouslyRegisteredAlarmsDisplacedFromWindow() = runTest {
        every { exactPermissionChecker.canScheduleExactAlarms() } returns true
        val initialReminder = sampleReminder(id = 500L, taskId = 50L, triggerMillis = nowMillis + 900_000L)
        val nearerReminder = sampleReminder(id = 501L, taskId = 51L, triggerMillis = nowMillis + 120_000L)

        coEvery {
            reminderRepository.getUpcomingScheduledReminders(any(), any())
        } returnsMany listOf(listOf(initialReminder), listOf(nearerReminder))

        scheduler.syncWindow()
        assertThat(pendingIntentFactory.findExistingAlarmPendingIntent(500L)).isNotNull()

        scheduler.syncWindow()
        assertThat(pendingIntentFactory.findExistingAlarmPendingIntent(500L)).isNull()
        assertThat(pendingIntentFactory.findExistingAlarmPendingIntent(501L)).isNotNull()
    }

    private fun sampleReminder(
        id: Long,
        taskId: Long,
        triggerMillis: Long,
    ): TaskReminder = TaskReminder(
        id = id,
        taskId = taskId,
        kind = ReminderKind.AT_DUE,
        offsetMinutes = 0,
        triggerAtEpochMillis = triggerMillis,
        status = ReminderStatus.SCHEDULED,
        scheduleVersion = 1,
        createdAtMillis = nowMillis,
        updatedAtMillis = nowMillis,
    )
}
