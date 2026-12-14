package com.krono.app.ui.navigation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navDeepLink
import com.krono.app.ui.components.KronoConfirmDialog
import com.krono.app.ui.feature.calendar.CalendarRoute as CalendarScreenRoute
import com.krono.app.ui.feature.categories.CategoriesRoute as CategoriesScreenRoute
import com.krono.app.ui.feature.dashboard.DashboardRoute as DashboardScreenRoute
import com.krono.app.ui.feature.settings.SettingsRoute as SettingsScreenRoute
import com.krono.app.ui.feature.statistics.StatisticsRoute as StatisticsScreenRoute
import com.krono.app.ui.feature.tasks.TaskDetailRoute as TaskDetailScreenRoute
import com.krono.app.ui.feature.tasks.TaskEditorDialogRoute
import com.krono.app.ui.feature.tasks.TasksRoute as TasksScreenRoute

@Composable
fun KronoNavHost(
    navController: NavHostController,
    dashboardListState: LazyListState,
    tasksListState: LazyListState,
    calendarJumpToTodaySignal: Int,
    notificationPermissionAskedOnce: Boolean,
    onMarkNotificationPermissionAsked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showNotificationRationaleDialog by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        // Permission result is reflected automatically on resume / next check.
    }

    NavHost(
        navController = navController,
        startDestination = DashboardRoute,
        modifier = modifier,
        enterTransition = { fadeIn(animationSpec = tween(durationMillis = 200)) },
        exitTransition = { fadeOut(animationSpec = tween(durationMillis = 160)) },
        popEnterTransition = { fadeIn(animationSpec = tween(durationMillis = 200)) },
        popExitTransition = { fadeOut(animationSpec = tween(durationMillis = 160)) },
    ) {
        composable<DashboardRoute> {
            DashboardScreenRoute(
                onCreateTask = {
                    navController.navigate(TaskEditorRoute())
                },
                onTaskClick = { taskId ->
                    navController.navigate(TaskDetailRoute(taskId = taskId))
                },
                onEditTask = { taskId ->
                    navController.navigate(TaskEditorRoute(taskId = taskId))
                },
                onNavigateToTasks = {
                    DeepLinkHandler.navigateToTopLevelTab(navController, TasksRoute)
                },
                onOpenSettings = {
                    DeepLinkHandler.navigateToTopLevelTab(navController, SettingsRoute)
                },
                listState = dashboardListState,
            )
        }

        composable<CalendarRoute> {
            CalendarScreenRoute(
                onTaskClick = { taskId ->
                    navController.navigate(TaskDetailRoute(taskId = taskId))
                },
                onCreateTaskForDate = { epochDay ->
                    navController.navigate(TaskEditorRoute(initialDateEpochDay = epochDay))
                },
                onEditTask = { taskId ->
                    navController.navigate(TaskEditorRoute(taskId = taskId))
                },
                jumpToTodaySignal = calendarJumpToTodaySignal,
            )
        }

        composable<TasksRoute> {
            TasksScreenRoute(
                onTaskClick = { taskId ->
                    navController.navigate(TaskDetailRoute(taskId = taskId))
                },
                onCreateTask = {
                    navController.navigate(TaskEditorRoute())
                },
                onEditTask = { taskId ->
                    navController.navigate(TaskEditorRoute(taskId = taskId))
                },
                onManageCategories = {
                    navController.navigate(CategoriesRoute)
                },
                listState = tasksListState,
            )
        }

        composable<StatisticsRoute> {
            StatisticsScreenRoute()
        }

        composable<SettingsRoute> {
            SettingsScreenRoute(
                onManageCategories = {
                    navController.navigate(CategoriesRoute)
                },
            )
        }

        composable<TaskDetailRoute>(
            deepLinks = listOf(
                navDeepLink<TaskDetailRoute>(basePath = "krono://task"),
            ),
            enterTransition = {
                slideInHorizontally(animationSpec = tween(durationMillis = 240)) { it / 5 } +
                    fadeIn(animationSpec = tween(durationMillis = 200))
            },
            exitTransition = {
                fadeOut(animationSpec = tween(durationMillis = 160))
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(durationMillis = 200))
            },
            popExitTransition = {
                slideOutHorizontally(animationSpec = tween(durationMillis = 200)) { it / 5 } +
                    fadeOut(animationSpec = tween(durationMillis = 150))
            },
        ) {
            TaskDetailScreenRoute(
                onNavigateBack = { navController.popBackStack() },
                onEditTask = { taskId ->
                    navController.navigate(TaskEditorRoute(taskId = taskId))
                },
            )
        }

        composable<CategoriesRoute>(
            enterTransition = {
                slideInHorizontally(animationSpec = tween(durationMillis = 240)) { it / 5 } +
                    fadeIn(animationSpec = tween(durationMillis = 200))
            },
            exitTransition = {
                fadeOut(animationSpec = tween(durationMillis = 160))
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(durationMillis = 200))
            },
            popExitTransition = {
                slideOutHorizontally(animationSpec = tween(durationMillis = 200)) { it / 5 } +
                    fadeOut(animationSpec = tween(durationMillis = 150))
            },
        ) {
            CategoriesScreenRoute(
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable<TaskEditorRoute>(
            typeMap = TaskEditorTypeMap,
            enterTransition = {
                slideInVertically(animationSpec = tween(durationMillis = 220)) { it / 3 } +
                    fadeIn(animationSpec = tween(durationMillis = 180))
            },
            exitTransition = {
                fadeOut(animationSpec = tween(durationMillis = 150))
            },
            popEnterTransition = {
                fadeIn(animationSpec = tween(durationMillis = 180))
            },
            popExitTransition = {
                slideOutVertically(animationSpec = tween(durationMillis = 200)) { it / 3 } +
                    fadeOut(animationSpec = tween(durationMillis = 150))
            },
        ) {
            TaskEditorDialogRoute(
                onSaved = { _, requestNotificationPermission ->
                    navController.popBackStack()
                    if (requestNotificationPermission &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        showNotificationRationaleDialog = true
                    }
                },
                onDismiss = {
                    navController.popBackStack()
                },
                onManageCategories = {
                    navController.navigate(CategoriesRoute)
                },
            )
        }
    }

    if (showNotificationRationaleDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val activity = context.findActivity()
        val shouldShowRationale = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        val canPromptRuntime = !notificationPermissionAskedOnce || shouldShowRationale

        KronoConfirmDialog(
            title = "Activar recordatorios",
            message = if (canPromptRuntime) {
                "Tu tarea se guardó correctamente. Permite las notificaciones para recibir tus recordatorios a tiempo."
            } else {
                "Tu tarea se guardó, pero las notificaciones están bloqueadas en el sistema. Actívalas en Ajustes para recibir tus avisos."
            },
            confirmLabel = if (canPromptRuntime) "Permitir" else "Abrir Ajustes",
            dismissLabel = "Ahora no",
            icon = Icons.Rounded.NotificationsActive,
            onConfirm = {
                showNotificationRationaleDialog = false
                if (canPromptRuntime) {
                    onMarkNotificationPermissionAsked()
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    runCatching { context.startActivity(intent) }
                }
            },
            onDismiss = {
                showNotificationRationaleDialog = false
            },
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
