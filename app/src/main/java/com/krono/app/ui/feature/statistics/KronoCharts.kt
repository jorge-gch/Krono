package com.krono.app.ui.feature.statistics

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.domain.model.CategoryActivityStat
import com.krono.app.domain.model.DailyCompletionPoint
import com.krono.app.domain.model.WeeklyCompletionPoint
import com.krono.app.ui.components.CategoryIconMapper
import com.krono.app.ui.theme.KronoCategoryPalette
import com.krono.app.ui.theme.KronoNumericTypography
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.kronoColors
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun ComplianceRing(
    completionRate: Float?,
    modifier: Modifier = Modifier,
    ringSize: Dp = 112.dp,
    strokeWidth: Dp = 12.dp,
) {
    val targetProgress = completionRate?.coerceIn(0f, 1f) ?: 0f
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 650),
        label = "complianceRingProgress",
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val extendedColors = MaterialTheme.kronoColors
    val progressColor = when {
        completionRate == null -> trackColor
        completionRate >= 0.75f -> extendedColors.success
        completionRate >= 0.40f -> MaterialTheme.colorScheme.primary
        else -> extendedColors.warning
    }
    val label = completionRate?.let { "${(it * 100f).roundToInt()}%" } ?: "—"

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(
                width = (size.width - strokePx).coerceAtLeast(0f),
                height = (size.height - strokePx).coerceAtLeast(0f),
            )
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            if (animatedProgress > 0f) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Text(
            text = label,
            style = KronoNumericTypography.kpiLarge,
            color = if (completionRate == null) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@Composable
fun SegmentedStatusBar(
    completedCount: Int,
    pendingCount: Int,
    modifier: Modifier = Modifier,
    height: Dp = 12.dp,
) {
    val total = completedCount + pendingCount
    val targetCompletedFraction = if (total > 0) {
        completedCount.toFloat() / total.toFloat()
    } else {
        0f
    }
    val animatedCompletedFraction by animateFloatAsState(
        targetValue = targetCompletedFraction,
        animationSpec = tween(durationMillis = 550),
        label = "segmentedCompletedFraction",
    )

    val completedColor = MaterialTheme.kronoColors.success
    val pendingColor = MaterialTheme.colorScheme.primary
    val emptyTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        if (total <= 0) {
            drawRoundRect(
                color = emptyTrackColor,
                cornerRadius = corner,
            )
            return@Canvas
        }

        val gapPx = if (completedCount > 0 && pendingCount > 0) 3.dp.toPx() else 0f
        val availableWidth = (size.width - gapPx).coerceAtLeast(0f)
        val completedWidth = (availableWidth * animatedCompletedFraction).coerceIn(0f, availableWidth)
        val pendingWidth = (availableWidth - completedWidth).coerceAtLeast(0f)

        if (completedWidth > 0f) {
            drawRoundRect(
                color = completedColor,
                topLeft = Offset.Zero,
                size = Size(completedWidth, size.height),
                cornerRadius = corner,
            )
        }
        if (pendingWidth > 0f) {
            val startX = if (completedWidth > 0f) completedWidth + gapPx else 0f
            drawRoundRect(
                color = pendingColor,
                topLeft = Offset(startX, 0f),
                size = Size(pendingWidth, size.height),
                cornerRadius = corner,
            )
        }
    }
}

