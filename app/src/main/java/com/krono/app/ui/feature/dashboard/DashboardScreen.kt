package com.krono.app.ui.feature.dashboard

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.krono.app.domain.model.TaskFilter
import com.krono.app.ui.components.KronoConfirmDialog
import com.krono.app.ui.components.KronoDashboardSkeleton
import com.krono.app.ui.components.KronoErrorView
import com.krono.app.ui.components.PermissionBanner
import com.krono.app.ui.components.PermissionBannerSeverity
import com.krono.app.ui.components.PostponeTaskSheet
import com.krono.app.ui.components.TaskCard
import com.krono.app.ui.theme.KronoAdaptiveContainer
import com.krono.app.ui.theme.KronoNumericTypography
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.KronoWindowWidthClass
import com.krono.app.ui.theme.kronoColors
import com.krono.app.ui.theme.kronoLayout
import kotlin.math.roundToInt

@Composable
fun DashboardRoute(
    onCreateTask: () -> Unit,
    onTaskClick: (Long) -> Unit,
    onEditTask: (Long) -> Unit,
    onNavigateToTasks: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
    listState: LazyListState = rememberLazyListState(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onEvent(DashboardUiEvent.RefreshPermissions)
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onEvent(DashboardUiEvent.RefreshPermissions)
        onPauseOrDispose {}
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is DashboardUiEffect.ShowSnackbar -> {
                        val result = snackbarHostState.showSnackbar(
                            message = effect.message,
                            actionLabel = effect.undoTaskId?.let { "Deshacer" },
                            duration = SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed && effect.undoTaskId != null) {
                            viewModel.onEvent(DashboardUiEvent.UndoCompleteTask(effect.undoTaskId))
                        }
                    }

                    DashboardUiEffect.NavigateToTasks -> onNavigateToTasks()
                }
            }
        }
    }

    DashboardScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        listState = listState,
        onEvent = viewModel::onEvent,
        onCreateTask = onCreateTask,
        onTaskClick = onTaskClick,
        onEditTask = onEditTask,
        onRequestNotificationPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val activity = context.findActivity()
                val shouldShowRationale = activity != null &&
                    ActivityCompat.shouldShowRequestPermissionRationale(
                        activity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    )
                if (!uiState.notificationPermissionAskedOnce || shouldShowRationale) {
                    viewModel.onEvent(DashboardUiEvent.MarkNotificationPermissionAsked)
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openAppNotificationSettings(context, onFallback = onOpenSettings)
                }
            } else {
                openAppNotificationSettings(context, onFallback = onOpenSettings)
            }
        },
        onRequestExactAlarmSettings = {
            openExactAlarmSettings(context, onFallback = onOpenSettings)
        },
        modifier = modifier,
    )
}

