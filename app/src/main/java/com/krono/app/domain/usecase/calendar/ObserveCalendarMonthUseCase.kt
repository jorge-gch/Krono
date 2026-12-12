package com.krono.app.domain.usecase.calendar

import com.krono.app.core.common.DispatcherProvider
import com.krono.app.core.time.ClockProvider
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.CalendarDaySummary
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.repository.TaskRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

class ObserveCalendarMonthUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val clockProvider: ClockProvider,
    private val dispatcherProvider: DispatcherProvider,
) {

    operator fun invoke(
        startDate: LocalDate,
        endDate: LocalDate,
    ): Flow<Map<LocalDate, CalendarDaySummary>> = combine(
        taskRepository.observeCalendarTaskIndicators(startDate, endDate),
        clockProvider.currentDate,
    ) { indicators, today ->
        val nowTime = clockProvider.nowTime()

        indicators
            .groupBy { it.dueDate }
            .mapValues { (date, dayItems) ->
                val pendingItems = dayItems.filter { it.status == TaskStatus.PENDING }
                val completedCount = dayItems.size - pendingItems.size
                val overdueCount = pendingItems.count { item ->
                    DateTimeCalculator.isTaskOverdue(
                        status = item.status,
                        dueDate = item.dueDate,
                        dueTime = item.dueTime,
                        nowDate = today,
                        nowTime = nowTime,
                    )
                }

                val highestPriority = (pendingItems.ifEmpty { dayItems })
                    .maxByOrNull { it.priority.weight }
                    ?.priority

                val distinctColors = dayItems
                    .sortedWith(
                        compareBy<com.krono.app.domain.model.CalendarTaskIndicator> {
                            if (it.status == TaskStatus.PENDING) 0 else 1
                        }.thenByDescending { it.priority.weight },
                    )
                    .mapNotNull { it.categoryColorHex }
                    .distinct()
                    .take(MAX_INDICATOR_COLORS)
                    .ifEmpty { listOf(FALLBACK_DOT_COLOR_HEX) }

                CalendarDaySummary(
                    date = date,
                    pendingCount = pendingItems.size,
                    completedCount = completedCount,
                    overdueCount = overdueCount,
                    hasOverdue = overdueCount > 0,
                    highestPriority = highestPriority,
                    categoryColors = distinctColors,
                )
            }
    }.flowOn(dispatcherProvider.default)

    companion object {
        const val MAX_INDICATOR_COLORS = 3
        private const val FALLBACK_DOT_COLOR_HEX = 0xFF64748BL
    }
}
