package com.krono.app.domain.model

import java.time.LocalDate

enum class StatisticsPeriod {
    WEEK,
    MONTH_30_DAYS,
}

data class DailyCompletionPoint(
    val date: LocalDate,
    val completedCount: Int,
)

data class WeeklyCompletionPoint(
    val weekStartDate: LocalDate,
    val completedCount: Int,
)

data class CategoryActivityStat(
    val categoryId: Long?,
    val categoryName: String,
    val colorHex: Long,
    val iconName: String,
    val totalCount: Int,
    val completedCount: Int,
    val pendingCount: Int,
    val shareOfActivity: Float,
)

data class StatisticsSnapshot(
    val period: StatisticsPeriod,
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val completedInPeriod: Int,
    val pendingDueInPeriod: Int,
    val overdueCount: Int,
    val totalPendingCount: Int,
    val totalCompletedCount: Int,
    val completionRate: Float?,
    val averageCompletedPerDay: Float,
    val currentStreakDays: Int,
    val dailyCompletions: List<DailyCompletionPoint>,
    val weeklyCompletions: List<WeeklyCompletionPoint>,
    val categoryStats: List<CategoryActivityStat>,
)
