package com.krono.app.ui.feature.statistics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.domain.model.CategoryActivityStat
import com.krono.app.domain.model.DailyCompletionPoint
import com.krono.app.domain.model.StatisticsPeriod
import com.krono.app.domain.model.StatisticsSnapshot
import com.krono.app.domain.model.WeeklyCompletionPoint
import com.krono.app.ui.components.KronoEmptyView
import com.krono.app.ui.components.KronoErrorView
import com.krono.app.ui.components.KronoLoadingView
import com.krono.app.ui.theme.KronoAdaptiveContainer
import com.krono.app.ui.theme.KronoCategoryPalette
import com.krono.app.ui.theme.KronoNumericTypography
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.KronoTheme
import com.krono.app.ui.theme.KronoWindowWidthClass
import com.krono.app.ui.theme.kronoColors
import com.krono.app.ui.theme.kronoLayout
import java.time.LocalDate
import java.util.Locale

@Composable
fun StatisticsRoute(
    modifier: Modifier = Modifier,
    viewModel: StatisticsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    StatisticsScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    uiState: StatisticsUiState,
    onEvent: (StatisticsUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val layout = MaterialTheme.kronoLayout
    val fontScale = LocalConfiguration.current.fontScale
    val isLargeFont = fontScale >= 1.35f
    val useTwoColumns = layout.widthClass == KronoWindowWidthClass.EXPANDED && !isLargeFont

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                title = {
                    Text(
                        text = "Estadísticas",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                actions = {
                    if (!uiState.isCurrentPeriod) {
                        TextButton(
                            onClick = { onEvent(StatisticsUiEvent.ResetToCurrentPeriod) },
                            modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Today,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(KronoSpacing.xs))
                            Text(text = "Actual")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        KronoAdaptiveContainer(
            maxWidth = layout.contentMaxWidth,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            AnimatedContent(
                targetState = uiState,
                contentKey = { state ->
                    when {
                        state.isLoading && state.snapshot == null -> "loading"
                        state.errorMessage != null && state.snapshot == null -> "error"
                        state.isEmpty -> "empty"
                        else -> "content"
                    }
                },
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith
                        fadeOut(animationSpec = tween(160))
                },
                label = "statisticsContent",
            ) { state ->
                when {
                    state.isLoading && state.snapshot == null -> {
                        KronoLoadingView(message = "Calculando estadísticas...")
                    }

                    state.errorMessage != null && state.snapshot == null -> {
                        KronoErrorView(
                            title = "No se pudieron cargar las estadísticas",
                            message = state.errorMessage,
                            onRetry = { onEvent(StatisticsUiEvent.Retry) },
                        )
                    }

                    state.isEmpty -> {
                        KronoEmptyView(
                            icon = Icons.Rounded.BarChart,
                            title = "Aún no hay estadísticas",
                            subtitle = "Crea o completa tus primeras tareas para seguir tu cumplimiento, racha diaria y actividad por categoría.",
                        )
                    }

                    else -> {
                        val snapshot = state.snapshot ?: return@AnimatedContent
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = layout.horizontalMargin,
                                end = layout.horizontalMargin,
                                top = KronoSpacing.sm,
                                bottom = KronoSpacing.xxl,
                            ),
                            verticalArrangement = Arrangement.spacedBy(KronoSpacing.md),
                        ) {
                            item(key = "period_controls") {
                                PeriodControlSection(
                                    selectedPeriod = state.selectedPeriod,
                                    periodStart = snapshot.periodStart,
                                    periodEnd = snapshot.periodEnd,
                                    isCurrentPeriod = state.isCurrentPeriod,
                                    canGoNext = state.canGoNext,
                                    onSelectPeriod = { onEvent(StatisticsUiEvent.SelectPeriod(it)) },
                                    onPreviousPeriod = { onEvent(StatisticsUiEvent.PreviousPeriod) },
                                    onNextPeriod = { onEvent(StatisticsUiEvent.NextPeriod) },
                                )
                            }

                            if (useTwoColumns) {
                                item(key = "overview_row_expanded") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(KronoSpacing.md),
                                    ) {
                                        ComplianceOverviewCard(
                                            snapshot = snapshot,
                                            completionPercentLabel = state.completionPercentLabel,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                        PendingVsCompletedCard(
                                            snapshot = snapshot,
                                            isLargeFont = isLargeFont,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                    }
                                }
                            } else {
                                item(key = "compliance_card") {
                                    ComplianceOverviewCard(
                                        snapshot = snapshot,
                                        completionPercentLabel = state.completionPercentLabel,
                                    )
                                }

                                item(key = "pending_vs_completed") {
                                    PendingVsCompletedCard(
                                        snapshot = snapshot,
                                        isLargeFont = isLargeFont,
                                    )
                                }
                            }

                            item(key = "streak_and_average") {
                                StreakAndAverageRow(
                                    streakDays = snapshot.currentStreakDays,
                                    averagePerDay = snapshot.averageCompletedPerDay,
                                    isLargeFont = isLargeFont,
                                )
                            }

                            if (useTwoColumns) {
                                item(key = "charts_row_expanded") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(KronoSpacing.md),
                                    ) {
                                        StatisticsSectionCard(
                                            title = "Completadas por día",
                                            subtitle = if (state.selectedPeriod == StatisticsPeriod.WEEK) {
                                                "Distribución diaria de la semana"
                                            } else {
                                                "Actividad diaria en bloque de 30 días"
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        ) {
                                            DailyCompletionsBarChart(
                                                points = snapshot.dailyCompletions,
                                                today = state.today,
                                                selectedIndex = state.selectedDayIndex,
                                                onSelectIndex = { idx ->
                                                    onEvent(StatisticsUiEvent.SelectDayPoint(idx))
                                                },
                                            )
                                        }
                                        StatisticsSectionCard(
                                            title = "Evolución semanal",
                                            subtitle = "Últimas ${snapshot.weeklyCompletions.size} semanas hasta el rango seleccionado",
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        ) {
                                            WeeklyEvolutionChart(
                                                points = snapshot.weeklyCompletions,
                                                selectedIndex = state.selectedWeekIndex,
                                                onSelectIndex = { idx ->
                                                    onEvent(StatisticsUiEvent.SelectWeekPoint(idx))
                                                },
                                            )
                                        }
                                    }
                                }
                            } else {
                                item(key = "daily_chart") {
                                    StatisticsSectionCard(
                                        title = "Completadas por día",
                                        subtitle = if (state.selectedPeriod == StatisticsPeriod.WEEK) {
                                            "Distribución diaria de la semana"
                                        } else {
                                            "Actividad diaria en bloque de 30 días"
                                        },
                                    ) {
                                        DailyCompletionsBarChart(
                                            points = snapshot.dailyCompletions,
                                            today = state.today,
                                            selectedIndex = state.selectedDayIndex,
                                            onSelectIndex = { idx ->
                                                onEvent(StatisticsUiEvent.SelectDayPoint(idx))
                                            },
                                        )
                                    }
                                }

                                item(key = "weekly_chart") {
                                    StatisticsSectionCard(
                                        title = "Evolución semanal",
                                        subtitle = "Últimas ${snapshot.weeklyCompletions.size} semanas hasta el rango seleccionado",
                                    ) {
                                        WeeklyEvolutionChart(
                                            points = snapshot.weeklyCompletions,
                                            selectedIndex = state.selectedWeekIndex,
                                            onSelectIndex = { idx ->
                                                onEvent(StatisticsUiEvent.SelectWeekPoint(idx))
                                            },
                                        )
                                    }
                                }
                            }

                            item(key = "category_activity") {
                                StatisticsSectionCard(
                                    title = "Categorías con más actividad",
                                    subtitle = "Distribución acumulada entre tareas completadas y pendientes",
                                ) {
                                    CategoryActivityList(categories = snapshot.categoryStats)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodControlSection(
    selectedPeriod: StatisticsPeriod,
    periodStart: LocalDate,
    periodEnd: LocalDate,
    isCurrentPeriod: Boolean,
    canGoNext: Boolean,
    onSelectPeriod: (StatisticsPeriod) -> Unit,
    onPreviousPeriod: () -> Unit,
    onNextPeriod: () -> Unit,
) {
    val periods = StatisticsPeriod.entries
    Column(verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            periods.forEachIndexed { index, period ->
                SegmentedButton(
                    selected = selectedPeriod == period,
                    onClick = { onSelectPeriod(period) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = periods.size),
                    label = {
                        Text(
                            text = when (period) {
                                StatisticsPeriod.WEEK -> "Esta semana"
                                StatisticsPeriod.MONTH_30_DAYS -> "Últimos 30 días"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }

        StatisticsCardSurface {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KronoSpacing.xs, vertical = KronoSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPreviousPeriod) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Período anterior",
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = formatDateRangeLabel(periodStart, periodEnd),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val subtitle = when {
                        isCurrentPeriod && selectedPeriod == StatisticsPeriod.WEEK -> "Semana actual"
                        isCurrentPeriod && selectedPeriod == StatisticsPeriod.MONTH_30_DAYS -> "Últimos 30 días"
                        else -> "Período anterior"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(
                    onClick = onNextPeriod,
                    enabled = canGoNext,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Período siguiente",
                    )
                }
            }
        }
    }
}

@Composable
private fun ComplianceOverviewCard(
    snapshot: StatisticsSnapshot,
    completionPercentLabel: String,
    modifier: Modifier = Modifier,
) {
    val denominator = snapshot.completedInPeriod + snapshot.pendingDueInPeriod
    val accessibilityText = if (snapshot.completionRate == null) {
        "Cumplimiento: sin actividad en este período"
    } else {
        "Cumplimiento: $completionPercentLabel. ${snapshot.completedInPeriod} completadas de $denominator tareas en este período."
    }

    val extendedColors = MaterialTheme.kronoColors
    val baseContainer = if (extendedColors.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val heroContainer = if ((snapshot.completionRate ?: 0f) >= 0.75f) {
        lerp(baseContainer, extendedColors.successContainer, 0.35f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val heroBorder = if ((snapshot.completionRate ?: 0f) >= 0.75f) {
        extendedColors.success.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityText
            },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = heroContainer),
        border = BorderStroke(1.dp, heroBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(KronoSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ComplianceRing(completionRate = snapshot.completionRate)

            Spacer(modifier = Modifier.width(KronoSpacing.lg))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
            ) {
                Text(
                    text = "Cumplimiento",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )

                if (snapshot.completionRate == null) {
                    Text(
                        text = "Sin actividad en este período",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "${snapshot.completedInPeriod} completadas de $denominator en el período",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (snapshot.overdueCount > 0) {
                    Surface(
                        shape = MaterialTheme.shapes.extraSmall,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.padding(top = KronoSpacing.xs),
                    ) {
                        val overdueWord = if (snapshot.overdueCount == 1) "vencida" else "vencidas"
                        Text(
                            text = "${snapshot.overdueCount} $overdueWord actualmente",
                            style = KronoNumericTypography.chartAxis,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingVsCompletedCard(
    snapshot: StatisticsSnapshot,
    modifier: Modifier = Modifier,
    isLargeFont: Boolean = false,
) {
    val hasPeriodItems = snapshot.completedInPeriod + snapshot.pendingDueInPeriod > 0
    val barCompleted = if (hasPeriodItems) snapshot.completedInPeriod else snapshot.totalCompletedCount
    val barPending = if (hasPeriodItems) snapshot.pendingDueInPeriod else snapshot.totalPendingCount
    val comparisonScopeLabel = if (hasPeriodItems) {
        "Proporción en el período seleccionado"
    } else {
        "Balance general de tareas"
    }

    StatisticsSectionCard(
        title = "Pendientes vs Completadas",
        subtitle = comparisonScopeLabel,
        modifier = modifier,
    ) {
        SegmentedStatusBar(
            completedCount = barCompleted,
            pendingCount = barPending,
        )

        Spacer(modifier = Modifier.height(KronoSpacing.md))

        if (isLargeFont) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
            ) {
                StatusMetricColumn(
                    label = "Completadas",
                    value = snapshot.completedInPeriod,
                    sublabel = "Total: ${snapshot.totalCompletedCount}",
                    dotColor = MaterialTheme.kronoColors.success,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
                StatusMetricColumn(
                    label = "Pendientes",
                    value = snapshot.pendingDueInPeriod,
                    sublabel = "Activas: ${snapshot.totalPendingCount}",
                    dotColor = MaterialTheme.colorScheme.primary,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
                StatusMetricColumn(
                    label = "Vencidas",
                    value = snapshot.overdueCount,
                    sublabel = "Pendientes hoy",
                    dotColor = MaterialTheme.colorScheme.error,
                    valueColor = if (snapshot.overdueCount > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
            ) {
                StatusMetricColumn(
                    label = "Completadas",
                    value = snapshot.completedInPeriod,
                    sublabel = "Total: ${snapshot.totalCompletedCount}",
                    dotColor = MaterialTheme.kronoColors.success,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                StatusMetricColumn(
                    label = "Pendientes",
                    value = snapshot.pendingDueInPeriod,
                    sublabel = "Activas: ${snapshot.totalPendingCount}",
                    dotColor = MaterialTheme.colorScheme.primary,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                StatusMetricColumn(
                    label = "Vencidas",
                    value = snapshot.overdueCount,
                    sublabel = "Pendientes hoy",
                    dotColor = MaterialTheme.colorScheme.error,
                    valueColor = if (snapshot.overdueCount > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun StatusMetricColumn(
    label: String,
    value: Int,
    sublabel: String,
    dotColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(KronoSpacing.md)
            .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = value.toString(),
            style = KronoNumericTypography.kpiMedium,
            color = valueColor,
        )
        Text(
            text = sublabel,
            style = KronoNumericTypography.chartAxis,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StreakAndAverageRow(
    streakDays: Int,
    averagePerDay: Float,
    isLargeFont: Boolean = false,
) {
    val streakUnit = if (streakDays == 1) "día" else "días"
    val formattedAverage = String.format(Locale("es", "ES"), "%.1f", averagePerDay)

    if (isLargeFont) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(KronoSpacing.md),
        ) {
            MiniKpiCard(
                icon = Icons.Rounded.LocalFireDepartment,
                iconTint = MaterialTheme.kronoColors.warning,
                iconContainer = MaterialTheme.kronoColors.warningContainer,
                title = "Racha actual",
                value = "$streakDays $streakUnit",
                subtitle = if (streakDays > 0) "Días seguidos completando" else "Completa una tarea hoy",
                modifier = Modifier.fillMaxWidth(),
            )
            MiniKpiCard(
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                iconTint = MaterialTheme.colorScheme.primary,
                iconContainer = MaterialTheme.colorScheme.primaryContainer,
                title = "Promedio diario",
                value = formattedAverage,
                subtitle = "Completadas por día",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(KronoSpacing.md),
        ) {
            MiniKpiCard(
                icon = Icons.Rounded.LocalFireDepartment,
                iconTint = MaterialTheme.kronoColors.warning,
                iconContainer = MaterialTheme.kronoColors.warningContainer,
                title = "Racha actual",
                value = "$streakDays $streakUnit",
                subtitle = if (streakDays > 0) "Días seguidos completando" else "Completa una tarea hoy",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
            MiniKpiCard(
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                iconTint = MaterialTheme.colorScheme.primary,
                iconContainer = MaterialTheme.colorScheme.primaryContainer,
                title = "Promedio diario",
                value = formattedAverage,
                subtitle = "Completadas por día",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun MiniKpiCard(
    icon: ImageVector,
    iconTint: Color,
    iconContainer: Color,
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
) {
    StatisticsCardSurface(
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(KronoSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(iconContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = iconTint,
                )
            }
            Spacer(modifier = Modifier.height(KronoSpacing.xs))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = KronoNumericTypography.kpiLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatisticsSectionCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    StatisticsCardSurface(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(KronoSpacing.lg),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(KronoSpacing.md))
            content()
        }
    }
}

@Composable
private fun StatisticsCardSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val isDark = MaterialTheme.kronoColors.isDark
    val containerColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        content()
    }
}

private fun formatDateRangeLabel(start: LocalDate, end: LocalDate): String {
    return if (start.year == end.year) {
        "${DateTimeFormatters.formatShortDate(start)} - ${DateTimeFormatters.formatShortDate(end)}"
    } else {
        "${DateTimeFormatters.formatMediumDate(start)} - ${DateTimeFormatters.formatMediumDate(end)}"
    }
}

@PreviewLightDark
@Composable
private fun StatisticsScreenContentPreview() {
    val today = LocalDate.of(2026, 12, 11)
    val weekStart = LocalDate.of(2026, 12, 7)
    val snapshot = StatisticsSnapshot(
        period = StatisticsPeriod.WEEK,
        periodStart = weekStart,
        periodEnd = weekStart.plusDays(6),
        completedInPeriod = 9,
        pendingDueInPeriod = 3,
        overdueCount = 1,
        totalPendingCount = 6,
        totalCompletedCount = 28,
        completionRate = 0.75f,
        averageCompletedPerDay = 1.3f,
        currentStreakDays = 4,
        dailyCompletions = listOf(
            DailyCompletionPoint(weekStart, 2),
            DailyCompletionPoint(weekStart.plusDays(1), 1),
            DailyCompletionPoint(weekStart.plusDays(2), 3),
            DailyCompletionPoint(weekStart.plusDays(3), 0),
            DailyCompletionPoint(weekStart.plusDays(4), 3),
            DailyCompletionPoint(weekStart.plusDays(5), 0),
            DailyCompletionPoint(weekStart.plusDays(6), 0),
        ),
        weeklyCompletions = listOf(
            WeeklyCompletionPoint(weekStart.minusWeeks(5), 4),
            WeeklyCompletionPoint(weekStart.minusWeeks(4), 6),
            WeeklyCompletionPoint(weekStart.minusWeeks(3), 5),
            WeeklyCompletionPoint(weekStart.minusWeeks(2), 8),
            WeeklyCompletionPoint(weekStart.minusWeeks(1), 7),
            WeeklyCompletionPoint(weekStart, 9),
        ),
        categoryStats = listOf(
            CategoryActivityStat(
                categoryId = 1L,
                categoryName = "Trabajo",
                colorHex = KronoCategoryPalette.WORK_ARGB,
                iconName = "work",
                totalCount = 16,
                completedCount = 12,
                pendingCount = 4,
                shareOfActivity = 0.47f,
            ),
            CategoryActivityStat(
                categoryId = 2L,
                categoryName = "Universidad",
                colorHex = KronoCategoryPalette.UNIVERSITY_ARGB,
                iconName = "school",
                totalCount = 10,
                completedCount = 8,
                pendingCount = 2,
                shareOfActivity = 0.29f,
            ),
            CategoryActivityStat(
                categoryId = 3L,
                categoryName = "Salud",
                colorHex = KronoCategoryPalette.HEALTH_ARGB,
                iconName = "favorite",
                totalCount = 8,
                completedCount = 8,
                pendingCount = 0,
                shareOfActivity = 0.24f,
            ),
        ),
    )

    KronoTheme {
        Surface {
            StatisticsScreen(
                uiState = StatisticsUiState(
                    isLoading = false,
                    selectedPeriod = StatisticsPeriod.WEEK,
                    today = today,
                    canGoNext = false,
                    isCurrentPeriod = true,
                    snapshot = snapshot,
                    selectedDayIndex = 2,
                ),
                onEvent = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun StatisticsScreenZeroInPeriodPreview() {
    val today = LocalDate.of(2026, 12, 11)
    val start = LocalDate.of(2026, 11, 30)
    KronoTheme {
        Surface {
            StatisticsScreen(
                uiState = StatisticsUiState(
                    isLoading = false,
                    selectedPeriod = StatisticsPeriod.WEEK,
                    today = today,
                    canGoNext = true,
                    isCurrentPeriod = false,
                    snapshot = StatisticsSnapshot(
                        period = StatisticsPeriod.WEEK,
                        periodStart = start,
                        periodEnd = start.plusDays(6),
                        completedInPeriod = 0,
                        pendingDueInPeriod = 0,
                        overdueCount = 0,
                        totalPendingCount = 2,
                        totalCompletedCount = 3,
                        completionRate = null,
                        averageCompletedPerDay = 0f,
                        currentStreakDays = 0,
                        dailyCompletions = (0L..6L).map { DailyCompletionPoint(start.plusDays(it), 0) },
                        weeklyCompletions = (5L downTo 0L).map {
                            WeeklyCompletionPoint(start.minusWeeks(it), 0)
                        },
                        categoryStats = emptyList(),
                    ),
                ),
                onEvent = {},
            )
        }
    }
}
