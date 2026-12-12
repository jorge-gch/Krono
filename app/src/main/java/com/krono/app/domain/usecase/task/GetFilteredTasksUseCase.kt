package com.krono.app.domain.usecase.task

import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.TaskFilter
import com.krono.app.domain.model.TaskSortOrder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.repository.TaskRepository
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class GetFilteredTasksUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val clockProvider: ClockProvider,
) {

    operator fun invoke(
        filter: TaskFilter,
        sortOrder: TaskSortOrder,
        categoryId: Long? = null,
        searchQuery: String = "",
    ): Flow<List<TaskWithDetails>> = combine(
        taskRepository.observeAllTasksWithDetails(),
        clockProvider.currentDate,
    ) { allTasks, today ->
        val nowTime = clockProvider.nowTime()
        val tomorrow = today.plusDays(1)
        val next7DaysEnd = today.plusDays(6)
        val trimmedQuery = searchQuery.trim()

        allTasks
            .asSequence()
            .filter { item ->
                matchesFilter(
                    item = item,
                    filter = filter,
                    today = today,
                    tomorrow = tomorrow,
                    next7DaysEnd = next7DaysEnd,
                    nowTime = nowTime,
                )
            }
            .filter { item ->
                categoryId == null || item.task.categoryId == categoryId
            }
            .filter { item ->
                trimmedQuery.isEmpty() ||
                    item.task.title.contains(trimmedQuery, ignoreCase = true) ||
                    item.task.description.contains(trimmedQuery, ignoreCase = true)
            }
            .sortedWith(buildComparator(filter, sortOrder))
            .toList()
    }

    private fun matchesFilter(
        item: TaskWithDetails,
        filter: TaskFilter,
        today: LocalDate,
        tomorrow: LocalDate,
        next7DaysEnd: LocalDate,
        nowTime: LocalTime,
    ): Boolean {
        val task = item.task
        val dueDate = task.dueDate
        return when (filter) {
            TaskFilter.TODAY -> dueDate == today
            TaskFilter.TOMORROW -> dueDate == tomorrow
            TaskFilter.NEXT_7_DAYS ->
                dueDate != null && !dueDate.isBefore(today) && !dueDate.isAfter(next7DaysEnd)
            TaskFilter.ALL -> true
            TaskFilter.PENDING -> task.status == TaskStatus.PENDING
            TaskFilter.COMPLETED -> task.status == TaskStatus.COMPLETED
            TaskFilter.OVERDUE -> DateTimeCalculator.isTaskOverdue(
                status = task.status,
                dueDate = dueDate,
                dueTime = task.dueTime,
                nowDate = today,
                nowTime = nowTime,
            )
        }
    }

    private fun buildComparator(
        filter: TaskFilter,
        sortOrder: TaskSortOrder,
    ): Comparator<TaskWithDetails> {
        if (filter == TaskFilter.COMPLETED) {
            return when (sortOrder) {
                TaskSortOrder.DUE_DATE -> compareByDescending<TaskWithDetails> {
                    it.task.completedAtMillis ?: 0L
                }.thenByDescending { it.task.id }

                TaskSortOrder.PRIORITY -> compareByDescending<TaskWithDetails> {
                    it.task.priority.weight
                }.thenByDescending { it.task.completedAtMillis ?: 0L }
                    .thenByDescending { it.task.id }

                TaskSortOrder.CATEGORY -> compareBy<TaskWithDetails> {
                    it.category?.sortOrder ?: UNASSIGNED_CATEGORY_SORT_ORDER
                }.thenBy { it.category?.name?.lowercase() ?: UNASSIGNED_CATEGORY_NAME }
                    .thenByDescending { it.task.completedAtMillis ?: 0L }
                    .thenByDescending { it.task.id }
            }
        }

        val statusComparator = compareBy<TaskWithDetails> {
            if (it.task.status == TaskStatus.PENDING) 0 else 1
        }

        val dueDateComparator = compareBy<TaskWithDetails> { it.task.dueDate == null }
            .thenBy { it.task.dueDate }
            .thenBy { it.task.dueTime == null }
            .thenBy { it.task.dueTime }

        return when (sortOrder) {
            TaskSortOrder.DUE_DATE -> statusComparator
                .then(dueDateComparator)
                .thenByDescending { it.task.priority.weight }
                .thenByDescending { it.task.id }

            TaskSortOrder.PRIORITY -> statusComparator
                .thenByDescending { it.task.priority.weight }
                .then(dueDateComparator)
                .thenByDescending { it.task.id }

            TaskSortOrder.CATEGORY -> statusComparator
                .thenBy { it.category?.sortOrder ?: UNASSIGNED_CATEGORY_SORT_ORDER }
                .thenBy { it.category?.name?.lowercase() ?: UNASSIGNED_CATEGORY_NAME }
                .then(dueDateComparator)
                .thenByDescending { it.task.id }
        }
    }

    private companion object {
        const val UNASSIGNED_CATEGORY_SORT_ORDER = 999
        const val UNASSIGNED_CATEGORY_NAME = "\uFFFF"
    }
}
