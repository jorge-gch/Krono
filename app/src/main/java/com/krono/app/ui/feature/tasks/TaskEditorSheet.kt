package com.krono.app.ui.feature.tasks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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
import com.krono.app.ui.theme.KronoAdaptiveContainer
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.kronoLayout
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * Full-screen modal task editor mounted inside `composable<TaskEditorRoute>` so IME insets,
 * vertical scrolling, edge-to-edge bars, and predictive back behave reliably across Android versions.
 */
@Composable
fun TaskEditorDialogRoute(
    onSaved: (taskId: Long, requestNotificationPermission: Boolean) -> Unit,
    onDismiss: () -> Unit,
    onManageCategories: () -> Unit,
    viewModel: TaskEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is TaskEditorUiEffect.Saved -> {
                        onSaved(effect.taskId, effect.requestNotificationPermission)
                    }

                    TaskEditorUiEffect.Dismissed -> onDismiss()
                    is TaskEditorUiEffect.ShowError -> {
                        snackbarHostState.showSnackbar(effect.message)
                    }
                }
            }
        }
    }

    TaskEditorSheet(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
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
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val titleFocusRequester = remember { FocusRequester() }
    val descriptionFocusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val layout = MaterialTheme.kronoLayout

    BackHandler(enabled = !uiState.isSaving) {
        onEvent(TaskEditorUiEvent.RequestClose)
    }

    LaunchedEffect(uiState.isEditMode, uiState.isLoading) {
        if (!uiState.isEditMode && !uiState.isLoading && uiState.title.isEmpty()) {
            runCatching { titleFocusRequester.requestFocus() }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                title = {
                    Text(
                        text = if (uiState.isEditMode) "Editar tarea" else "Nueva tarea",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = { onEvent(TaskEditorUiEvent.RequestClose) },
                        enabled = !uiState.isSaving,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar formulario",
                        )
                    }
                },
                actions = {
                    if (!uiState.isLoading) {
                        TextButton(
                            onClick = { onEvent(TaskEditorUiEvent.Save) },
                            enabled = !uiState.isSaving,
                            modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                        ) {
                            Text("Guardar")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        bottomBar = {
            if (!uiState.isLoading) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(
                                WindowInsets.navigationBars.union(WindowInsets.ime),
                            ),
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        KronoAdaptiveContainer(maxWidth = layout.formMaxWidth) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = layout.horizontalMargin,
                                        vertical = KronoSpacing.md,
                                    ),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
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
        },
    ) { innerPadding ->
        KronoAdaptiveContainer(
            maxWidth = layout.formMaxWidth,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            if (uiState.isLoading) {
                KronoLoadingView(
                    message = "Cargando tarea...",
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(
                            horizontal = layout.horizontalMargin,
                            vertical = KronoSpacing.md,
                        ),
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
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { runCatching { descriptionFocusRequester.requestFocus() } },
                            ),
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
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                            ),
                            minLines = 2,
                            maxLines = 4,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(descriptionFocusRequester),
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
                                        .toggleable(
                                            value = uiState.isPersistentReminder,
                                            role = Role.Switch,
                                            onValueChange = {
                                                onEvent(TaskEditorUiEvent.TogglePersistentReminder)
                                            },
                                        )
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
                                        onCheckedChange = null,
                                    )
                                }
                            }
                        }

                        if (!uiState.errorMessage.isNullOrBlank()) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.semantics {
                                    liveRegion = LiveRegionMode.Polite
                                },
                            )
                        }

                        Spacer(modifier = Modifier.height(KronoSpacing.xl))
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
        modifier = Modifier.semantics { heading() },
    )
}

private fun formatBeforeOffsetLabel(offsetMinutes: Int): String = when (offsetMinutes) {
    60 -> "1 hora antes"
    else -> "$offsetMinutes min antes"
}
