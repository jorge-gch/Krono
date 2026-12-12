package com.krono.app.ui.feature.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskReminder
import com.krono.app.ui.components.CategoryChip
import com.krono.app.ui.components.KronoConfirmDialog
import com.krono.app.ui.components.KronoLoadingView
import com.krono.app.ui.components.semanticColor
import com.krono.app.ui.components.semanticContainerColor
import com.krono.app.ui.components.semanticOnContainerColor
import com.krono.app.ui.components.toIcon
import com.krono.app.ui.components.toSpanishLabel
import com.krono.app.ui.theme.KronoBottomSheetShape
import com.krono.app.ui.theme.KronoSpacing
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * Single-window bottom sheet host intended to be mounted inside a Navigation `dialog<TaskEditorRoute>`
 * with `DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)`.
 * Deliberately avoids nesting `ModalBottomSheet` inside a `dialog` to prevent double scrim and
 * Android 15 IME / predictive-back regressions.
 */
@Composable
fun TaskEditorDialogRoute(
    onSaved: (taskId: Long, requestNotificationPermission: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onManageCategories: () -> Unit,
    viewModel: TaskEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is TaskEditorUiEffect.Saved -> {
                        onSaved(effect.taskId, effect.requestNotificationPermission)
                    }

                    TaskEditorUiEffect.Dismissed -> onDismiss()
                    is TaskEditorUiEffect.ShowError -> Unit
                }
            }
        }
    }

    TaskEditorSheet(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onManageCategories = onManageCategories,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    uiState: TaskEditorUiState,
    onEvent: (TaskEditorUiEvent) -> Unit,
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val titleFocusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()

    BackHandler(enabled = !uiState.isSaving) {
        onEvent(TaskEditorUiEvent.RequestClose)
    }

    LaunchedEffect(uiState.isEditMode, uiState.isLoading) {
        if (!uiState.isEditMode && !uiState.isLoading && uiState.title.isEmpty()) {
            runCatching { titleFocusRequester.requestFocus() }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Single controlled scrim behind the sheet surface
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { onEvent(TaskEditorUiEvent.RequestClose) },
                ),
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = KronoSpacing.xl)
                .imePadding(),
            shape = KronoBottomSheetShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                // Visual drag handle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = KronoSpacing.md, bottom = KronoSpacing.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                }

                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = KronoSpacing.lg, end = KronoSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (uiState.isEditMode) "Editar tarea" else "Nueva tarea",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { onEvent(TaskEditorUiEvent.RequestClose) },
                        enabled = !uiState.isSaving,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar formulario",
                        )
                    }
                }

                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                    ) {
                        KronoLoadingView(message = "Cargando tarea...")
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                            .padding(horizontal = KronoSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(KronoSpacing.lg),
                    ) {
                        // Title & Description
                        Column(verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm)) {
                            OutlinedTextField(
                                value = uiState.title,
                                onValueChange = { onEvent(TaskEditorUiEvent.TitleChanged(it)) },
                                label = { Text("Título *") },
                                placeholder = { Text("¿Qué necesitas hacer?") },
                                isError = uiState.titleError != null,
                                supportingText = {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(uiState.titleError.orEmpty())
                                        Text("${uiState.title.length}/${Task.MAX_TITLE_LENGTH}")
                                    }
                                },
                                maxLines = 2,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(titleFocusRequester),
                            )

                            OutlinedTextField(
                                value = uiState.description,
                                onValueChange = { onEvent(TaskEditorUiEvent.DescriptionChanged(it)) },
                                label = { Text("Descripción (opcional)") },
                                placeholder = { Text("Añade notas o detalles clave...") },
                                isError = uiState.descriptionError != null,
                                supportingText = uiState.descriptionError?.let { error ->
                                    { Text(error) }
                                },
                                minLines = 2,
                                maxLines = 4,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        // Date & Time
                        Column(verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm)) {
                            EditorSectionLabel(text = "Fecha y hora")

                            val today = uiState.today
                            val tomorrow = today.plusDays(1)
                            val nextWeek = today.plusDays(7)
                            val customDueDate = uiState.dueDate?.takeIf {
                                it != today && it != tomorrow && it != nextWeek
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
                            ) {
                                FilterChip(
                                    selected = uiState.dueDate == today,
                                    onClick = { onEvent(TaskEditorUiEvent.DateSelected(today)) },
                                    label = { Text("Hoy") },
                                )
                                FilterChip(
                                    selected = uiState.dueDate == tomorrow,
                                    onClick = { onEvent(TaskEditorUiEvent.DateSelected(tomorrow)) },
                                    label = { Text("Mañana") },
                                )
                                FilterChip(
                                    selected = uiState.dueDate == nextWeek,
                                    onClick = { onEvent(TaskEditorUiEvent.DateSelected(nextWeek)) },
                                    label = { Text("Próx. semana") },
                                )
                                FilterChip(
                                    selected = customDueDate != null,
                                    onClick = { showDatePicker = true },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = {
                                        Text(
                                            if (customDueDate != null) {
                                                DateTimeFormatters.formatShortDate(customDueDate)
                                            } else {
                                                "Elegir fecha"
                                            },
                                        )
                                    },
                                )
                                if (uiState.dueDate != null) {
                                    AssistChip(
                                        onClick = { onEvent(TaskEditorUiEvent.DateSelected(null)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Quitar fecha",
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = { Text("Sin fecha") },
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                            ) {
                                FilterChip(
                                    selected = uiState.dueTime != null,
                                    onClick = { showTimePicker = true },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.AccessTime,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = {
                                        Text(
                                            uiState.dueTime?.let { DateTimeFormatters.formatTime(it) }
                                                ?: "Añadir hora",
                                        )
                                    },
                                )
                                if (uiState.dueTime != null) {
                                    TextButton(
                                        onClick = { onEvent(TaskEditorUiEvent.TimeSelected(null)) },
                                        modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                                    ) {
                                        Text("Quitar hora")
                                    }
                                }
                            }

                            if (uiState.hasAnyReminder && uiState.dueTime == null) {
                                Text(
                                    text = "Sin hora fija: los recordatorios usarán tu horario habitual (${
                                        DateTimeFormatters.formatTime(uiState.defaultReminderTime)
                                    }).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Priority
                        Column(verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm)) {
                            EditorSectionLabel(text = "Prioridad")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
                            ) {
                                TaskPriority.entries.forEach { priority ->
                                    val isSelected = uiState.priority == priority
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onEvent(TaskEditorUiEvent.PrioritySelected(priority)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = priority.toIcon(),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = priority.semanticColor(),
                                            )
                                        },
                                        label = { Text(priority.toSpanishLabel()) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = priority.semanticContainerColor(),
                                            selectedLabelColor = priority.semanticOnContainerColor(),
                                        ),
                                    )
                                }
                            }
                        }

                        // Category
                        Column(verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm)) {
                            EditorSectionLabel(text = "Categoría")
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                contentPadding = PaddingValues(end = KronoSpacing.sm),
                            ) {
                                items(
                                    items = uiState.categories,
                                    key = { it.id },
                                ) { category ->
                                    CategoryChip(
                                        name = category.name,
                                        colorHex = category.colorHex,
                                        selected = uiState.categoryId == category.id,
                                        onClick = {
                                            val nextId = if (uiState.categoryId == category.id) {
                                                null
                                            } else {
                                                category.id
                                            }
                                            onEvent(TaskEditorUiEvent.CategorySelected(nextId))
                                        },
                                    )
                                }
                                item(key = "add_category_shortcut") {
                                    AssistChip(
                                        onClick = onManageCategories,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = { Text("Nueva") },
                                    )
                                }
                            }
                        }

                        // Multiple Reminders & Persistence
                        Column(verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                EditorSectionLabel(text = "Recordatorios")
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
                            ) {
                                FilterChip(
                                    selected = uiState.includeAtDueReminder,
                                    onClick = { onEvent(TaskEditorUiEvent.ToggleAtDueReminder) },
                                    label = { Text("En la hora") },
                                )
                                TaskReminder.PRESET_BEFORE_OFFSETS.forEach { offset ->
                                    FilterChip(
                                        selected = offset in uiState.selectedBeforeOffsets,
                                        onClick = { onEvent(TaskEditorUiEvent.ToggleBeforeOffset(offset)) },
                                        label = { Text(formatBeforeOffsetLabel(offset)) },
                                    )
                                }
                            }

                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onEvent(TaskEditorUiEvent.TogglePersistentReminder) }
                                        .padding(
                                            horizontal = KronoSpacing.md,
                                            vertical = KronoSpacing.sm,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Repeat,
                                        contentDescription = null,
                                        tint = if (uiState.isPersistentReminder) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                    Spacer(modifier = Modifier.width(KronoSpacing.md))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                        ) {
                                            Text(
                                                text = "Recordatorio persistente",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (uiState.priority == TaskPriority.URGENT) {
                                                Text(
                                                    text = "Sugerido",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Repite el aviso hasta completar o posponer la tarea",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(KronoSpacing.sm))
                                    Switch(
                                        checked = uiState.isPersistentReminder,
                                        onCheckedChange = {
                                            onEvent(TaskEditorUiEvent.TogglePersistentReminder)
                                        },
                                    )
                                }
                            }
                        }

                        if (!uiState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }

                        Spacer(modifier = Modifier.height(KronoSpacing.xs))
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = KronoSpacing.lg,
                                vertical = KronoSpacing.md,
                            ),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { onEvent(TaskEditorUiEvent.RequestClose) },
                            enabled = !uiState.isSaving,
                            modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                        ) {
                            Text("Cancelar")
                        }
                        Spacer(modifier = Modifier.width(KronoSpacing.sm))
                        Button(
                            onClick = { onEvent(TaskEditorUiEvent.Save) },
                            enabled = !uiState.isSaving,
                            modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                        ) {
                            if (uiState.isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(KronoSpacing.sm))
                            }
                            Text(if (uiState.isEditMode) "Guardar cambios" else "Guardar tarea")
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val initialDate = uiState.dueDate ?: uiState.today
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            val localDate = Instant.ofEpochMilli(selectedMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            onEvent(TaskEditorUiEvent.DateSelected(localDate))
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                ) {
                    Text("Cancelar")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val initialTime = uiState.dueTime ?: uiState.defaultReminderTime
        val timePickerState = rememberTimePickerState(
            initialHour = initialTime.hour,
            initialMinute = initialTime.minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Hora de vencimiento",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEvent(
                            TaskEditorUiEvent.TimeSelected(
                                LocalTime.of(timePickerState.hour, timePickerState.minute),
                            ),
                        )
                        showTimePicker = false
                    },
                    modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showTimePicker = false },
                    modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                ) {
                    Text("Cancelar")
                }
            },
        )
    }

    if (uiState.showDiscardDialog) {
        KronoConfirmDialog(
            title = "¿Descartar cambios?",
            message = "Tienes cambios sin guardar en esta tarea. Si sales ahora se perderán.",
            confirmLabel = "Descartar",
            onConfirm = { onEvent(TaskEditorUiEvent.ConfirmDiscard) },
            onDismiss = { onEvent(TaskEditorUiEvent.DismissDiscardDialog) },
            isDestructive = true,
        )
    }
}

@Composable
private fun EditorSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun formatBeforeOffsetLabel(offsetMinutes: Int): String = when (offsetMinutes) {
    60 -> "1 hora antes"
    else -> "$offsetMinutes min antes"
}
