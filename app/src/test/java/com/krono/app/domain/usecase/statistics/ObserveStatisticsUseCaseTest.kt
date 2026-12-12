package com.krono.app.domain.usecase.statistics

import com.google.common.truth.Truth.assertThat
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.StatisticsPeriod
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.testutil.FakeClockProvider
import com.krono.app.testutil.TestDispatcherProvider
import io.mockk.every
import io.mockk.mockk
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ObserveStatisticsUseCaseTest {

    @Test
    fun emptyDataset_returnsNullCompletionRateAndZeroTotals() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val clock = FakeClockProvider()
        val taskRepo = mockk<TaskRepository>()
        val settingsRepo = mockk<SettingsRepository>()
        every { taskRepo.observeAllTasksWithDetails() } returns flowOf(emptyList())
        every { settingsRepo.preferences } returns flowOf(UserPreferences())

        val snapshot = ObserveStatisticsUseCase(
            taskRepo,
            settingsRepo,
            clock,
            TestDispatcherProvider(dispatcher),
        ).invoke(StatisticsPeriod.WEEK).first()

        assertThat(snapshot.completionRate).isNull()
        assertThat(snapshot.completedInPeriod).isEqualTo(0)
        assertThat(snapshot.pendingDueInPeriod).isEqualTo(0)
        assertThat(snapshot.currentStreakDays).isEqualTo(0)
        assertThat(snapshot.dailyCompletions).hasSize(7)
        assertThat(snapshot.weeklyCompletions).hasSize(ObserveStatisticsUseCase.WEEKLY_HISTORY_COUNT)
        assertThat(snapshot.categoryStats).isEmpty()
    }

    @Test
    fun weeklyAndDstTransition_computesExact100PercentStreakAndCategoryRanking() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val newYork = ZoneId.of("America/New_York")
        val clock = FakeClockProvider()
        // Week containing DST spring-forward (2026-03-08 is Sunday in America/New_York -> 167h week)
        val anchor = LocalDate.of(2026, 3, 10) // Tuesday
        clock.setLocalDateTime(anchor, LocalTime.of(12, 0), newYork)

        val work = Category(id = 1L, name = "Trabajo", colorHex = 0xFF0284C7L)
        val health = Category(id = 2L, name = "Salud", colorHex = 0xFF10B981L)

        val completedSun = DateTimeCalculator.toEpochMillis(LocalDate.of(2026, 3, 8), LocalTime.of(9, 0), newYork)
        val completedMon = DateTimeCalculator.toEpochMillis(LocalDate.of(2026, 3, 9), LocalTime.of(10, 0), newYork)
        val completedTue = DateTimeCalculator.toEpochMillis(LocalDate.of(2026, 3, 10), LocalTime.of(11, 0), newYork)

        val tasks = listOf(
            TaskWithDetails(Task(id = 1L, title = "T1", categoryId = 1L, status = TaskStatus.COMPLETED, completedAtMillis = completedSun), work, emptyList()),
            TaskWithDetails(Task(id = 2L, title = "T2", categoryId = 1L, status = TaskStatus.COMPLETED, completedAtMillis = completedMon), work, emptyList()),
            TaskWithDetails(Task(id = 3L, title = "T3", categoryId = 2L, status = TaskStatus.COMPLETED, completedAtMillis = completedTue), health, emptyList()),
        )

        val taskRepo = mockk<TaskRepository>()
        val settingsRepo = mockk<SettingsRepository>()
        every { taskRepo.observeAllTasksWithDetails() } returns flowOf(tasks)
        every { settingsRepo.preferences } returns flowOf(UserPreferences(firstDayOfWeek = DayOfWeek.SUNDAY))

        val snapshot = ObserveStatisticsUseCase(
            taskRepo,
            settingsRepo,
            clock,
            TestDispatcherProvider(dispatcher),
        ).invoke(StatisticsPeriod.WEEK).first()

        assertThat(snapshot.periodStart).isEqualTo(LocalDate.of(2026, 3, 8))
        assertThat(snapshot.periodEnd).isEqualTo(LocalDate.of(2026, 3, 14))
        assertThat(snapshot.completedInPeriod).isEqualTo(3)
        assertThat(snapshot.pendingDueInPeriod).isEqualTo(0)
        assertThat(snapshot.completionRate).isEqualTo(1f)
        assertThat(snapshot.currentStreakDays).isEqualTo(3)
        assertThat(snapshot.categoryStats.map { it.categoryName }).containsExactly("Trabajo", "Salud").inOrder()
        assertThat(snapshot.categoryStats[0].totalCount).isEqualTo(2)
        assertThat(snapshot.categoryStats[0].shareOfActivity).isWithin(0.001f).of(2f / 3f)
    }
}
