package com.krono.app.domain.scheduler

import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskWithDetails

interface NotificationDispatcher {
    fun showTaskReminder(
        taskWithDetails: TaskWithDetails,
        reminder: TaskReminder,
        isOverdueState: Boolean = false,
    )
    fun showOverdueSummary(overdueTasks: List<TaskWithDetails>)
    fun cancelTaskNotification(taskId: Long)
    fun cancelTaskNotifications(taskIds: Collection<Long>)
    fun cancelAllNotifications()
}
