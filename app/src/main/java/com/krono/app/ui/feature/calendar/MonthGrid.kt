package com.krono.app.ui.feature.calendar

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.domain.model.CalendarDaySummary
import com.krono.app.domain.usecase.calendar.CalendarGridGenerator
import com.krono.app.ui.theme.KronoNumericTypography
import com.krono.app.ui.theme.KronoSpacing
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.collections.immutable.ImmutableMap

@Composable
fun MonthGrid(
    yearMonth: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek,
    daySummaries: ImmutableMap<LocalDate, CalendarDaySummary>,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    gridGenerator: CalendarGridGenerator = remember { CalendarGridGenerator() },
) {
    val cells = remember(yearMonth, firstDayOfWeek) {
        gridGenerator.generateMonthGrid(yearMonth, firstDayOfWeek)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KronoSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (weekIndex in 0 until 6) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (dayIndex in 0 until 7) {
                    val date = cells[weekIndex * 7 + dayIndex]
                    val inCurrentMonth = date.year == yearMonth.year && date.month == yearMonth.month
                    val summary = daySummaries[date]
                    MonthDayCell(
                        date = date,
                        isInCurrentMonth = inCurrentMonth,
                        isSelected = date == selectedDate,
                        isToday = date == today,
                        summary = summary,
                        onClick = { onDateSelected(date) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthDayCell(
    date: LocalDate,
    isInCurrentMonth: Boolean,
    isSelected: Boolean,
    isToday: Boolean,
    summary: CalendarDaySummary?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val description = remember(date, summary) {
        buildString {
            append(DateTimeFormatters.formatFullDate(date))
            if (summary != null && summary.totalCount > 0) {
                append(", ${summary.totalCount} tareas")
                if (summary.hasOverdue) append(", con tareas vencidas")
            }
        }
    }

    val textColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.onPrimary
            isToday -> MaterialTheme.colorScheme.primary
            isInCurrentMonth -> MaterialTheme.colorScheme.onSurface
            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
        },
        label = "monthDayText",
    )
    val circleColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "monthDayCircle",
    )

    Column(
        modifier = modifier
            .heightIn(min = KronoSpacing.minTouchTarget)
            .clip(MaterialTheme.shapes.small)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = description
                selected = isSelected
                if (isToday) {
                    stateDescription = if (isSelected) "Hoy, seleccionado" else "Hoy"
                }
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(circleColor)
                .then(
                    if (!isSelected && isToday) {
                        Modifier.border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape,
                        )
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                style = KronoNumericTypography.calendarDay,
                color = textColor,
            )
        }

        Spacer(modifier = Modifier.height(3.dp))

        CalendarDayIndicatorDots(
            summary = summary,
            dimmed = !isInCurrentMonth,
        )
    }
}

@Composable
internal fun CalendarDayIndicatorDots(
    summary: CalendarDaySummary?,
    dimmed: Boolean = false,
) {
    if (summary == null || summary.totalCount == 0) {
        Spacer(modifier = Modifier.height(5.dp))
        return
    }

    val errorColor = MaterialTheme.colorScheme.error
    val colors = remember(summary, errorColor) {
        buildList {
            if (summary.hasOverdue) {
                add(errorColor)
            }
            summary.categoryColors.forEach { hex ->
                if (size < 3) {
                    val color = Color(hex)
                    if (color != errorColor) add(color)
                }
            }
        }.take(3)
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        colors.forEach { color ->
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(if (dimmed) color.copy(alpha = 0.45f) else color),
            )
        }
    }
}
