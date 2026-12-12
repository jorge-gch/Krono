package com.krono.app.domain.usecase.dashboard

import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.DashboardSummary
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.repository.TaskRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class ObserveDashboardSummaryUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val clockProvider: ClockProvider,
) {

    operator fun invoke(upcomingLimit: Int = DEFAULT_UPCOMING_LIMIT): Flow<DashboardSummary> =
        combine(
            taskRepository.observeAllTasksWithDetails(),
            clockProvider.currentDate,
        ) { allTasks, today ->
            val nowTime = clockProvider.nowTime()
            val zoneId = clockProvider.zoneId()

            val pendingTasks = allTasks.filter { it.task.status == TaskStatus.PENDING }
            val completedTasks = allTasks.filter { it.task.status == TaskStatus.COMPLETED }

            val completedTodayCount = completedTasks.count { item ->
                val completedAt = item.task.completedAtMillis ?: return@count false
                DateTimeCalculator.epochMillisToLocalDate(completedAt, zoneId) == today
            }

            val dueTodayTasks = allTasks.filter { it.task.dueDate == today }
            val dueTodayTotalCount = dueTodayTasks.size
            val dueTodayCompletedCount = dueTodayTasks.count { it.task.status == TaskStatus.COMPLETED }

            val overdueCount = pendingTasks.count { item ->
                DateTimeCalculator.isTaskOverdue(
                    status = item.task.status,
                    dueDate = item.task.dueDate,
                    dueTime = item.task.dueTime,
                    nowDate = today,
                    nowTime = nowTime,
                )
            }

            val upcomingTasks = pendingTasks
                .sortedWith(
                    compareBy<TaskWithDetails> { it.task.dueDate == null }
                        .thenBy { it.task.dueDate }
                        .thenBy { it.task.dueTime == null }
                        .thenBy { it.task.dueTime }
                        .thenByDescending { it.task.priority.weight }
                        .thenByDescending { it.task.id },
                )
                .take(upcomingLimit.coerceAtLeast(0))

            DashboardSummary(
                pendingCount = pendingTasks.size,
                completedTodayCount = completedTodayCount,
                completedTotalCount = completedTasks.size,
                overdueCount = overdueCount,
                dueTodayTotalCount = dueTodayTotalCount,
                dueTodayCompletedCount = dueTodayCompletedCount,
                upcomingTasks = upcomingTasks,
            )
        }

    companion object {
        const val DEFAULT_UPCOMING_LIMIT = 8
    }
}
