package com.krono.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy

enum class KronoTopLevelDestination(
    val route: Any,
    val label: String,
    val icon: ImageVector,
) {
    DASHBOARD(
        route = DashboardRoute,
        label = "Inicio",
        icon = Icons.Rounded.Home,
    ),
    CALENDAR(
        route = CalendarRoute,
        label = "Calendario",
        icon = Icons.Rounded.CalendarMonth,
    ),
    TASKS(
        route = TasksRoute,
        label = "Tareas",
        icon = Icons.Rounded.TaskAlt,
    ),
    STATISTICS(
        route = StatisticsRoute,
        label = "Estadísticas",
        icon = Icons.Rounded.BarChart,
    ),
    SETTINGS(
        route = SettingsRoute,
        label = "Configuración",
        icon = Icons.Rounded.Settings,
    );

    fun matches(destination: NavDestination?): Boolean = when (this) {
        DASHBOARD -> destination?.hierarchy?.any { it.hasRoute<DashboardRoute>() } == true
        CALENDAR -> destination?.hierarchy?.any { it.hasRoute<CalendarRoute>() } == true
        TASKS -> destination?.hierarchy?.any { it.hasRoute<TasksRoute>() } == true
        STATISTICS -> destination?.hierarchy?.any { it.hasRoute<StatisticsRoute>() } == true
        SETTINGS -> destination?.hierarchy?.any { it.hasRoute<SettingsRoute>() } == true
    }
}

fun NavDestination?.isTopLevelDestination(): Boolean =
    KronoTopLevelDestination.entries.any { it.matches(this) }

fun shouldShowKronoBottomBar(
    currentDestination: NavDestination?,
    previousDestination: NavDestination?,
): Boolean {
    if (currentDestination == null) return true
    if (currentDestination.hasRoute<TaskEditorRoute>()) {
        return previousDestination.isTopLevelDestination()
    }
    return currentDestination.isTopLevelDestination()
}

@Composable
fun KronoBottomBar(
    currentDestination: NavDestination?,
    previousDestination: NavDestination?,
    onSelectDestination: (KronoTopLevelDestination) -> Unit,
    onReselectDestination: (KronoTopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeDestination = if (currentDestination?.hasRoute<TaskEditorRoute>() == true) {
        previousDestination
    } else {
        currentDestination
    }

    NavigationBar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
    ) {
        KronoTopLevelDestination.entries.forEach { destination ->
            val selected = destination.matches(activeDestination)
            NavigationBarItem(
                selected = selected,
                onClick = {
                    if (selected) {
                        onReselectDestination(destination)
                    } else {
                        onSelectDestination(destination)
                    }
                },
                icon = {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = destination.label,
                    )
                },
                label = {
                    Text(
                        text = destination.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}
