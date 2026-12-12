package com.krono.app.domain.usecase.task

import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.domain.repository.TaskRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveTaskDetailUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
) {
    operator fun invoke(taskId: Long): Flow<TaskWithDetails?> =
        taskRepository.observeTaskWithDetails(taskId)
}
