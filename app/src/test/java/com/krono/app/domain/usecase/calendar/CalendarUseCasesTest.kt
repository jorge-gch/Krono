package com.krono.app.domain.usecase.calendar

import com.google.common.truth.Truth.assertThat
import com.krono.app.domain.model.CalendarTaskIndicator
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.repository.TaskRepository
import com.krono.app.testutil.FakeClockProvider
import com.krono.app.testutil.TestDispatcherProvider
import io.mockk.every
import io.mockk.mockk
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

class CalendarUseCasesTest {

    private val gridGenerator = CalendarGridGenerator()

    @Test
    fun calendarGridGenerator_generates42CellsAndRespectsFirstDayOfWeekAndLeapYear() {
        val feb2028 = YearMonth.of(2028, 2) // Leap year: Feb has 29 days, Feb 1 2028 is Tuesday

        val mondayGrid = gridGenerator.generateMonthGrid(feb2028, DayOfWeek.MONDAY)
        assertThat(mondayGrid).hasSize(42)
        assertThat(mondayGrid.first()).isEqualTo(LocalDate.of(2028, 1, 31))
        assertThat(mondayGrid).contains(LocalDate.of(2028, 2, 29))

        val sundayGrid = gridGenerator.generateMonthGrid(feb2028, DayOfWeek.SUNDAY)
        assertThat(sundayGrid).hasSize(42)
        assertThat(sundayGrid.first()).isEqualTo(LocalDate.of(2028, 1, 30))

        val saturdayWeek = gridGenerator.generateWeekDays(LocalDate.of(2026, 5, 20), DayOfWeek.SATURDAY)
        assertThat(saturdayWeek).hasSize(7)
        assertThat(saturdayWeek.first()).isEqualTo(LocalDate.of(2026, 5, 16))
        assertThat(saturdayWeek.last()).isEqualTo(LocalDate.of(2026, 5, 22))

        assertThat(gridGenerator.orderedWeekDays(DayOfWeek.SUNDAY).first()).isEqualTo(DayOfWeek.SUNDAY)
        assertThat(gridGenerator.orderedWeekDays(DayOfWeek.SATURDAY).first()).isEqualTo(DayOfWeek.SATURDAY)
    }

    @Test
    fun observeCalendarMonthUseCase_aggregatesUpToThreeDistinctColorsAndOverdueFlag() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val clock = FakeClockProvider()
        val today = LocalDate.of(2026, 5, 20)
        clock.setLocalDateTime(today, LocalTime.of(12, 0))

        val repo = mockk<TaskRepository>()
        every { repo.observeCalendarTaskIndicators(any(), any()) } returns flowOf(
            listOf(
                CalendarTaskIndicator(today, LocalTime.of(9, 0), null, TaskStatus.PENDING, TaskPriority.URGENT, 0xFF6366F1L),
                CalendarTaskIndicator(today, LocalTime.of(14, 0), null, TaskStatus.PENDING, TaskPriority.HIGH, 0xFF8B5CF6L),
                CalendarTaskIndicator(today, LocalTime.of(16, 0), null, TaskStatus.PENDING, TaskPriority.MEDIUM, 0xFF10B981L),
                CalendarTaskIndicator(today, LocalTime.of(18, 0), null, TaskStatus.COMPLETED, TaskPriority.LOW, 0xFFF59E0BL),
                CalendarTaskIndicator(today.plusDays(1), null, null, TaskStatus.PENDING, TaskPriority.LOW, null),
            ),
        )

        val useCase = ObserveCalendarMonthUseCase(repo, clock, TestDispatcherProvider(dispatcher))
        val map = useCase(today.minusDays(5), today.plusDays(5)).first()

        val todaySummary = map[today]!!
        assertThat(todaySummary.pendingCount).isEqualTo(3)
        assertThat(todaySummary.completedCount).isEqualTo(1)
        assertThat(todaySummary.overdueCount).isEqualTo(1)
        assertThat(todaySummary.hasOverdue).isTrue()
        assertThat(todaySummary.highestPriority).isEqualTo(TaskPriority.URGENT)
        assertThat(todaySummary.categoryColors).containsExactly(0xFF6366F1L, 0xFF8B5CF6L, 0xFF10B981L).inOrder()

        // Uncategorized task still gets a fallback dot color
        val tomorrowSummary = map[today.plusDays(1)]!!
        assertThat(tomorrowSummary.hasOverdue).isFalse()
        assertThat(tomorrowSummary.categoryColors).hasSize(1)
    }
}
