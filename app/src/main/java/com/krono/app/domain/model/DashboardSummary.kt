package com.krono.app.domain.model

data class DashboardSummary(
    val pendingCount: Int = 0,
    val completedTodayCount: Int = 0,
    val completedTotalCount: Int = 0,
    val overdueCount: Int = 0,
    val dueTodayTotalCount: Int = 0,
    val dueTodayCompletedCount: Int = 0,
    val upcomingTasks: List<TaskWithDetails> = emptyList(),
) {
    val dailyProgress: Float
        get() = when {
            dueTodayTotalCount > 0 ->
                (dueTodayCompletedCount.toFloat() / dueTodayTotalCount).coerceIn(0f, 1f)
            completedTodayCount > 0 -> 1f
            else -> 0f
        }

    val extraCompletedTodayCount: Int
        get() = (completedTodayCount - dueTodayCompletedCount).coerceAtLeast(0)
}