@Composable
fun DailyCompletionsBarChart(
    points: List<DailyCompletionPoint>,
    today: LocalDate,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return

    val maxRaw = remember(points) { points.maxOfOrNull { it.completedCount } ?: 0 }
    val yAxisMax = remember(maxRaw) { niceAxisMax(maxRaw) }
    val growthAnimatable = remember(points) { Animatable(0f) }
    LaunchedEffect(points) {
        growthAnimatable.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520),
        )
    }
    val growthProgress = growthAnimatable.value
    val currentOnSelect by rememberUpdatedState(onSelectIndex)

    val selectedPoint = selectedIndex?.let { points.getOrNull(it) }
    val totalInChart = remember(points) { points.sumOf { it.completedCount } }

    val primaryColor = MaterialTheme.colorScheme.primary
    val todayColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val selectedHighlightColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val axisStyle = KronoNumericTypography.chartAxis.copy(color = axisTextColor)
    val valueStyle = KronoNumericTypography.chartAxis.copy(
        color = primaryColor,
        fontWeight = FontWeight.Bold,
    )
    val textMeasurer = rememberTextMeasurer()

    var isFocused by remember { mutableStateOf(false) }

    val accessibilitySummary = buildString {
        append("Gráfica diaria de tareas completadas. Total en el período: $totalInChart. ")
        if (selectedPoint != null) {
            append(
                "Día seleccionado: ${DateTimeFormatters.formatMediumDate(selectedPoint.date)}, " +
                    "${formatCompletedTasksLabel(selectedPoint.completedCount)}.",
            )
        } else if (maxRaw > 0) {
            val peakPoint = points.maxByOrNull { it.completedCount }
            if (peakPoint != null) {
                append(
                    "Día con más actividad: ${DateTimeFormatters.formatShortDate(peakPoint.date)} " +
                        "con ${formatCompletedTasksLabel(peakPoint.completedCount)}.",
                )
            }
        } else {
            append("Sin tareas completadas en estos días.")
        }
    }
    val chartActions = buildList {
        add(
            CustomAccessibilityAction(label = "Día anterior") {
                val nextIndex = if (selectedIndex == null) {
                    points.lastIndex
                } else {
                    (selectedIndex - 1).coerceAtLeast(0)
                }
                currentOnSelect(nextIndex)
                true
            },
        )
        add(
            CustomAccessibilityAction(label = "Día siguiente") {
                val nextIndex = if (selectedIndex == null) {
                    0
                } else {
                    (selectedIndex + 1).coerceAtMost(points.lastIndex)
                }
                currentOnSelect(nextIndex)
                true
            },
        )
        if (selectedIndex != null) {
            add(
                CustomAccessibilityAction(label = "Quitar selección") {
                    currentOnSelect(null)
                    true
                },
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp) {
                    when (event.key) {
                        Key.DirectionLeft -> {
                            val nextIndex = if (selectedIndex == null) {
                                points.lastIndex
                            } else {
                                (selectedIndex - 1).coerceAtLeast(0)
                            }
                            currentOnSelect(nextIndex)
                            true
                        }

                        Key.DirectionRight -> {
                            val nextIndex = if (selectedIndex == null) {
                                0
                            } else {
                                (selectedIndex + 1).coerceAtMost(points.lastIndex)
                            }
                            currentOnSelect(nextIndex)
                            true
                        }

                        Key.Escape -> {
                            if (selectedIndex != null) {
                                currentOnSelect(null)
                                true
                            } else {
                                false
                            }
                        }

                        else -> false
                    }
                } else {
                    false
                }
            }
            .then(
                if (isFocused) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = MaterialTheme.shapes.small,
                    )
                } else {
                    Modifier
                },
            )
            .semantics {
                contentDescription = accessibilitySummary
                customActions = chartActions
            },
        verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
    ) {
        SelectedPointBanner(
            text = if (selectedPoint != null) {
                "${DateTimeFormatters.formatMediumDate(selectedPoint.date)} · ${
                    formatCompletedTasksLabel(selectedPoint.completedCount)
                }"
            } else if (maxRaw > 0) {
                "Toca una barra para ver el detalle · Total: ${formatCompletedTasksLabel(totalInChart)}"
            } else {
                "Sin tareas completadas en este rango"
            },
            isHighlighted = selectedPoint != null,
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(188.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val leftReserve = 28.dp.toPx()
                        val chartWidth = (size.width - leftReserve).coerceAtLeast(1f)
                        if (offset.x >= leftReserve && offset.x <= size.width) {
                            val slotWidth = chartWidth / points.size.toFloat()
                            val tappedIndex = ((offset.x - leftReserve) / slotWidth)
                                .toInt()
                                .coerceIn(0, points.lastIndex)
                            currentOnSelect(tappedIndex)
                        }
                    }
                },
        ) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val leftPadding = 28.dp.toPx()
            val topPadding = 18.dp.toPx()
            val bottomPadding = 24.dp.toPx()
            val chartWidth = (size.width - leftPadding).coerceAtLeast(1f)
            val chartHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
            val chartBottom = topPadding + chartHeight

            val ySteps = listOf(0, yAxisMax / 2, yAxisMax).distinct()
            ySteps.forEach { stepValue ->
                val ratio = stepValue.toFloat() / yAxisMax.toFloat()
                val y = chartBottom - chartHeight * ratio
                drawLine(
                    color = gridColor.copy(alpha = if (stepValue == 0) 0.9f else 0.5f),
                    start = Offset(leftPadding, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (stepValue > 0) {
                        PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    } else {
                        null
                    },
                )
                val labelLayout = textMeasurer.measure(
                    text = stepValue.toString(),
                    style = axisStyle,
                )
                val maxLabelY = (size.height - labelLayout.size.height).coerceAtLeast(0f)
                drawText(
                    textLayoutResult = labelLayout,
                    topLeft = Offset(
                        x = (leftPadding - labelLayout.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                        y = (y - labelLayout.size.height / 2f).coerceIn(0f, maxLabelY),
                    ),
                )
            }

            val slotWidth = chartWidth / points.size.toFloat()
            val isWeekView = points.size <= 7
            val barWidth = (slotWidth * if (isWeekView) 0.48f else 0.64f)
                .coerceIn(4.dp.toPx(), 28.dp.toPx())
            val cornerRadiusPx = (barWidth / 3f).coerceAtMost(6.dp.toPx())

            val labelIndices = if (isWeekView) {
                points.indices.toSet()
            } else {
                buildSet {
                    add(0)
                    val step = 6
                    var idx = step
                    while (idx < points.lastIndex - 2) {
                        add(idx)
                        idx += step
                    }
                    add(points.lastIndex)
                }
            }

            points.forEachIndexed { index, point ->
                val slotStart = leftPadding + index * slotWidth
                val centerX = slotStart + slotWidth / 2f
                val isSelected = selectedIndex == index
                val isToday = point.date == today

                if (isSelected) {
                    drawRoundRect(
                        color = selectedHighlightColor,
                        topLeft = Offset(slotStart + 1.dp.toPx(), topPadding),
                        size = Size((slotWidth - 2.dp.toPx()).coerceAtLeast(2f), chartHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )
                }

                val barColor = when {
                    isSelected -> primaryColor
                    isToday -> todayColor
                    selectedIndex != null -> primaryColor.copy(alpha = 0.38f)
                    else -> primaryColor.copy(alpha = 0.82f)
                }

                val valueRatio = (point.completedCount.toFloat() / yAxisMax.toFloat()).coerceIn(0f, 1f)
                val barHeight = if (point.completedCount > 0) {
                    (chartHeight * valueRatio * growthProgress).coerceAtLeast(4.dp.toPx())
                } else {
                    2.dp.toPx()
                }
                val barLeft = centerX - barWidth / 2f
                val barTop = chartBottom - barHeight

                if (point.completedCount > 0) {
                    val barPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                rect = Rect(
                                    left = barLeft,
                                    top = barTop,
                                    right = barLeft + barWidth,
                                    bottom = chartBottom,
                                ),
                                topLeft = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                topRight = CornerRadius(cornerRadiusPx, cornerRadiusPx),
                                bottomLeft = CornerRadius.Zero,
                                bottomRight = CornerRadius.Zero,
                            ),
                        )
                    }
                    drawPath(path = barPath, color = barColor)

                    if (isSelected || (isWeekView && point.completedCount > 0)) {
                        val countLayout = textMeasurer.measure(
                            text = point.completedCount.toString(),
                            style = if (isSelected) valueStyle else axisStyle,
                        )
                        val maxCountX = (size.width - countLayout.size.width).coerceAtLeast(leftPadding)
                        drawText(
                            textLayoutResult = countLayout,
                            topLeft = Offset(
                                x = (centerX - countLayout.size.width / 2f)
                                    .coerceIn(leftPadding, maxCountX),
                                y = (barTop - countLayout.size.height - 2.dp.toPx()).coerceAtLeast(0f),
                            ),
                        )
                    }
                } else {
                    drawRoundRect(
                        color = gridColor.copy(alpha = if (isSelected) 0.9f else 0.45f),
                        topLeft = Offset(barLeft, barTop),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
                    )
                }

                if (isSelected) {
                    drawCircle(
                        color = surfaceColor,
                        radius = 3.dp.toPx(),
                        center = Offset(centerX, chartBottom),
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = 2.dp.toPx(),
                        center = Offset(centerX, chartBottom),
                    )
                }

                if (index in labelIndices) {
                    val xLabel = if (isWeekView) {
                        "${shortDayLetter(point.date.dayOfWeek)} ${point.date.dayOfMonth}"
                    } else {
                        "${point.date.dayOfMonth}/${point.date.monthValue}"
                    }
                    val xLabelLayout = textMeasurer.measure(
                        text = xLabel,
                        style = axisStyle.copy(
                            color = if (isSelected || isToday) primaryColor else axisTextColor,
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                    val maxXLabelX = (size.width - xLabelLayout.size.width).coerceAtLeast(leftPadding)
                    val maxXLabelY = (size.height - xLabelLayout.size.height).coerceAtLeast(0f)
                    drawText(
                        textLayoutResult = xLabelLayout,
                        topLeft = Offset(
                            x = (centerX - xLabelLayout.size.width / 2f)
                                .coerceIn(leftPadding, maxXLabelX),
                            y = (chartBottom + 6.dp.toPx()).coerceIn(0f, maxXLabelY),
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun WeeklyEvolutionChart(
    points: List<WeeklyCompletionPoint>,
    selectedIndex: Int?,
    onSelectIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return

    val maxRaw = remember(points) { points.maxOfOrNull { it.completedCount } ?: 0 }
    val yAxisMax = remember(maxRaw) { niceAxisMax(maxRaw) }
    val selectedPoint = selectedIndex?.let { points.getOrNull(it) }
    val currentOnSelect by rememberUpdatedState(onSelectIndex)

    val lineColor = MaterialTheme.colorScheme.tertiary
    val selectedColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceColor = MaterialTheme.colorScheme.surface
    val axisStyle = KronoNumericTypography.chartAxis.copy(color = axisTextColor)
    val valueStyle = KronoNumericTypography.chartAxis.copy(
        color = lineColor,
        fontWeight = FontWeight.Bold,
    )
    val textMeasurer = rememberTextMeasurer()

    var isFocused by remember { mutableStateOf(false) }

    val accessibilitySummary = buildString {
        append("Evolución semanal de las últimas ${points.size} semanas. ")
        if (selectedPoint != null) {
            append(
                "Semana seleccionada del ${DateTimeFormatters.formatShortDate(selectedPoint.weekStartDate)}: " +
                    "${formatCompletedTasksLabel(selectedPoint.completedCount)}.",
            )
        } else {
            val latest = points.last()
            append(
                "Última semana del ${DateTimeFormatters.formatShortDate(latest.weekStartDate)}: " +
                    "${formatCompletedTasksLabel(latest.completedCount)}.",
            )
        }
    }
    val chartActions = buildList {
        add(
            CustomAccessibilityAction(label = "Semana anterior") {
                val nextIndex = if (selectedIndex == null) {
                    points.lastIndex
                } else {
                    (selectedIndex - 1).coerceAtLeast(0)
                }
                currentOnSelect(nextIndex)
                true
            },
        )
        add(
            CustomAccessibilityAction(label = "Semana siguiente") {
                val nextIndex = if (selectedIndex == null) {
                    0
                } else {
                    (selectedIndex + 1).coerceAtMost(points.lastIndex)
                }
                currentOnSelect(nextIndex)
                true
            },
        )
        if (selectedIndex != null) {
            add(
                CustomAccessibilityAction(label = "Quitar selección") {
                    currentOnSelect(null)
                    true
                },
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp) {
                    when (event.key) {
                        Key.DirectionLeft -> {
                            val nextIndex = if (selectedIndex == null) {
                                points.lastIndex
                            } else {
                                (selectedIndex - 1).coerceAtLeast(0)
                            }
                            currentOnSelect(nextIndex)
                            true
                        }

                        Key.DirectionRight -> {
                            val nextIndex = if (selectedIndex == null) {
                                0
                            } else {
                                (selectedIndex + 1).coerceAtMost(points.lastIndex)
                            }
                            currentOnSelect(nextIndex)
                            true
                        }

                        Key.Escape -> {
                            if (selectedIndex != null) {
                                currentOnSelect(null)
                                true
                            } else {
                                false
                            }
                        }

                        else -> false
                    }
                } else {
                    false
                }
            }
            .then(
                if (isFocused) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = MaterialTheme.shapes.small,
                    )
                } else {
                    Modifier
                },
            )
            .semantics {
                contentDescription = accessibilitySummary
                customActions = chartActions
            },
        verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
    ) {
        SelectedPointBanner(
            text = if (selectedPoint != null) {
                "Semana del ${DateTimeFormatters.formatShortDate(selectedPoint.weekStartDate)} · ${
                    formatCompletedTasksLabel(selectedPoint.completedCount)
                }"
            } else {
                val total = points.sumOf { it.completedCount }
                if (total > 0) {
                    "Toca un punto para ver la semana · Total 6 semanas: $total"
                } else {
                    "Sin actividad registrada en las últimas 6 semanas"
                }
            },
            isHighlighted = selectedPoint != null,
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(184.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val leftPadding = 28.dp.toPx()
                        val rightPadding = 16.dp.toPx()
                        val chartWidth = (size.width - leftPadding - rightPadding).coerceAtLeast(1f)
                        if (points.size == 1) {
                            currentOnSelect(0)
                            return@detectTapGestures
                        }
                        val stepX = chartWidth / (points.size - 1).toFloat()
                        val tappedIndex = (((offset.x - leftPadding) / stepX).roundToInt())
                            .coerceIn(0, points.lastIndex)
                        currentOnSelect(tappedIndex)
                    }
                },
        ) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val leftPadding = 28.dp.toPx()
            val rightPadding = 16.dp.toPx()
            val topPadding = 20.dp.toPx()
            val bottomPadding = 26.dp.toPx()
            val chartWidth = (size.width - leftPadding - rightPadding).coerceAtLeast(1f)
            val chartHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
            val chartBottom = topPadding + chartHeight

            val ySteps = listOf(0, yAxisMax / 2, yAxisMax).distinct()
            ySteps.forEach { stepValue ->
                val ratio = stepValue.toFloat() / yAxisMax.toFloat()
                val y = chartBottom - chartHeight * ratio
                drawLine(
                    color = gridColor.copy(alpha = if (stepValue == 0) 0.9f else 0.5f),
                    start = Offset(leftPadding, y),
                    end = Offset(size.width - rightPadding, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (stepValue > 0) {
                        PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    } else {
                        null
                    },
                )
                val labelLayout = textMeasurer.measure(
                    text = stepValue.toString(),
                    style = axisStyle,
                )
                val maxLabelY = (size.height - labelLayout.size.height).coerceAtLeast(0f)
                drawText(
                    textLayoutResult = labelLayout,
                    topLeft = Offset(
                        x = (leftPadding - labelLayout.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                        y = (y - labelLayout.size.height / 2f).coerceIn(0f, maxLabelY),
                    ),
                )
            }

            val stepX = if (points.size > 1) {
                chartWidth / (points.size - 1).toFloat()
            } else {
                0f
            }

            val coordinates = points.mapIndexed { index, point ->
                val x = if (points.size == 1) {
                    leftPadding + chartWidth / 2f
                } else {
                    leftPadding + index * stepX
                }
                val ratio = (point.completedCount.toFloat() / yAxisMax.toFloat()).coerceIn(0f, 1f)
                val y = chartBottom - chartHeight * ratio
                Offset(x, y)
            }

            if (coordinates.size > 1) {
                val linePath = Path().apply {
                    moveTo(coordinates.first().x, coordinates.first().y)
                    for (i in 1 until coordinates.size) {
                        lineTo(coordinates[i].x, coordinates[i].y)
                    }
                }
                val areaPath = Path().apply {
                    addPath(linePath)
                    lineTo(coordinates.last().x, chartBottom)
                    lineTo(coordinates.first().x, chartBottom)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = 0.24f),
                            lineColor.copy(alpha = 0.02f),
                        ),
                        startY = topPadding,
                        endY = chartBottom,
                    ),
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(
                        width = 2.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            coordinates.forEachIndexed { index, coord ->
                val point = points[index]
                val isSelected = selectedIndex == index
                val pointColor = if (isSelected) selectedColor else lineColor

                if (isSelected) {
                    drawLine(
                        color = selectedColor.copy(alpha = 0.35f),
                        start = Offset(coord.x, topPadding),
                        end = Offset(coord.x, chartBottom),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawCircle(
                        color = selectedColor.copy(alpha = 0.22f),
                        radius = 10.dp.toPx(),
                        center = coord,
                    )
                }

                drawCircle(
                    color = surfaceColor,
                    radius = if (isSelected) 5.5.dp.toPx() else 4.5.dp.toPx(),
                    center = coord,
                )
                drawCircle(
                    color = pointColor,
                    radius = if (isSelected) 5.5.dp.toPx() else 4.5.dp.toPx(),
                    center = coord,
                    style = Stroke(width = 2.5.dp.toPx()),
                )

                if (point.completedCount > 0 || isSelected) {
                    val valueLayout = textMeasurer.measure(
                        text = point.completedCount.toString(),
                        style = valueStyle.copy(color = pointColor),
                    )
                    val maxValueX = (size.width - valueLayout.size.width).coerceAtLeast(leftPadding)
                    drawText(
                        textLayoutResult = valueLayout,
                        topLeft = Offset(
                            x = (coord.x - valueLayout.size.width / 2f)
                                .coerceIn(leftPadding, maxValueX),
                            y = (coord.y - valueLayout.size.height - 6.dp.toPx()).coerceAtLeast(0f),
                        ),
                    )
                }

                val xLabel = "${point.weekStartDate.dayOfMonth}/${point.weekStartDate.monthValue}"
                val xLayout = textMeasurer.measure(
                    text = xLabel,
                    style = axisStyle.copy(
                        color = if (isSelected) selectedColor else axisTextColor,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                )
                val maxXLabelX = (size.width - xLayout.size.width).coerceAtLeast(leftPadding)
                val maxXLabelY = (size.height - xLayout.size.height).coerceAtLeast(0f)
                drawText(
                    textLayoutResult = xLayout,
                    topLeft = Offset(
                        x = (coord.x - xLayout.size.width / 2f)
                            .coerceIn(leftPadding, maxXLabelX),
                        y = (chartBottom + 6.dp.toPx()).coerceIn(0f, maxXLabelY),
                    ),
                )
            }
        }
    }
}

@Composable
fun CategoryActivityList(
    categories: List<CategoryActivityStat>,
    modifier: Modifier = Modifier,
) {
    if (categories.isEmpty()) {
        Text(
            text = "Todavía no hay tareas asignadas a categorías.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val isDark = MaterialTheme.kronoColors.isDark
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(KronoSpacing.md),
    ) {
        categories.forEach { stat ->
            CategoryActivityRow(
                stat = stat,
                isDark = isDark,
            )
        }
    }
}

@Composable
private fun CategoryActivityRow(
    stat: CategoryActivityStat,
    isDark: Boolean,
) {
    val categoryColor = Color(stat.colorHex)
    val containerColor = KronoCategoryPalette.chipContainerColor(stat.colorHex, isDark)
    val sharePercent = (stat.shareOfActivity * 100f).roundToInt().coerceIn(0, 100)
    val animatedShare by animateFloatAsState(
        targetValue = stat.shareOfActivity.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550),
        label = "categoryShareBar",
    )

    val accessibilityLabel =
        "${stat.categoryName}: ${stat.completedCount} completadas de ${stat.totalCount} tareas, " +
            "$sharePercent por ciento de tu actividad"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityLabel
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CategoryIconMapper.mapIcon(stat.iconName),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = categoryColor,
            )
        }

        Spacer(modifier = Modifier.width(KronoSpacing.md))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(KronoSpacing.xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(categoryColor),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stat.categoryName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(KronoSpacing.sm))
                Text(
                    text = "${stat.completedCount}/${stat.totalCount}",
                    style = KronoNumericTypography.timeMeta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(KronoSpacing.sm))
                Surface(
                    shape = MaterialTheme.shapes.extraSmall,
                    color = containerColor,
                ) {
                    Text(
                        text = "$sharePercent%",
                        style = KronoNumericTypography.chartAxis.copy(fontWeight = FontWeight.Bold),
                        color = KronoCategoryPalette.chipContentColor(stat.colorHex, isDark),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                if (animatedShare > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedShare)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(categoryColor),
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedPointBanner(
    text: String,
    isHighlighted: Boolean,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        label = "selectedPointBannerBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "selectedPointBannerFg",
    )

    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            modifier = Modifier.padding(
                horizontal = KronoSpacing.md,
                vertical = KronoSpacing.xs + 2.dp,
            ),
        )
    }
}

private fun niceAxisMax(maxValue: Int): Int {
    if (maxValue <= 0) return 4
    if (maxValue <= 4) return 4
    val step = ceil(maxValue / 2.0).toInt()
    return (step * 2).coerceAtLeast(maxValue)
}

private fun shortDayLetter(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "L"
    DayOfWeek.TUESDAY -> "M"
    DayOfWeek.WEDNESDAY -> "X"
    DayOfWeek.THURSDAY -> "J"
    DayOfWeek.FRIDAY -> "V"
    DayOfWeek.SATURDAY -> "S"
    DayOfWeek.SUNDAY -> "D"
}

private fun formatCompletedTasksLabel(count: Int): String = when (count) {
    0 -> "sin completadas"
    1 -> "1 completada"
    else -> "$count completadas"
}
