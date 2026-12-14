package com.krono.app.ui.navigation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TaskAlt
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
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import com.krono.app.ui.theme.KronoSpacing

enum class KronoTopLevelDestination(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DASHBOARD(
        route = DashboardRoute,
        label = "Inicio",
        selectedIcon = Icons.Rounded.Home,
        unselectedIcon = Icons.Outlined.Home,
    ),
    CALENDAR(
        route = CalendarRoute,
        label = "Calendario",
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth,
    ),
    TASKS(
        route = TasksRoute,
        label = "Tareas",
        selectedIcon = Icons.Rounded.TaskAlt,
        unselectedIcon = Icons.Outlined.TaskAlt,
    ),
    STATISTICS(
        route = StatisticsRoute,
        label = "Estadísticas",
        selectedIcon = Icons.Rounded.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
    ),
    SETTINGS(
        route = SettingsRoute,
        label = "Configuración",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    );

    val icon: ImageVector
        get() = selectedIcon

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
    if (currentDestination.hasRoute<TaskEditorRoute>()) return false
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
                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                        contentDescription = null,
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

@Composable
fun KronoNavigationRail(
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

    Row(modifier = modifier.fillMaxHeight()) {
        NavigationRail(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            windowInsets = NavigationRailDefaults.windowInsets,
        ) {
            Spacer(modifier = Modifier.height(KronoSpacing.sm))
            KronoTopLevelDestination.entries.forEach { destination ->
                val selected = destination.matches(activeDestination)
                NavigationRailItem(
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
                            imageVector = if (selected) {
                                destination.selectedIcon
                            } else {
                                destination.unselectedIcon
                            },
                            contentDescription = null,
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
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            }
        }
        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