@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    snackbarHostState: SnackbarHostState,
    onEvent: (DashboardUiEvent) -> Unit,
    onCreateTask: () -> Unit,
    onTaskClick: (Long) -> Unit,
    onEditTask: (Long) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestExactAlarmSettings: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    val isFabExpanded by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex == 0 }
    }
    val layout = MaterialTheme.kronoLayout
    val fontScale = LocalConfiguration.current.fontScale
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateTask,
                expanded = isFabExpanded,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                    )
                },
                text = { Text("Nueva tarea") },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
    ) { innerPadding ->
        AnimatedContent(
            targetState = uiState,
            contentKey = { state ->
                when {
                    state.isLoading -> "loading"
                    state.errorMessage != null -> "error"
                    else -> "content"
                }
            },
            transitionSpec = {
                fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
            },
            label = "dashboardContent",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) { state ->
            when {
                state.isLoading -> {
                    KronoAdaptiveContainer(
                        maxWidth = layout.contentMaxWidth,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        KronoDashboardSkeleton(
                            horizontalPadding = layout.horizontalMargin,
                            topPadding = statusBarTop + KronoSpacing.lg,
                        )
                    }
                }

                state.errorMessage != null -> {
                    KronoErrorView(
                        title = "No se pudo cargar el inicio",
                        message = state.errorMessage,
                        onRetry = { onEvent(DashboardUiEvent.Retry) },
                    )
                }

                else -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        KronoAdaptiveContainer(
                            maxWidth = layout.contentMaxWidth,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = layout.horizontalMargin,
                                    end = layout.horizontalMargin,
                                    top = statusBarTop + KronoSpacing.lg,
                                    bottom = 96.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(KronoSpacing.lg),
                            ) {
                                // Header greeting & date
                                item(key = "dashboard_header") {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = state.greeting,
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.semantics { heading() },
                                        )
                                        Text(
                                            text = state.formattedDate,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                // Contextual non-intrusive permission banner
                                item(key = "dashboard_permission_banner") {
                                    AnimatedVisibility(
                                        visible = state.permissionNotice != DashboardPermissionNotice.NONE,
                                    ) {
                                        when (state.permissionNotice) {
                                            DashboardPermissionNotice.POST_NOTIFICATIONS -> {
                                                PermissionBanner(
                                                    title = "Activa los recordatorios",
                                                    message = "Permite las notificaciones para recibir avisos anticipados antes de tus fechas límite.",
                                                    actionLabel = "Activar",
                                                    onActionClick = onRequestNotificationPermission,
                                                    icon = Icons.Rounded.NotificationsOff,
                                                    severity = PermissionBannerSeverity.CRITICAL,
                                                )
                                            }

                                            DashboardPermissionNotice.EXACT_ALARM -> {
                                                PermissionBanner(
                                                    title = "Recordatorios al minuto exacto",
                                                    message = "Permite Alarmas y recordatorios en Ajustes para avisos puntuales. Mientras tanto, Krono usará avisos aproximados.",
                                                    actionLabel = "Permitir en Ajustes",
                                                    onActionClick = onRequestExactAlarmSettings,
                                                    icon = Icons.Rounded.Alarm,
                                                    severity = PermissionBannerSeverity.WARNING,
                                                    onDismiss = {
                                                        onEvent(DashboardUiEvent.DismissExactAlarmBanner)
                                                    },
                                                )
                                            }

                                            DashboardPermissionNotice.NONE -> Unit
                                        }
                                    }
                                }

                                if (layout.widthClass != KronoWindowWidthClass.COMPACT && fontScale < 1.35f) {
                                    item(key = "dashboard_hero_adaptive") {
                                        DashboardAdaptiveHeroRow(
                                            state = state,
                                            isExpanded = layout.widthClass == KronoWindowWidthClass.EXPANDED,
                                            onOpenFilter = { filter ->
                                                onEvent(DashboardUiEvent.OpenTasksWithFilter(filter))
                                            },
                                        )
                                    }
                                } else {
                                    // Daily progress hero card
                                    item(key = "dashboard_progress") {
                                        DailyProgressCard(
                                            dueTodayTotalCount = state.dueTodayTotalCount,
                                            dueTodayCompletedCount = state.dueTodayCompletedCount,
                                            completedTodayCount = state.completedTodayCount,
                                            extraCompletedTodayCount = state.extraCompletedTodayCount,
                                            progress = state.dailyProgress,
                                        )
                                    }

                                    // 3 Clickable summary counters
                                    item(key = "dashboard_counters") {
                                        DashboardCountersRow(
                                            pendingCount = state.pendingCount,
                                            completedTodayCount = state.completedTodayCount,
                                            overdueCount = state.overdueCount,
                                            onOpenFilter = { filter ->
                                                onEvent(DashboardUiEvent.OpenTasksWithFilter(filter))
                                            },
                                        )
                                    }
                                }

                                // Upcoming tasks section
                                item(key = "dashboard_upcoming_header") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Próximas tareas",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.semantics { heading() },
                                        )
                                        TextButton(
                                            onClick = {
                                                onEvent(DashboardUiEvent.OpenTasksWithFilter(TaskFilter.PENDING))
                                            },
                                            modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                                        ) {
                                            Text("Ver todas")
                                        }
                                    }
                                }

                                if (state.upcomingTasks.isEmpty()) {
                                    item(key = "dashboard_empty_upcoming") {
                                        DashboardAllClearCard(onCreateTask = onCreateTask)
                                    }
                                } else {
                                    items(
                                        items = state.upcomingTasks,
                                        key = { it.task.id },
                                        contentType = { "dashboard_task_card" },
                                    ) { item ->
                                        TaskCard(
                                            taskWithDetails = item,
                                            today = state.today,
                                            nowTime = state.nowTime,
                                            onToggleComplete = {
                                                onEvent(DashboardUiEvent.ToggleTaskCompletion(item))
                                            },
                                            onClick = { onTaskClick(item.task.id) },
                                            onPostpone = { onEvent(DashboardUiEvent.RequestPostpone(item)) },
                                            onEdit = { onEditTask(item.task.id) },
                                            onDelete = { onEvent(DashboardUiEvent.RequestDelete(item)) },
                                            modifier = Modifier.animateItem(),
                                        )
                                    }
                                }
                            }
                        }

                        if (statusBarTop > 0.dp) {
                            val surfaceColor = MaterialTheme.colorScheme.surface
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(statusBarTop * 1.15f)
                                    .align(Alignment.TopCenter)
                                    .background(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                surfaceColor,
                                                surfaceColor.copy(alpha = 0.80f),
                                                Color.Transparent,
                                            ),
                                        ),
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }

    val pendingPostpone = uiState.taskPendingPostpone
    if (pendingPostpone != null) {
        PostponeTaskSheet(
            taskTitle = pendingPostpone.task.title,
            currentDueDate = pendingPostpone.task.dueDate,
            currentDueTime = pendingPostpone.task.dueTime,
            today = uiState.today,
            nowTime = uiState.nowTime,
            defaultReminderTime = uiState.defaultReminderTime,
            defaultSnoozeMinutes = uiState.defaultSnoozeMinutes,
            onSnoozeReminder = {
                onEvent(DashboardUiEvent.ConfirmSnoozeReminder(pendingPostpone.task.id))
            },
            onRescheduleDue = { newDate, newTime ->
                onEvent(
                    DashboardUiEvent.ConfirmRescheduleTask(
                        taskId = pendingPostpone.task.id,
                        newDate = newDate,
                        newTime = newTime,
                    ),
                )
            },
            onDismiss = { onEvent(DashboardUiEvent.DismissPostpone) },
        )
    }

    val pendingDelete = uiState.taskPendingDelete
    if (pendingDelete != null) {
        KronoConfirmDialog(
            title = "Eliminar tarea",
            message = "Se eliminará \"${pendingDelete.task.title}\" junto con sus recordatorios programados.",
            confirmLabel = "Eliminar",
            onConfirm = { onEvent(DashboardUiEvent.ConfirmDelete) },
            onDismiss = { onEvent(DashboardUiEvent.DismissDelete) },
            icon = Icons.Rounded.DeleteOutline,
            isDestructive = true,
        )
    }
}

