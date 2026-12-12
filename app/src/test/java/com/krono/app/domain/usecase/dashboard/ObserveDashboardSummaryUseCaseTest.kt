package com.krono.app.domain.usecase.dashboard

import com.google.common.truth.Truth.assertThat
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.testutil.FakeClockProvider
import io.mockk.every
import io.mockk.mockk
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ObserveDashboardSummaryUseCaseTest {

    @Test
    fun dashboardSummary_computesCountersDailyProgressAndUpcomingOrder() = runTest {
        val clock = FakeClockProvider()
        val today = LocalDate.of(2026, 5, 20)
        clock.setLocalDateTime(today, LocalTime.of(10, 0))
        val todayCompletedMillis = DateTimeCalculator.toEpochMillis(today, LocalTime.of(8, 30), clock.zoneId())
        val yesterdayCompletedMillis = DateTimeCalculator.toEpochMillis(today.minusDays(1), LocalTime.of(18, 0), clock.zoneId())

        val tasks = listOf(
            TaskWithDetails(
                Task(id = 1L, title = "Vencida", dueDate = today, dueTime = LocalTime.of(9, 0), priority = TaskPriority.HIGH),
                null,
                emptyList(),
            ),
            TaskWithDetails(
                Task(id = 2L, title = "Hoy pendiente", dueDate = today, dueTime = LocalTime.of(15, 0), priority = TaskPriority.MEDIUM),
                null,
                emptyList(),
            ),
            TaskWithDetails(
                Task(id = 3L, title = "Hoy completada", dueDate = today, status = TaskStatus.COMPLETED, completedAtMillis = todayCompletedMillis),
                null,
                emptyList(),
            ),
            TaskWithDetails(
                Task(id = 4L, title = "Extra completada hoy", dueDate = today.plusDays(2), status = TaskStatus.COMPLETED, completedAtMillis = todayCompletedMillis),
                null,
                emptyList(),
            ),
            TaskWithDetails(
                Task(id = 5L, title = "Completada ayer", status = TaskStatus.COMPLETED, completedAtMillis = yesterdayCompletedMillis),
                null,
                emptyList(),
            ),
        )

        val repo = mockk<TaskRepository>()
        every { repo.observeAllTasksWithDetails() } returns flowOf(tasks)

        val summary = ObserveDashboardSummaryUseCase(repo, clock).invoke(upcomingLimit = 5).first()

        assertThat(summary.pendingCount).isEqualTo(2)
        assertThat(summary.overdueCount).isEqualTo(1)
        assertThat(summary.completedTodayCount).isEqualTo(2)
        assertThat(summary.completedTotalCount).isEqualTo(3)
        assertThat(summary.dueTodayTotalCount).isEqualTo(3)
        assertThat(summary.dueTodayCompletedCount).isEqualTo(1)
        assertThat(summary.extraCompletedTodayCount).isEqualTo(1)
        assertThat(summary.dailyProgress).isWithin(0.001f).of(1f / 3f)
        assertThat(summary.upcomingTasks.map { it.task.id }).containsExactly(1L, 2L).inOrder()
    }

    @Test
    fun dashboardSummary_handlesZeroTasksTodayWithoutNaN() = runTest {
        val clock = FakeClockProvider()
        val today = LocalDate.of(2026, 5, 20)
        clock.setLocalDateTime(today, LocalTime.of(10, 0))
        val todayCompletedMillis = DateTimeCalculator.toEpochMillis(today, LocalTime.of(9, 0), clock.zoneId())

        val repo = mockk<TaskRepository>()
        every { repo.observeAllTasksWithDetails() } returns flowOf(emptyList())
        val emptySummary = ObserveDashboardSummaryUseCase(repo, clock).invoke().first()
        assertThat(emptySummary.dailyProgress).isEqualTo(0f)

        // When dueTodayTotal == 0 and completedToday > 0, progress is 1.0f
        every { repo.observeAllTasksWithDetails() } returns flowOf(
            listOf(
                TaskWithDetails(
                    Task(id = 1L, title = "Adelantada", dueDate = today.plusDays(3), status = TaskStatus.COMPLETED, completedAtMillis = todayCompletedMillis),
                    null,
                    emptyList(),
                ),
            ),
        )
        val aheadSummary = ObserveDashboardSummaryUseCase(repo, clock).invoke().first()
        assertThat(aheadSummary.dueTodayTotalCount).isEqualTo(0)
        assertThat(aheadSummary.completedTodayCount).isEqualTo(1)
        assertThat(aheadSummary.dailyProgress).isEqualTo(1f)
    }
}
