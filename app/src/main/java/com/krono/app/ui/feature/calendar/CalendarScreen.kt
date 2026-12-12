package com.krono.app.ui.feature.calendar

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.usecase.calendar.CalendarGridGenerator
import com.krono.app.ui.components.KronoConfirmDialog
import com.krono.app.ui.components.KronoEmptyView
import com.krono.app.ui.components.KronoErrorView
import com.krono.app.ui.components.KronoLoadingView
import com.krono.app.ui.components.PostponeTaskSheet
import com.krono.app.ui.components.TaskCard
import com.krono.app.ui.theme.KronoSpacing
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private const val CALENDAR_PAGER_COUNT = 2400
private const val CALENDAR_INITIAL_PAGE = 1200

@Composable
fun CalendarRoute(
    onTaskClick: (Long) -> Unit,
    onCreateTaskForDate: (Long) -> Unit,
    onEditTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CalendarViewModel = hiltViewModel(),
    jumpToTodaySignal: Int = 0,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(jumpToTodaySignal) {
        if (jumpToTodaySignal > 0) {
            viewModel.onEvent(CalendarUiEvent.JumpToToday)
        }
    }

    val baseMonth = remember { YearMonth.from(uiState.selectedDate) }
    val baseWeekStart = remember(uiState.firstDayOfWeek) {
        DateTimeCalculator.startOfWeek(uiState.selectedDate, uiState.firstDayOfWeek)
    }

    val monthPagerState = rememberPagerState(
        initialPage = CALENDAR_INITIAL_PAGE,
        pageCount = { CALENDAR_PAGER_COUNT },
    )
    val weekPagerState = rememberPagerState(
        initialPage = CALENDAR_INITIAL_PAGE,
        pageCount = { CALENDAR_PAGER_COUNT },
    )

    // Keep visibleMonth in sync only when swipe settles (prevents mid-swipe Room re-queries)
    LaunchedEffect(monthPagerState.settledPage, uiState.viewMode) {
        if (uiState.viewMode == CalendarViewMode.MONTH) {
            val offset = (monthPagerState.settledPage - CALENDAR_INITIAL_PAGE).toLong()
            val targetMonth = baseMonth.plusMonths(offset)
            if (targetMonth != uiState.visibleMonth) {
                viewModel.onEvent(CalendarUiEvent.VisibleMonthChanged(targetMonth))
            }
        }
    }

    LaunchedEffect(weekPagerState.settledPage, uiState.viewMode, baseWeekStart) {
        if (uiState.viewMode == CalendarViewMode.WEEK) {
            val offset = (weekPagerState.settledPage - CALENDAR_INITIAL_PAGE).toLong()
            val anchorDate = baseWeekStart.plusWeeks(offset)
            val targetMonth = YearMonth.from(anchorDate)
            if (targetMonth != uiState.visibleMonth) {
                viewModel.onEvent(CalendarUiEvent.VisibleMonthChanged(targetMonth))
            }
        }
    }

    // Align target pager when toggling between Month and Week view modes
    LaunchedEffect(uiState.viewMode) {
        when (uiState.viewMode) {
            CalendarViewMode.MONTH -> {
                val monthDelta = ChronoUnit.MONTHS.between(baseMonth, YearMonth.from(uiState.selectedDate))
                val targetPage = (CALENDAR_INITIAL_PAGE + monthDelta.toInt())
                    .coerceIn(0, CALENDAR_PAGER_COUNT - 1)
                if (monthPagerState.currentPage != targetPage) {
                    monthPagerState.scrollToPage(targetPage)
                }
            }

            CalendarViewMode.WEEK -> {
                val selectedWeekStart = DateTimeCalculator.startOfWeek(
                    uiState.selectedDate,
                    uiState.firstDayOfWeek,
                )
                val weekDelta = ChronoUnit.WEEKS.between(baseWeekStart, selectedWeekStart)
                val targetPage = (CALENDAR_INITIAL_PAGE + weekDelta.toInt())
                    .coerceIn(0, CALENDAR_PAGER_COUNT - 1)
                if (weekPagerState.currentPage != targetPage) {
                    weekPagerState.scrollToPage(targetPage)
                }
            }
        }
    }

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is CalendarUiEffect.ShowSnackbar -> {
                        val result = snackbarHostState.showSnackbar(
                            message = effect.message,
                            actionLabel = effect.undoTaskId?.let { "Deshacer" },
                            duration = SnackbarDuration.Short,
                        )
                        if (result == SnackbarResult.ActionPerformed && effect.undoTaskId != null) {
                            viewModel.onEvent(CalendarUiEvent.UndoCompleteTask(effect.undoTaskId))
                        }
                    }

                    is CalendarUiEffect.ScrollToDate -> {
                        val monthDelta = ChronoUnit.MONTHS.between(
                            baseMonth,
                            YearMonth.from(effect.date),
                        )
                        val monthTarget = (CALENDAR_INITIAL_PAGE + monthDelta.toInt())
                            .coerceIn(0, CALENDAR_PAGER_COUNT - 1)
                        val weekDelta = ChronoUnit.WEEKS.between(
                            baseWeekStart,
                            DateTimeCalculator.startOfWeek(effect.date, uiState.firstDayOfWeek),
                        )
                        val weekTarget = (CALENDAR_INITIAL_PAGE + weekDelta.toInt())
                            .coerceIn(0, CALENDAR_PAGER_COUNT - 1)
                        when (uiState.viewMode) {
                            CalendarViewMode.MONTH -> monthPagerState.animateScrollToPage(monthTarget)
                            CalendarViewMode.WEEK -> weekPagerState.animateScrollToPage(weekTarget)
                        }
                    }
                }
            }
        }
    }

    CalendarScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        gridGenerator = viewModel.gridGenerator,
        baseMonth = baseMonth,
        baseWeekStart = baseWeekStart,
        monthPagerState = monthPagerState,
        weekPagerState = weekPagerState,
        onEvent = viewModel::onEvent,
        onTaskClick = onTaskClick,
        onCreateTaskForDate = onCreateTaskForDate,
        onEditTask = onEditTask,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    uiState: CalendarUiState,
    snackbarHostState: SnackbarHostState,
    gridGenerator: CalendarGridGenerator,
    baseMonth: YearMonth,
    baseWeekStart: java.time.LocalDate,
    monthPagerState: androidx.compose.foundation.pager.PagerState,
    weekPagerState: androidx.compose.foundation.pager.PagerState,
    onEvent: (CalendarUiEvent) -> Unit,
    onTaskClick: (Long) -> Unit,
    onCreateTaskForDate: (Long) -> Unit,
    onEditTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Text(
                        text = DateTimeFormatters.formatMonthYear(uiState.visibleMonth),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                actions = {
                    TextButton(
                        onClick = { onEvent(CalendarUiEvent.JumpToToday) },
                        modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                    ) {
                        Text("Hoy")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onCreateTaskForDate(uiState.selectedDate.toEpochDay()) },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Nueva tarea para el día seleccionado",
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KronoSpacing.lg, vertical = KronoSpacing.xs),
            ) {
                SegmentedButton(
                    selected = uiState.viewMode == CalendarViewMode.MONTH,
                    onClick = { onEvent(CalendarUiEvent.SelectViewMode(CalendarViewMode.MONTH)) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) {
                    Text("Mes")
                }
                SegmentedButton(
                    selected = uiState.viewMode == CalendarViewMode.WEEK,
                    onClick = { onEvent(CalendarUiEvent.SelectViewMode(CalendarViewMode.WEEK)) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) {
                    Text("Semana")
                }
            }

            WeekdayHeaderRow(
                firstDayOfWeek = uiState.firstDayOfWeek,
                gridGenerator = gridGenerator,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    ),
            ) {
                when (uiState.viewMode) {
                    CalendarViewMode.MONTH -> {
                        HorizontalPager(
                            state = monthPagerState,
                            modifier = Modifier.fillMaxWidth(),
                        ) { page ->
                            val offset = (page - CALENDAR_INITIAL_PAGE).toLong()
                            val pageMonth = remember(baseMonth, offset) {
                                baseMonth.plusMonths(offset)
                            }
                            MonthGrid(
                                yearMonth = pageMonth,
                                selectedDate = uiState.selectedDate,
                                today = uiState.today,
                                firstDayOfWeek = uiState.firstDayOfWeek,
                                daySummaries = uiState.daySummaries,
                                onDateSelected = { onEvent(CalendarUiEvent.SelectDate(it)) },
                                gridGenerator = gridGenerator,
                            )
                        }
                    }

                    CalendarViewMode.WEEK -> {
                        HorizontalPager(
                            state = weekPagerState,
                            modifier = Modifier.fillMaxWidth(),
                        ) { page ->
                            val offset = (page - CALENDAR_INITIAL_PAGE).toLong()
                            val pageAnchor = remember(baseWeekStart, offset) {
                                baseWeekStart.plusWeeks(offset)
                            }
                            WeekStrip(
                                anchorDate = pageAnchor,
                                selectedDate = uiState.selectedDate,
                                today = uiState.today,
                                firstDayOfWeek = uiState.firstDayOfWeek,
                                daySummaries = uiState.daySummaries,
                                onDateSelected = { onEvent(CalendarUiEvent.SelectDate(it)) },
                                gridGenerator = gridGenerator,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = KronoSpacing.xs),
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            // Selected Day Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = KronoSpacing.lg,
                        vertical = KronoSpacing.md,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = DateTimeFormatters.formatFullDate(uiState.selectedDate),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val count = uiState.selectedDateTasks.size
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = if (count == 1) "1 tarea" else "$count tareas",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                when {
                    uiState.isLoading -> {
                        KronoLoadingView(message = "Cargando día...")
                    }

                    uiState.errorMessage != null -> {
                        KronoErrorView(
                            title = "No se pudieron cargar las tareas",
                            message = uiState.errorMessage,
                            onRetry = { onEvent(CalendarUiEvent.Retry) },
                        )
                    }

                    uiState.selectedDateTasks.isEmpty() -> {
                        KronoEmptyView(
                            icon = Icons.Rounded.EventAvailable,
                            title = "Sin tareas para este día",
                            subtitle = "Agrega una tarea programada para el ${
                                DateTimeFormatters.formatShortDate(uiState.selectedDate)
                            }.",
                            actionLabel = "Añadir tarea",
                            onAction = { onCreateTaskForDate(uiState.selectedDate.toEpochDay()) },
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = KronoSpacing.lg,
                                end = KronoSpacing.lg,
                                bottom = 92.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
                        ) {
                            items(
                                items = uiState.selectedDateTasks,
                                key = { it.task.id },
                                contentType = { "calendar_task_card" },
                            ) { item ->
                                TaskCard(
                                    taskWithDetails = item,
                                    today = uiState.today,
                                    nowTime = uiState.nowTime,
                                    onToggleComplete = {
                                        onEvent(CalendarUiEvent.ToggleTaskCompletion(item))
                                    },
                                    onClick = { onTaskClick(item.task.id) },
                                    onPostpone = { onEvent(CalendarUiEvent.RequestPostpone(item)) },
                                    onEdit = { onEditTask(item.task.id) },
                                    onDelete = { onEvent(CalendarUiEvent.RequestDelete(item)) },
                                    modifier = Modifier.animateItem(),
                                )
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
                onEvent(CalendarUiEvent.ConfirmSnoozeReminder(pendingPostpone.task.id))
            },
            onRescheduleDue = { newDate, newTime ->
                onEvent(
                    CalendarUiEvent.ConfirmRescheduleTask(
                        taskId = pendingPostpone.task.id,
                        newDate = newDate,
                        newTime = newTime,
                    ),
                )
            },
            onDismiss = { onEvent(CalendarUiEvent.DismissPostpone) },
        )
    }

    val pendingDelete = uiState.taskPendingDelete
    if (pendingDelete != null) {
        KronoConfirmDialog(
            title = "Eliminar tarea",
            message = "Se eliminará \"${pendingDelete.task.title}\" junto con sus recordatorios programados.",
            confirmLabel = "Eliminar",
            onConfirm = { onEvent(CalendarUiEvent.ConfirmDelete) },
            onDismiss = { onEvent(CalendarUiEvent.DismissDelete) },
            icon = Icons.Rounded.DeleteOutline,
            isDestructive = true,
        )
    }
}
