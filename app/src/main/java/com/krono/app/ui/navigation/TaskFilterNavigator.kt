package com.krono.app.ui.navigation

import com.krono.app.domain.model.TaskFilter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/**
 * In-memory handoff channel allowing Dashboard counters or deep links (e.g. `krono://tasks?filter=overdue`)
 * to request a specific [TaskFilter] when navigating to the fixed Tasks tab without parametrizing the
 * top-level route or breaking `saveState` / `restoreState`.
 */
@Singleton
class TaskFilterNavigator @Inject constructor() {

    private val _pendingFilter = MutableStateFlow<TaskFilter?>(null)
    val pendingFilter: StateFlow<TaskFilter?> = _pendingFilter.asStateFlow()

    fun navigateWithFilter(filter: TaskFilter) {
        _pendingFilter.value = filter
    }

    fun consumePendingFilter(): TaskFilter? = _pendingFilter.getAndUpdate { null }
}
