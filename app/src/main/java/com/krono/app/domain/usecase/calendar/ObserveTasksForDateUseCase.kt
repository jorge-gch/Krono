package com.krono.app.domain.usecase.calendar

import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.repository.TaskRepository
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveTasksForDateUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
) {
    operator fun invoke(date: LocalDate): Flow<List<TaskWithDetails>> =
        taskRepository.observeTasksForDate(date)
}