@Composable
private fun DashboardAdaptiveHeroRow(
    state: DashboardUiState,
    isExpanded: Boolean,
    onOpenFilter: (TaskFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(KronoSpacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        DailyProgressCard(
            dueTodayTotalCount = state.dueTodayTotalCount,
            dueTodayCompletedCount = state.dueTodayCompletedCount,
            completedTodayCount = state.completedTodayCount,
            extraCompletedTodayCount = state.extraCompletedTodayCount,
            progress = state.dailyProgress,
            modifier = Modifier
                .weight(if (isExpanded) 0.9f else 1f)
                .fillMaxHeight(),
        )

        if (isExpanded) {
            DashboardCountersRow(
                pendingCount = state.pendingCount,
                completedTodayCount = state.completedTodayCount,
                overdueCount = state.overdueCount,
                onOpenFilter = onOpenFilter,
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight(),
            )
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                ) {
                    DashboardCounterCard(
                        label = "Pendientes",
                        count = state.pendingCount,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = { onOpenFilter(TaskFilter.PENDING) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    DashboardCounterCard(
                        label = "Completadas hoy",
                        count = state.completedTodayCount,
                        accentColor = MaterialTheme.kronoColors.success,
                        onClick = { onOpenFilter(TaskFilter.COMPLETED) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
                DashboardCounterCard(
                    label = "Vencidas",
                    count = state.overdueCount,
                    accentColor = if (state.overdueCount > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    isHighlightedError = state.overdueCount > 0,
                    onClick = { onOpenFilter(TaskFilter.OVERDUE) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DashboardCountersRow(
    pendingCount: Int,
    completedTodayCount: Int,
    overdueCount: Int,
    onOpenFilter: (TaskFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
    ) {
        DashboardCounterCard(
            label = "Pendientes",
            count = pendingCount,
            accentColor = MaterialTheme.colorScheme.primary,
            onClick = { onOpenFilter(TaskFilter.PENDING) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        DashboardCounterCard(
            label = "Completadas hoy",
            count = completedTodayCount,
            accentColor = MaterialTheme.kronoColors.success,
            onClick = { onOpenFilter(TaskFilter.COMPLETED) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
        DashboardCounterCard(
            label = "Vencidas",
            count = overdueCount,
            accentColor = if (overdueCount > 0) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            isHighlightedError = overdueCount > 0,
            onClick = { onOpenFilter(TaskFilter.OVERDUE) },
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        )
    }
}

@Composable
private fun DailyProgressCard(
    dueTodayTotalCount: Int,
    dueTodayCompletedCount: Int,
    completedTodayCount: Int,
    extraCompletedTodayCount: Int,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "dailyProgress",
    )
    val extendedColors = MaterialTheme.kronoColors
    val isFullyDone = (dueTodayTotalCount > 0 && dueTodayCompletedCount >= dueTodayTotalCount) ||
        (dueTodayTotalCount == 0 && completedTodayCount > 0)
    val ringColor = if (isFullyDone) {
        extendedColors.success
    } else {
        MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val baseCardColor = if (extendedColors.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val heroContainerColor by animateColorAsState(
        targetValue = if (isFullyDone) {
            lerp(baseCardColor, extendedColors.successContainer, 0.42f)
        } else {
            lerp(baseCardColor, MaterialTheme.colorScheme.primaryContainer, 0.28f)
        },
        label = "heroContainer",
    )
    val heroBorderColor by animateColorAsState(
        targetValue = if (isFullyDone) {
            extendedColors.success.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        },
        label = "heroBorder",
    )

    val headline = when {
        dueTodayTotalCount > 0 -> "$dueTodayCompletedCount de $dueTodayTotalCount de hoy"
        completedTodayCount > 0 -> "$completedTodayCount completadas hoy"
        else -> "Sin tareas programadas hoy"
    }
    val subtitle = when {
        dueTodayTotalCount > 0 && extraCompletedTodayCount > 0 ->
            "+$extraCompletedTodayCount extra completadas hoy"
        dueTodayTotalCount > 0 && isFullyDone ->
            "¡Excelente! Completaste todo lo programado para hoy."
        dueTodayTotalCount > 0 ->
            "Sigue avanzando en tus pendientes del día."
        completedTodayCount > 0 ->
            "Sin vencimientos pendientes para hoy."
        else ->
            "Agrega una tarea para planificar tu jornada."
    }
    val percentLabel = "${(animatedProgress * 100f).roundToInt()}%"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "Progreso diario $percentLabel. $headline. $subtitle"
            },
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = heroContainerColor),
        border = BorderStroke(1.dp, heroBorderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(KronoSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(KronoSpacing.lg),
        ) {
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke,
                    )
                    if (animatedProgress > 0f) {
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = stroke,
                        )
                    }
                }
                Text(
                    text = percentLabel,
                    style = KronoNumericTypography.timeMeta,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                ) {
                    Text(
                        text = "Progreso diario",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isFullyDone) {
                            extendedColors.success
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                    if (isFullyDone) {
                        Surface(
                            shape = CircleShape,
                            color = extendedColors.successContainer,
                            contentColor = extendedColors.onSuccessContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Al día",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DashboardCounterCard(
    label: String,
    count: Int,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isHighlightedError: Boolean = false,
) {
    val isDark = MaterialTheme.kronoColors.isDark
    val baseColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val containerColor = if (isHighlightedError) {
        lerp(baseColor, MaterialTheme.colorScheme.errorContainer, 0.50f)
    } else {
        baseColor
    }
    val borderColor = if (isHighlightedError) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.40f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 84.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label: $count. Toca para ver tareas."
            },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KronoSpacing.md, vertical = KronoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = count.toString(),
                style = KronoNumericTypography.kpiLarge,
                color = accentColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DashboardAllClearCard(
    onCreateTask: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(KronoSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
        ) {
            Icon(
                imageVector = Icons.Rounded.DoneAll,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.kronoColors.success,
            )
            Text(
                text = "Todo al día",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "No tienes tareas pendientes próximas. Crea una nueva para empezar a organizar tu día.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(KronoSpacing.xs))
            Button(
                onClick = onCreateTask,
                modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
            ) {
                Text("Crear tarea")
            }
        }
    }
}

private fun openAppNotificationSettings(context: Context, onFallback: () -> Unit) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    }
    runCatching { context.startActivity(intent) }.onFailure { onFallback() }
}

private fun openExactAlarmSettings(context: Context, onFallback: () -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            Uri.parse("package:${context.packageName}"),
        )
        runCatching { context.startActivity(intent) }.onFailure { onFallback() }
    } else {
        onFallback()
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
