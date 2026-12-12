package com.krono.app.ui.feature.tasks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.style.TextDecoration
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
import com.krono.app.ui.theme.KronoNumericTypography
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.kronoColors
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Text(
                        text = "Detalle de tarea",
                        style = MaterialTheme.typography.titleLarge,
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = KronoSpacing.lg, vertical = KronoSpacing.md),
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
                                Text("Posponer")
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
                            Text(if (task.isCompleted) "Reabrir" else "Completar")
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                KronoLoadingView(
                    message = "Cargando tarea...",
                    modifier = Modifier.padding(innerPadding),
                )
            }

            uiState.errorMessage != null -> {
                KronoErrorView(
                    title = "No se pudo abrir la tarea",
                    message = uiState.errorMessage,
                    onRetry = { onEvent(TaskDetailUiEvent.Retry) },
                    modifier = Modifier.padding(innerPadding),
                )
            }

            uiState.isNotFound || detail == null || task == null -> {
                KronoEmptyView(
                    icon = Icons.Rounded.EventBusy,
                    title = "Esta tarea ya no existe",
                    subtitle = "Es posible que haya sido eliminada o ya no esté disponible.",
                    actionLabel = "Volver",
                    onAction = onNavigateBack,
                    modifier = Modifier.padding(innerPadding),
                )
            }

            else -> {
                val isOverdue = remember(task.status, task.dueDate, task.dueTime, uiState.today, uiState.nowTime) {
                    DateTimeCalculator.isTaskOverdue(
                        status = task.status,
                        dueDate = task.dueDate,
                        dueTime = task.dueTime,
                        nowDate = uiState.today,
                        nowTime = uiState.nowTime,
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
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(KronoSpacing.lg),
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
                                    checked = task.isCompleted,
                                    priority = task.priority,
                                    onClick = { onEvent(TaskDetailUiEvent.ToggleComplete) },
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(top = 8.dp),
                                ) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (task.isCompleted) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        textDecoration = if (task.isCompleted) {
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
                                            isCompleted = task.isCompleted,
                                            isOverdue = isOverdue,
                                        )
                                        PriorityBadge(priority = task.priority)
                                        detail.category?.let { category ->
                                            CategoryChip(
                                                name = category.name,
                                                colorHex = category.colorHex,
                                            )
                                        }
                                    }
                                }
                            }

                            if (task.description.isNotBlank()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = task.description,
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
                                    text = task.dueDate?.let { dueDate ->
                                        val datePart = DateTimeFormatters.formatFullDate(dueDate)
                                        val timePart = task.dueTime?.let {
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

                            task.completedAtMillis?.let { completedAt ->
                                val completedDateTime = Instant.ofEpochMilli(completedAt)
                                    .atZone(uiState.zoneId)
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

                            task.snoozedUntilEpochMillis?.let { snoozedMillis ->
                                if (!task.isCompleted) {
                                    val snoozedDateTime = Instant.ofEpochMilli(snoozedMillis)
                                        .atZone(uiState.zoneId)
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
                    val visibleReminders = remember(detail.reminders) {
                        detail.reminders.filter { it.kind != ReminderKind.OVERDUE }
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
                                    imageVector = if (task.isPersistentReminder) {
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
