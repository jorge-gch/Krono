package com.krono.app.ui.feature.tasks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskReminder
import com.krono.app.ui.components.CategoryChip
import com.krono.app.ui.components.KronoConfirmDialog
import com.krono.app.ui.components.KronoEmptyView
import com.krono.app.ui.components.KronoErrorView
import com.krono.app.ui.components.KronoLoadingView
import com.krono.app.ui.components.PostponeTaskSheet
import com.krono.app.ui.components.PriorityBadge
import com.krono.app.ui.components.TaskCircularCheckbox
import com.krono.app.ui.theme.KronoAdaptiveContainer
import com.krono.app.ui.theme.KronoNumericTypography
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.kronoColors
import com.krono.app.ui.theme.kronoLayout
import java.time.Instant

@Composable
fun TaskDetailRoute(
    onNavigateBack: () -> Unit,
    onEditTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaskDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is TaskDetailUiEffect.ShowSnackbar -> {
                        snackbarHostState.showSnackbar(effect.message)
                    }

                    TaskDetailUiEffect.NavigateBack -> onNavigateBack()
                }
            }
        }
    }

    TaskDetailScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack,
        onEditTask = onEditTask,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDetailScreen(
    uiState: TaskDetailUiState,
    snackbarHostState: SnackbarHostState,
    onEvent: (TaskDetailUiEvent) -> Unit,
    onNavigateBack: () -> Unit,
    onEditTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val detail = uiState.taskWithDetails
    val task = detail?.task
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val layout = MaterialTheme.kronoLayout

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                title = {
                    Text(
                        text = "Detalle de tarea",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver",
                        )
                    }
                },
                actions = {
                    if (task != null) {
                        IconButton(onClick = { onEditTask(task.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Editar tarea",
                            )
                        }
                        IconButton(onClick = { onEvent(TaskDetailUiEvent.RequestDelete) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Eliminar tarea",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (task != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 2.dp,
                ) {
                    KronoAdaptiveContainer(maxWidth = layout.formMaxWidth) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(
                                    horizontal = layout.horizontalMargin,
                                    vertical = KronoSpacing.md,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                        ) {
                            if (!task.isCompleted) {
                                FilledTonalButton(
                                    onClick = { onEvent(TaskDetailUiEvent.OpenPostpone) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = KronoSpacing.minTouchTarget),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Snooze,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(KronoSpacing.sm))
                                    Text(
                                        text = "Posponer",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Button(
                                onClick = { onEvent(TaskDetailUiEvent.ToggleComplete) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = KronoSpacing.minTouchTarget),
                            ) {
                                Icon(
                                    imageVector = if (task.isCompleted) {
                                        Icons.Rounded.Replay
                                    } else {
                                        Icons.Rounded.CheckCircle
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(KronoSpacing.sm))
                                Text(
                                    text = if (task.isCompleted) "Reabrir" else "Completar",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        KronoAdaptiveContainer(
            maxWidth = layout.formMaxWidth,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            AnimatedContent(
                targetState = uiState,
                contentKey = { state ->
                    val stateDetail = state.taskWithDetails
                    when {
                        state.isLoading -> "loading"
                        state.errorMessage != null -> "error"
                        state.isNotFound || stateDetail?.task == null -> "notFound"
                        else -> "content"
                    }
                },
                transitionSpec = {
                    fadeIn(animationSpec = tween(200)) togetherWith
                        fadeOut(animationSpec = tween(150))
                },
                label = "taskDetailContent",
            ) { state ->
                val stateDetail = state.taskWithDetails
                val stateTask = stateDetail?.task
                when {
                    state.isLoading -> {
                        KronoLoadingView(message = "Cargando tarea...")
                    }

                    state.errorMessage != null -> {
                        KronoErrorView(
                            title = "No se pudo abrir la tarea",
                            message = state.errorMessage,
                            onRetry = { onEvent(TaskDetailUiEvent.Retry) },
                        )
                    }

                    state.isNotFound || stateDetail == null || stateTask == null -> {
                        KronoEmptyView(
                            icon = Icons.Rounded.EventBusy,
                            title = "Esta tarea ya no existe",
                            subtitle = "Es posible que haya sido eliminada o ya no esté disponible.",
                            actionLabel = "Volver",
                            onAction = onNavigateBack,
                        )
                    }

                    else -> {
                        val isOverdue = remember(
                            stateTask.status,
                            stateTask.dueDate,
                            stateTask.dueTime,
                            state.today,
                            state.nowTime,
                        ) {
                            DateTimeCalculator.isTaskOverdue(
                                status = stateTask.status,
                                dueDate = stateTask.dueDate,
                                dueTime = stateTask.dueTime,
                                nowDate = state.today,
                                nowTime = state.nowTime,
                            )
                        }
                        val cardColor = if (MaterialTheme.kronoColors.isDark) {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLowest
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    horizontal = layout.horizontalMargin,
                                    vertical = KronoSpacing.lg,
                                ),
                            verticalArrangement = Arrangement.spacedBy(KronoSpacing.md),
                        ) {
                            // Header Card
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = cardColor),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(KronoSpacing.lg),
                                    verticalArrangement = Arrangement.spacedBy(KronoSpacing.md),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
                                    ) {
                                        TaskCircularCheckbox(
                                            checked = stateTask.isCompleted,
                                            priority = stateTask.priority,
                                            onClick = { onEvent(TaskDetailUiEvent.ToggleComplete) },
                                        )
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(top = 8.dp),
                                        ) {
                                            Text(
                                                text = stateTask.title,
                                                style = MaterialTheme.typography.titleLarge,
                                                color = if (stateTask.isCompleted) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                textDecoration = if (stateTask.isCompleted) {
                                                    TextDecoration.LineThrough
                                                } else {
                                                    TextDecoration.None
                                                },
                                            )
                                            Spacer(modifier = Modifier.height(KronoSpacing.sm))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                                verticalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
                                            ) {
                                                StatusBadge(
                                                    isCompleted = stateTask.isCompleted,
                                                    isOverdue = isOverdue,
                                                )
                                                PriorityBadge(priority = stateTask.priority)
                                                stateDetail.category?.let { category ->
                                                    CategoryChip(
                                                        name = category.name,
                                                        colorHex = category.colorHex,
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (stateTask.description.isNotBlank()) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                        Text(
                                            text = stateTask.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            // Schedule Card
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = cardColor),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(KronoSpacing.lg),
                                    verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                ) {
                                    Text(
                                        text = "Programación",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.semantics { heading() },
                                    )

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = if (isOverdue) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                        )
                                        Text(
                                            text = stateTask.dueDate?.let { dueDate ->
                                                val datePart = DateTimeFormatters.formatFullDate(dueDate)
                                                val timePart = stateTask.dueTime?.let {
                                                    " · ${DateTimeFormatters.formatTime(it)}"
                                                }.orEmpty()
                                                "$datePart$timePart"
                                            } ?: "Sin fecha de vencimiento",
                                            style = KronoNumericTypography.timeMeta,
                                            color = if (isOverdue) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                    }

                                    stateTask.completedAtMillis?.let { completedAt ->
                                        val completedDateTime = Instant.ofEpochMilli(completedAt)
                                            .atZone(state.zoneId)
                                        Text(
                                            text = "Completada el ${
                                                DateTimeFormatters.formatMediumDate(completedDateTime.toLocalDate())
                                            } a las ${
                                                DateTimeFormatters.formatTime(completedDateTime.toLocalTime())
                                            }",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.kronoColors.success,
                                        )
                                    }

                                    stateTask.snoozedUntilEpochMillis?.let { snoozedMillis ->
                                        if (!stateTask.isCompleted) {
                                            val snoozedDateTime = Instant.ofEpochMilli(snoozedMillis)
                                                .atZone(state.zoneId)
                                            Text(
                                                text = "Aviso pospuesto hasta las ${
                                                    DateTimeFormatters.formatTime(snoozedDateTime.toLocalTime())
                                                }",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }

                            // Reminders Card
                            val visibleReminders = remember(stateDetail.reminders) {
                                stateDetail.reminders.filter { it.kind != ReminderKind.OVERDUE }
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = cardColor),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(KronoSpacing.lg),
                                    verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                    ) {
                                        Icon(
                                            imageVector = if (stateTask.isPersistentReminder) {
                                                Icons.Rounded.Repeat
                                            } else {
                                                Icons.Rounded.NotificationsActive
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "Recordatorios",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.semantics { heading() },
                                        )
                                    }

                                    if (visibleReminders.isEmpty()) {
                                        Text(
                                            text = "Sin recordatorios programados para esta tarea.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        visibleReminders.forEach { reminder ->
                                            ReminderRow(reminder = reminder)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showPostponeSheet && task != null) {
        PostponeTaskSheet(
            taskTitle = task.title,
            currentDueDate = task.dueDate,
            currentDueTime = task.dueTime,
            today = uiState.today,
            nowTime = uiState.nowTime,
            defaultReminderTime = uiState.defaultReminderTime,
            defaultSnoozeMinutes = uiState.defaultSnoozeMinutes,
            onSnoozeReminder = { onEvent(TaskDetailUiEvent.ConfirmSnoozeReminder) },
            onRescheduleDue = { newDate, newTime ->
                onEvent(TaskDetailUiEvent.ConfirmRescheduleDue(newDate, newTime))
            },
            onDismiss = { onEvent(TaskDetailUiEvent.DismissPostpone) },
        )
    }

    if (uiState.showDeleteDialog && task != null) {
        KronoConfirmDialog(
            title = "Eliminar tarea",
            message = "Se eliminará \"${task.title}\" junto con sus recordatorios programados.",
            confirmLabel = "Eliminar",
            onConfirm = { onEvent(TaskDetailUiEvent.ConfirmDelete) },
            onDismiss = { onEvent(TaskDetailUiEvent.DismissDelete) },
            icon = Icons.Rounded.DeleteOutline,
            isDestructive = true,
        )
    }
}

@Composable
private fun StatusBadge(
    isCompleted: Boolean,
    isOverdue: Boolean,
) {
    val extended = MaterialTheme.kronoColors
    val (label, container, content) = when {
        isCompleted -> Triple("Completada", extended.successContainer, extended.onSuccessContainer)
        isOverdue -> Triple(
            "Vencida",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
        )

        else -> Triple(
            "Pendiente",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = container,
        contentColor = content,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ReminderRow(reminder: TaskReminder) {
    val label = when (reminder.kind) {
        ReminderKind.AT_DUE -> if (reminder.isPersistent) {
            "En la hora (persistente · ${reminder.repeatCount}/${reminder.maxRepeats})"
        } else {
            "En la hora exacta"
        }

        ReminderKind.BEFORE_DUE -> when (reminder.offsetMinutes) {
            60 -> "1 hora antes"
            else -> "${reminder.offsetMinutes} min antes"
        }

        ReminderKind.OVERDUE -> "Aviso de tarea vencida"
    }
    val statusLabel = when (reminder.status) {
        ReminderStatus.SCHEDULED -> "Programado"
        ReminderStatus.FIRED -> "Enviado"
        ReminderStatus.DISMISSED -> "Descartado"
        ReminderStatus.CANCELLED -> "Cancelado"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = statusLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
