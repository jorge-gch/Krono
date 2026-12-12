package com.krono.app.ui.feature.statistics

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.krono.app.domain.model.CategoryActivityStat
import com.krono.app.domain.model.DailyCompletionPoint
import com.krono.app.domain.model.StatisticsPeriod
import com.krono.app.domain.model.StatisticsSnapshot
import com.krono.app.domain.model.WeeklyCompletionPoint
import com.krono.app.domain.usecase.statistics.ObserveStatisticsUseCase
import com.krono.app.testutil.FakeClockProvider
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StatisticsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var observeStatisticsUseCase: ObserveStatisticsUseCase
    private lateinit var clockProvider: FakeClockProvider

    private val today = LocalDate.of(2026, 12, 11) // Friday
    private val currentWeekStart = LocalDate.of(2026, 12, 7) // Monday
    private val currentWeekEnd = LocalDate.of(2026, 12, 13) // Sunday

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        observeStatisticsUseCase = mockk()
        clockProvider = FakeClockProvider().apply {
            setLocalDateTime(today, LocalTime.of(10, 0), ZoneId.of("UTC"))
        }

        every {
            observeStatisticsUseCase(any(), any())
        } answers {
            val period = firstArg<StatisticsPeriod>()
            val anchor = secondArg<LocalDate?>() ?: today
            flowOf(buildSampleSnapshot(period = period, anchorDate = anchor))
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): StatisticsViewModel = StatisticsViewModel(
        observeStatisticsUseCase = observeStatisticsUseCase,
        clockProvider = clockProvider,
    )

    @Test
    fun `switching period between week and 30 days updates snapshot and resets anchor`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.uiState.test {
                advanceUntilIdle()
                val initial = expectMostRecentItem()
                assertThat(initial.isLoading).isFalse()
                assertThat(initial.selectedPeriod).isEqualTo(StatisticsPeriod.WEEK)
                assertThat(initial.isCurrentPeriod).isTrue()
                assertThat(initial.canGoNext).isFalse()
                assertThat(initial.completionPercentLabel).isEqualTo("75%")

                viewModel.onEvent(StatisticsUiEvent.PreviousPeriod)
                advanceUntilIdle()
                val previousWeek = expectMostRecentItem()
                assertThat(previousWeek.anchorDate).isEqualTo(today.minusWeeks(1))
                assertThat(previousWeek.canGoNext).isTrue()

                viewModel.onEvent(StatisticsUiEvent.SelectPeriod(StatisticsPeriod.MONTH_30_DAYS))
                advanceUntilIdle()
                val monthState = expectMostRecentItem()
                assertThat(monthState.selectedPeriod).isEqualTo(StatisticsPeriod.MONTH_30_DAYS)
                assertThat(monthState.anchorDate).isNull()
                assertThat(monthState.isCurrentPeriod).isTrue()
                assertThat(monthState.canGoNext).isFalse()
                assertThat(monthState.snapshot?.dailyCompletions).hasSize(30)

                verify { observeStatisticsUseCase(StatisticsPeriod.WEEK, null) }
                verify { observeStatisticsUseCase(StatisticsPeriod.WEEK, today.minusWeeks(1)) }
                verify { observeStatisticsUseCase(StatisticsPeriod.MONTH_30_DAYS, null) }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `date navigation moves backwards and forwards without exceeding current period`() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()

            viewModel.uiState.test {
                advanceUntilIdle()

                // Already at current week: NextPeriod must be a no-op
                viewModel.onEvent(StatisticsUiEvent.NextPeriod)
                advanceUntilIdle()
                val stillCurrent = expectMostRecentItem()
                assertThat(stillCurrent.anchorDate).isNull()
                assertThat(stillCurrent.canGoNext).isFalse()

                // Move back 2 weeks
                viewModel.onEvent(StatisticsUiEvent.PreviousPeriod)
                advanceUntilIdle()
                viewModel.onEvent(StatisticsUiEvent.PreviousPeriod)
                advanceUntilIdle()
                val twoWeeksAgo = expectMostRecentItem()
                assertThat(twoWeeksAgo.anchorDate).isEqualTo(today.minusWeeks(2))
                assertThat(twoWeeksAgo.canGoNext).isTrue()
                assertThat(twoWeeksAgo.isCurrentPeriod).isFalse()

                // Move forward 1 week -> 1 week ago
                viewModel.onEvent(StatisticsUiEvent.NextPeriod)
                advanceUntilIdle()
                val oneWeekAgo = expectMostRecentItem()
                assertThat(oneWeekAgo.anchorDate).isEqualTo(today.minusWeeks(1))
                assertThat(oneWeekAgo.canGoNext).isTrue()

                // Move forward 1 week -> returns cleanly to current week (anchor = null)
                viewModel.onEvent(StatisticsUiEvent.NextPeriod)
                advanceUntilIdle()
                val backToCurrent = expectMostRecentItem()
                assertThat(backToCurrent.anchorDate).isNull()
                assertThat(backToCurrent.canGoNext).isFalse()
                assertThat(backToCurrent.isCurrentPeriod).isTrue()

                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `empty dataset exposes isEmpty true and null completionRate with dash label`() =
        runTest(testDispatcher) {
            every { observeStatisticsUseCase(any(), any()) } returns flowOf(
                StatisticsSnapshot(
                    period = StatisticsPeriod.WEEK,
                    periodStart = currentWeekStart,
                    periodEnd = currentWeekEnd,
                    completedInPeriod = 0,
                    pendingDueInPeriod = 0,
                    overdueCount = 0,
                    totalPendingCount = 0,
                    totalCompletedCount = 0,
                    completionRate = null,
                    averageCompletedPerDay = 0f,
                    currentStreakDays = 0,
                    dailyCompletions = (0L..6L).map { DailyCompletionPoint(currentWeekStart.plusDays(it), 0) },
                    weeklyCompletions = (5L downTo 0L).map { WeeklyCompletionPoint(currentWeekStart.minusWeeks(it), 0) },
                    categoryStats = emptyList(),
                ),
            )

            val viewModel = createViewModel()
            viewModel.uiState.test {
                advanceUntilIdle()
                val state = expectMostRecentItem()

                assertThat(state.isLoading).isFalse()
                assertThat(state.isEmpty).isTrue()
                assertThat(state.completionRate).isNull()
                assertThat(state.completionPercentLabel).isEqualTo("—")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `zero activity in period with existing tasks keeps content visible and null rate`() =
        runTest(testDispatcher) {
            every { observeStatisticsUseCase(any(), any()) } returns flowOf(
                StatisticsSnapshot(
                    period = StatisticsPeriod.WEEK,
                    periodStart = currentWeekStart,
                    periodEnd = currentWeekEnd,
                    completedInPeriod = 0,
                    pendingDueInPeriod = 0,
                    overdueCount = 0,
                    totalPendingCount = 2,
                    totalCompletedCount = 1,
                    completionRate = null,
                    averageCompletedPerDay = 0f,
                    currentStreakDays = 0,
                    dailyCompletions = (0L..6L).map { DailyCompletionPoint(currentWeekStart.plusDays(it), 0) },
                    weeklyCompletions = (5L downTo 0L).map { WeeklyCompletionPoint(currentWeekStart.minusWeeks(it), 0) },
                    categoryStats = emptyList(),
                ),
            )

            val viewModel = createViewModel()
            viewModel.uiState.test {
                advanceUntilIdle()
                val state = expectMostRecentItem()

                assertThat(state.isEmpty).isFalse()
                assertThat(state.completionRate).isNull()
                assertThat(state.completionPercentLabel).isEqualTo("—")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `chart point selection toggles selected index`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            advanceUntilIdle()

            viewModel.onEvent(StatisticsUiEvent.SelectDayPoint(2))
            advanceUntilIdle()
            assertThat(expectMostRecentItem().selectedDayIndex).isEqualTo(2)

            viewModel.onEvent(StatisticsUiEvent.SelectDayPoint(2))
            advanceUntilIdle()
            assertThat(expectMostRecentItem().selectedDayIndex).isNull()

            viewModel.onEvent(StatisticsUiEvent.SelectWeekPoint(4))
            advanceUntilIdle()
            assertThat(expectMostRecentItem().selectedWeekIndex).isEqualTo(4)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `error flow surfaces errorMessage and retry recovers`() = runTest(testDispatcher) {
        var shouldFail = true
        every { observeStatisticsUseCase(any(), any()) } answers {
            if (shouldFail) {
                flow { throw IllegalStateException("Fallo calculando estadísticas") }
            } else {
                flowOf(buildSampleSnapshot(StatisticsPeriod.WEEK, today))
            }
        }

        val viewModel = createViewModel()
        viewModel.uiState.test {
            advanceUntilIdle()
            val errorState = expectMostRecentItem()
            assertThat(errorState.isLoading).isFalse()
            assertThat(errorState.errorMessage).isEqualTo("Fallo calculando estadísticas")
            assertThat(errorState.snapshot).isNull()

            shouldFail = false
            viewModel.onEvent(StatisticsUiEvent.Retry)
            advanceUntilIdle()

            val recovered = expectMostRecentItem()
            assertThat(recovered.errorMessage).isNull()
            assertThat(recovered.snapshot).isNotNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun buildSampleSnapshot(
        period: StatisticsPeriod,
        anchorDate: LocalDate,
    ): StatisticsSnapshot {
        val (start, end) = when (period) {
            StatisticsPeriod.WEEK -> {
                val weekStart = anchorDate.minusDays(((anchorDate.dayOfWeek.value - 1).toLong()))
                weekStart to weekStart.plusDays(6)
            }

            StatisticsPeriod.MONTH_30_DAYS -> {
                anchorDate.minusDays(29) to anchorDate
            }
        }
        val daily = generateSequence(start) { d ->
            val next = d.plusDays(1)
            if (next.isAfter(end)) null else next
        }.mapIndexed { idx, date ->
            DailyCompletionPoint(date = date, completedCount = if (idx % 2 == 0) 2 else 1)
        }.toList()

        return StatisticsSnapshot(
            period = period,
            periodStart = start,
            periodEnd = end,
            completedInPeriod = 6,
            pendingDueInPeriod = 2,
            overdueCount = 1,
            totalPendingCount = 3,
            totalCompletedCount = 12,
            completionRate = 0.75f,
            averageCompletedPerDay = 6f / daily.size,
            currentStreakDays = 3,
            dailyCompletions = daily,
            weeklyCompletions = (5L downTo 0L).map {
                WeeklyCompletionPoint(start.minusWeeks(it), 4)
            },
            categoryStats = listOf(
                CategoryActivityStat(
                    categoryId = 1L,
                    categoryName = "Trabajo",
                    colorHex = 0xFF0284C7L,
                    iconName = "work",
                    totalCount = 10,
                    completedCount = 8,
                    pendingCount = 2,
                    shareOfActivity = 0.67f,
                ),
            ),
        )
    }
}
