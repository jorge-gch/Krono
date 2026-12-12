package com.krono.app.ui.navigation

import android.content.Intent
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.krono.app.domain.model.TaskFilter

/**
 * Centralized single-activity deep link and top-level tab navigation helper.
 *
 * Supported URIs:
 * - `krono://task/{taskId}` -> opens [TaskDetailRoute] via Navigation Compose deep link handling.
 * - `krono://tasks?filter=overdue` -> injects [TaskFilter] via [TaskFilterNavigator] and opens
 *   the fixed [TasksRoute] tab without breaking `saveState` / `restoreState`.
 */
object DeepLinkHandler {

    private const val SCHEME_KRONO = "krono"
    private const val HOST_TASK = "task"
    private const val HOST_TASKS = "tasks"
    private const val QUERY_FILTER = "filter"

    fun navigateToTopLevelTab(
        navController: NavHostController,
        route: Any,
    ) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun isTasksDeepLink(intent: Intent?): Boolean {
        val uri = intent?.data ?: return false
        return uri.scheme.equals(SCHEME_KRONO, ignoreCase = true) &&
            uri.host.equals(HOST_TASKS, ignoreCase = true)
    }

    fun handleIntent(
        intent: Intent?,
        navController: NavHostController,
        taskFilterNavigator: TaskFilterNavigator,
    ): Boolean {
        val uri = intent?.data ?: return false
        if (!uri.scheme.equals(SCHEME_KRONO, ignoreCase = true)) return false

        return when (uri.host?.lowercase()) {
            HOST_TASKS -> {
                val filter = TaskFilter.fromQueryParam(uri.getQueryParameter(QUERY_FILTER))
                taskFilterNavigator.navigateWithFilter(filter)
                navigateToTopLevelTab(navController, TasksRoute)
                true
            }

            HOST_TASK -> {
                navController.handleDeepLink(intent)
            }

            else -> false
        }
    }
}
