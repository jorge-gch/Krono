package com.krono.app.ui.feature.tasks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.krono.app.domain.model.TaskFilter
import com.krono.app.domain.model.TaskSortOrder
import com.krono.app.ui.components.KronoConfirmDialog
import com.krono.app.ui.components.KronoEmptyView
import com.krono.app.ui.components.KronoErrorView
import com.krono.app.ui.components.KronoTaskListSkeleton
import com.krono.app.ui.components.PostponeTaskSheet
import com.krono.app.ui.components.TaskCard
import com.krono.app.ui.theme.KronoAdaptiveContainer
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.kronoLayout

@Composable
fun TasksRoute(
    onTaskClick: (Long) -> Unit,
    onCreateTask: () -> Unit,
    onEditTask: (Long) -> Unit,
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    viewModel: TasksViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is TasksUiEffect.ShowSnackbar -> {
                        val result = snackbarHostState.showSnackbar(
                            message = effect.message,
                            actionLabel = effect.undoTaskId?.let { "Deshacer" },
                            duration = SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed && effect.undoTaskId != null) {
                            viewModel.onEvent(TasksUiEvent.UndoCompleteTask(effect.undoTaskId))
                        }
                    }
                }
            }
        }
    }

    TasksScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        listState = listState,
        onEvent = viewModel::onEvent,
        onTaskClick = onTaskClick,
        onCreateTask = onCreateTask,
        onEditTask = onEditTask,
        onManageCategories = onManageCategories,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    uiState: TasksUiState,
    snackbarHostState: SnackbarHostState,
    onEvent: (TasksUiEvent) -> Unit,
    onTaskClick: (Long) -> Unit,
    onCreateTask: () -> Unit,
    onEditTask: (Long) -> Unit,
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var hadSearchExpanded by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val searchButtonFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val layout = MaterialTheme.kronoLayout

    LaunchedEffect(uiState.isSearchExpanded) {
        if (uiState.isSearchExpanded) {
            hadSearchExpanded = true
            runCatching { searchFocusRequester.requestFocus() }
        } else if (hadSearchExpanded) {
            hadSearchExpanded = false
            runCatching { searchButtonFocusRequester.requestFocus() }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                title = {
                    if (uiState.isSearchExpanded) {
                        TextField(
                            value = uiState.searchQuery,
                            onValueChange = { onEvent(TasksUiEvent.SearchQueryChanged(it)) },
                            placeholder = { Text("Buscar tareas...") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { focusManager.clearFocus() },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocusRequester)
                                .onPreviewKeyEvent { event ->
                                    if (event.type == KeyEventType.KeyUp && event.key == Key.Escape) {
                                        onEvent(TasksUiEvent.ToggleSearch(false))
                                        true
                                    } else {
                                        false
                                    }
                                },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                        )
                    } else {
                        Text(
                            text = "Tareas",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                },
                actions = {
                    if (uiState.isSearchExpanded) {
                        IconButton(
                            onClick = { onEvent(TasksUiEvent.ToggleSearch(false)) },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar búsqueda",
                            )
                        }
                    } else {
                        IconButton(
                            onClick = { onEvent(TasksUiEvent.ToggleSearch(true)) },
                            modifier = Modifier.focusRequester(searchButtonFocusRequester),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Buscar tareas",
                            )
                        }
                        Box {
                            IconButton(onClick = { sortMenuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = "Ordenar tareas",
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                            ) {
                                TaskSortOrder.entries.forEach { order ->
                                    DropdownMenuItem(
                                        text = { Text(order.toSpanishLabel()) },
                                        trailingIcon = if (uiState.selectedSort == order) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            sortMenuExpanded = false
                                            onEvent(TasksUiEvent.SelectSort(order))
                                        },
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onManageCategories) {
                            Icon(
                                imageVector = Icons.Rounded.Category,
                                contentDescription = "Gestionar categorías",
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateTask,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Nueva tarea",
                )
            }
        },
    ) { innerPadding ->
        KronoAdaptiveContainer(
            maxWidth = layout.contentMaxWidth,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = layout.horizontalMargin),
                    horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                ) {
                    items(
                        items = TaskFilter.entries,
                        key = { it.name },
                    ) { filter ->
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { onEvent(TasksUiEvent.SelectFilter(filter)) },
                            label = { Text(filter.toSpanishLabel()) },
                        )
                    }
                }

                if (uiState.categories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = layout.horizontalMargin,
                                vertical = KronoSpacing.xs,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box {
                            val selectedCategory = uiState.selectedCategory
                            FilterChip(
                                selected = selectedCategory != null,
                                onClick = { categoryMenuExpanded = true },
                                leadingIcon = {
                                    if (selectedCategory != null) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(Color(selectedCategory.colorHex)),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.FilterList,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                },
                                label = {
                                    Text(selectedCategory?.name ?: "Todas las categorías")
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )

                            DropdownMenu(
                                expanded = categoryMenuExpanded,
                                onDismissRequest = { categoryMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Todas las categorías") },
                                    trailingIcon = if (uiState.selectedCategoryId == null) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        categoryMenuExpanded = false
                                        onEvent(TasksUiEvent.SelectCategory(null))
                                    },
                                )
                                uiState.categories.forEach { category ->
                                    DropdownMenuItem(
                                        text = { Text(category.name) },
                                        leadingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(category.colorHex)),
                                            )
                                        },
                                        trailingIcon = if (uiState.selectedCategoryId == category.id) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            categoryMenuExpanded = false
                                            onEvent(TasksUiEvent.SelectCategory(category.id))
                                        },
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Orden: ${uiState.selectedSort.toSpanishLabel()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (uiState.isSearchExpanded) Modifier.imePadding() else Modifier),
                ) {
                    AnimatedContent(
                        targetState = uiState,
                        contentKey = { state ->
                            when {
                                state.isLoading -> "loading"
                                state.errorMessage != null -> "error"
                                state.isEmpty -> "empty"
                                else -> "content"
                            }
                        },
                        transitionSpec = {
                            fadeIn(animationSpec = tween(200)) togetherWith
                                fadeOut(animationSpec = tween(150))
                        },
                        label = "tasksListContent",
                    ) { state ->
                        when {
                            state.isLoading -> {
                                KronoTaskListSkeleton(horizontalPadding = layout.horizontalMargin)
                            }

                            state.errorMessage != null -> {
                                KronoErrorView(
                                    title = "No se pudieron cargar las tareas",
                                    message = state.errorMessage,
                                    onRetry = { onEvent(TasksUiEvent.Retry) },
                                )
                            }

                            state.isEmpty -> {
                                val hasSearchOrCategory = state.searchQuery.isNotBlank() ||
                                    state.selectedCategoryId != null
                                val emptySpec = emptyStateFor(
                                    filter = state.selectedFilter,
                                    hasSearchOrCategory = hasSearchOrCategory,
                                )
                                KronoEmptyView(
                                    icon = emptySpec.icon,
                                    title = emptySpec.title,
                                    subtitle = emptySpec.subtitle,
                                    actionLabel = when {
                                        hasSearchOrCategory -> "Limpiar filtros"
                                        emptySpec.showCreateCta -> "Nueva tarea"
                                        else -> null
                                    },
                                    onAction = when {
                                        hasSearchOrCategory -> {
                                            {
                                                if (state.isSearchExpanded || state.searchQuery.isNotEmpty()) {
                                                    onEvent(TasksUiEvent.ToggleSearch(false))
                                                }
                                                onEvent(TasksUiEvent.SelectCategory(null))
                                            }
                                        }

                                        emptySpec.showCreateCta -> onCreateTask
                                        else -> null
                                    },
                                )
                            }

                            else -> {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = layout.horizontalMargin,
                                        end = layout.horizontalMargin,
                                        top = KronoSpacing.sm,
                                        bottom = 92.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                                ) {
                                    items(
                                        items = state.tasks,
                                        key = { it.task.id },
                                        contentType = { "task_card" },
                                    ) { item ->
                                        TaskCard(
                                            taskWithDetails = item,
                                            today = state.today,
                                            nowTime = state.nowTime,
                                            onToggleComplete = {
                                                onEvent(TasksUiEvent.ToggleTaskCompletion(item))
                                            },
                                            onClick = { onTaskClick(item.task.id) },
                                            onPostpone = {
                                                onEvent(TasksUiEvent.RequestPostpone(item))
                                            },
                                            onEdit = { onEditTask(item.task.id) },
                                            onDelete = {
                                                onEvent(TasksUiEvent.RequestDelete(item))
                                            },
                                            modifier = Modifier.animateItem(),
                                        )
                                    }
                                }
                            }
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
                onEvent(TasksUiEvent.ConfirmSnoozeReminder(pendingPostpone.task.id))
            },
            onRescheduleDue = { newDate, newTime ->
                onEvent(
                    TasksUiEvent.ConfirmRescheduleTask(
                        taskId = pendingPostpone.task.id,
                        newDate = newDate,
                        newTime = newTime,
                    ),
                )
            },
            onDismiss = { onEvent(TasksUiEvent.DismissPostpone) },
        )
    }

    val pendingDelete = uiState.taskPendingDelete
    if (pendingDelete != null) {
        KronoConfirmDialog(
            title = "Eliminar tarea",
            message = "Se eliminará \"${pendingDelete.task.title}\" junto con sus recordatorios programados.",
            confirmLabel = "Eliminar",
            onConfirm = { onEvent(TasksUiEvent.ConfirmDelete) },
            onDismiss = { onEvent(TasksUiEvent.DismissDelete) },
            icon = Icons.Rounded.DeleteOutline,
            isDestructive = true,
        )
    }
}

private data class EmptyFilterSpec(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val showCreateCta: Boolean,
)

private fun emptyStateFor(
    filter: TaskFilter,
    hasSearchOrCategory: Boolean,
): EmptyFilterSpec {
    if (hasSearchOrCategory) {
        return EmptyFilterSpec(
            icon = Icons.Rounded.SearchOff,
            title = "Sin coincidencias",
            subtitle = "Prueba con otro término de búsqueda o limpia el filtro de categoría.",
            showCreateCta = false,
        )
    }
    return when (filter) {
        TaskFilter.TODAY -> EmptyFilterSpec(
            icon = Icons.Rounded.EventAvailable,
            title = "Sin tareas para hoy",
            subtitle = "Aprovecha el día o agrega un nuevo pendiente con recordatorio.",
            showCreateCta = true,
        )

        TaskFilter.TOMORROW -> EmptyFilterSpec(
            icon = Icons.Rounded.EventAvailable,
            title = "Mañana está despejado",
            subtitle = "Aún no tienes actividades programadas para mañana.",
            showCreateCta = true,
        )

        TaskFilter.NEXT_7_DAYS -> EmptyFilterSpec(
            icon = Icons.Rounded.EventAvailable,
            title = "Sin pendientes esta semana",
            subtitle = "Organiza tus próximos 7 días creando nuevas tareas.",
            showCreateCta = true,
        )

        TaskFilter.ALL -> EmptyFilterSpec(
            icon = Icons.Rounded.Inbox,
            title = "Tu lista está vacía",
            subtitle = "Crea tu primera tarea con prioridad, categoría y recordatorios automáticos.",
            showCreateCta = true,
        )

        TaskFilter.PENDING -> EmptyFilterSpec(
            icon = Icons.Rounded.DoneAll,
            title = "Todo al día",
            subtitle = "No tienes tareas pendientes en este momento.",
            showCreateCta = true,
        )

        TaskFilter.COMPLETED -> EmptyFilterSpec(
            icon = Icons.Rounded.CheckCircleOutline,
            title = "Sin tareas completadas aún",
            subtitle = "Cuando completes tareas, aparecerán aquí en tu historial.",
            showCreateCta = false,
        )

        TaskFilter.OVERDUE -> EmptyFilterSpec(
            icon = Icons.Rounded.DoneAll,
            title = "Sin tareas vencidas",
            subtitle = "Excelente trabajo manteniendo tus fechas límite al día.",
            showCreateCta = false,
        )
    }
}

fun TaskFilter.toSpanishLabel(): String = when (this) {
    TaskFilter.TODAY -> "Hoy"
    TaskFilter.TOMORROW -> "Mañana"
    TaskFilter.NEXT_7_DAYS -> "Próximos 7 días"
    TaskFilter.ALL -> "Todas"
    TaskFilter.PENDING -> "Pendientes"
    TaskFilter.COMPLETED -> "Completadas"
    TaskFilter.OVERDUE -> "Vencidas"
}

fun TaskSortOrder.toSpanishLabel(): String = when (this) {
    TaskSortOrder.DUE_DATE -> "Fecha"
    TaskSortOrder.PRIORITY -> "Prioridad"
    TaskSortOrder.CATEGORY -> "Categoría"
}
