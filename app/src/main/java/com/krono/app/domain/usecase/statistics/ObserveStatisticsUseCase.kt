package com.krono.app.domain.usecase.statistics

import com.krono.app.core.common.DispatcherProvider
import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.CategoryActivityStat
import com.krono.app.domain.model.DailyCompletionPoint
import com.krono.app.domain.model.StatisticsPeriod
import com.krono.app.domain.model.StatisticsSnapshot
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.WeeklyCompletionPoint
import com.krono.app.domain.repository.SettingsRepository
import com.krono.app.domain.repository.TaskRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

class ObserveStatisticsUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val settingsRepository: SettingsRepository,
    private val clockProvider: ClockProvider,
    private val dispatcherProvider: DispatcherProvider,
) {

    operator fun invoke(
        period: StatisticsPeriod,
        anchorDate: LocalDate? = null,
    ): Flow<StatisticsSnapshot> = combine(
        taskRepository.observeAllTasksWithDetails(),
        settingsRepository.preferences,
        clockProvider.currentDate,
    ) { allTasks, preferences, today ->
        val zoneId = clockProvider.zoneId()
        val nowTime = clockProvider.nowTime()
        val firstDayOfWeek = preferences.firstDayOfWeek

        val referenceDate = anchorDate ?: today
        val (periodStart, periodEnd) = when (period) {
            StatisticsPeriod.WEEK -> {
                val start = DateTimeCalculator.startOfWeek(referenceDate, firstDayOfWeek)
                start to start.plusDays(6)
            }

            StatisticsPeriod.MONTH_30_DAYS -> {
                referenceDate.minusDays(29) to referenceDate
            }
        }

        val completedTasks = allTasks.filter { it.task.status == TaskStatus.COMPLETED }
        val pendingTasks = allTasks.filter { it.task.status == TaskStatus.PENDING }

        val completedByLocalDate: Map<LocalDate, Int> = completedTasks
            .mapNotNull { item ->
                item.task.completedAtMillis?.let { millis ->
                    DateTimeCalculator.epochMillisToLocalDate(millis, zoneId)
                }
            }
            .groupingBy { it }
            .eachCount()

        val completedInPeriod = completedByLocalDate
            .filterKeys { date -> !date.isBefore(periodStart) && !date.isAfter(periodEnd) }
            .values
            .sum()

        val pendingDueInPeriod = pendingTasks.count { item ->
            val due = item.task.dueDate ?: return@count false
            !due.isBefore(periodStart) && !due.isAfter(periodEnd)
        }

        val denominator = completedInPeriod + pendingDueInPeriod
        val completionRate: Float? = if (denominator == 0) {
            null
        } else {
            (completedInPeriod.toFloat() / denominator).coerceIn(0f, 1f)
        }

        val overdueCount = pendingTasks.count { item ->
            DateTimeCalculator.isTaskOverdue(
                status = item.task.status,
                dueDate = item.task.dueDate,
                dueTime = item.task.dueTime,
                nowDate = today,
                nowTime = nowTime,
            )
        }

        val dailyCompletions = buildList {
            var cursor = periodStart
            while (!cursor.isAfter(periodEnd)) {
                add(
                    DailyCompletionPoint(
                        date = cursor,
                        completedCount = completedByLocalDate[cursor] ?: 0,
                    ),
                )
                cursor = cursor.plusDays(1)
            }
        }

        val currentWeekStart = DateTimeCalculator.startOfWeek(periodEnd, firstDayOfWeek)
        val weeklyCompletions = ((WEEKLY_HISTORY_COUNT - 1) downTo 0).map { weeksAgo ->
            val weekStart = currentWeekStart.minusWeeks(weeksAgo.toLong())
            val weekEnd = weekStart.plusDays(6)
            val weekCount = completedByLocalDate
                .filterKeys { date -> !date.isBefore(weekStart) && !date.isAfter(weekEnd) }
                .values
                .sum()
            WeeklyCompletionPoint(
                weekStartDate = weekStart,
                completedCount = weekCount,
            )
        }

        val averageCompletedPerDay = completedInPeriod.toFloat() / dailyCompletions.size.coerceAtLeast(1)
        val currentStreakDays = calculateStreakDays(completedByLocalDate, today)

        val totalTasksCount = allTasks.size
        val categoryStats = allTasks
            .groupBy { it.category?.id }
            .values
            .map { group ->
                val sampleCategory = group.firstNotNullOfOrNull { it.category }
                val completed = group.count { it.task.status == TaskStatus.COMPLETED }
                val pending = group.size - completed
                CategoryActivityStat(
                    categoryId = sampleCategory?.id,
                    categoryName = sampleCategory?.name ?: UNASSIGNED_CATEGORY_LABEL,
                    colorHex = sampleCategory?.colorHex ?: UNASSIGNED_CATEGORY_COLOR_HEX,
                    iconName = sampleCategory?.iconName ?: Category.DEFAULT_ICON_NAME,
                    totalCount = group.size,
                    completedCount = completed,
                    pendingCount = pending,
                    shareOfActivity = if (totalTasksCount == 0) {
                        0f
                    } else {
                        group.size.toFloat() / totalTasksCount
                    },
                )
            }
            .sortedWith(
                compareByDescending<CategoryActivityStat> { it.totalCount }
                    .thenByDescending { it.completedCount }
                    .thenBy { it.categoryName.lowercase() },
            )

        StatisticsSnapshot(
            period = period,
            periodStart = periodStart,
            periodEnd = periodEnd,
            completedInPeriod = completedInPeriod,
            pendingDueInPeriod = pendingDueInPeriod,
            overdueCount = overdueCount,
            totalPendingCount = pendingTasks.size,
            totalCompletedCount = completedTasks.size,
            completionRate = completionRate,
            averageCompletedPerDay = averageCompletedPerDay,
            currentStreakDays = currentStreakDays,
            dailyCompletions = dailyCompletions,
            weeklyCompletions = weeklyCompletions,
            categoryStats = categoryStats,
        )
    }.flowOn(dispatcherProvider.default)

    private fun calculateStreakDays(
        completedByDate: Map<LocalDate, Int>,
        today: LocalDate,
    ): Int {
        var cursor = if ((completedByDate[today] ?: 0) > 0) today else today.minusDays(1)
        var streak = 0
        while ((completedByDate[cursor] ?: 0) > 0) {
            streak += 1
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    companion object {
        const val WEEKLY_HISTORY_COUNT = 6
        private const val UNASSIGNED_CATEGORY_LABEL = "Sin categoría"
        private const val UNASSIGNED_CATEGORY_COLOR_HEX = 0xFF64748BL
    }
}
