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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.domain.model.CalendarDaySummary
import com.krono.app.domain.usecase.calendar.CalendarGridGenerator
import com.krono.app.ui.theme.KronoNumericTypography
import com.krono.app.ui.theme.KronoSpacing
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.collections.immutable.ImmutableMap

@Composable
fun WeekdayHeaderRow(
    firstDayOfWeek: DayOfWeek,
    modifier: Modifier = Modifier,
    gridGenerator: CalendarGridGenerator = remember { CalendarGridGenerator() },
) {
    val orderedDays = remember(firstDayOfWeek) {
        gridGenerator.orderedWeekDays(firstDayOfWeek)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KronoSpacing.sm, vertical = KronoSpacing.xs),
    ) {
        orderedDays.forEach { dayOfWeek ->
            Text(
                text = dayOfWeek.toSpanishShortInitial(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = dayOfWeek.toSpanishFullName()
                    },
            )
        }
    }
}

@Composable
fun WeekStrip(
    anchorDate: LocalDate,
    selectedDate: LocalDate,
    today: LocalDate,
    firstDayOfWeek: DayOfWeek,
    daySummaries: ImmutableMap<LocalDate, CalendarDaySummary>,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    gridGenerator: CalendarGridGenerator = remember { CalendarGridGenerator() },
) {
    val weekDays = remember(anchorDate, firstDayOfWeek) {
        gridGenerator.generateWeekDays(anchorDate, firstDayOfWeek)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KronoSpacing.sm, vertical = KronoSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        weekDays.forEach { date ->
            val isSelected = date == selectedDate
            val isToday = date == today
            val summary = daySummaries[date]
            val description = remember(date, summary) {
                buildString {
                    append(DateTimeFormatters.formatFullDate(date))
                    if (summary != null && summary.totalCount > 0) {
                        append(", ${summary.totalCount} tareas")
                        if (summary.hasOverdue) append(", con tareas vencidas")
                    }
                }
            }

            val containerColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                label = "weekDayContainer",
            )
            val circleColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                },
                label = "weekDayCircle",
            )
            val dayTextColor by animateColorAsState(
                targetValue = when {
                    isSelected -> MaterialTheme.colorScheme.onPrimary
                    isToday -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                label = "weekDayText",
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 58.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(containerColor)
                    .clickable(role = Role.RadioButton) { onDateSelected(date) }
                    .semantics {
                        contentDescription = description
                        selected = isSelected
                        if (isToday) {
                            stateDescription = if (isSelected) "Hoy, seleccionado" else "Hoy"
                        }
                    }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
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
                        color = dayTextColor,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                CalendarDayIndicatorDots(summary = summary)
            }
        }
    }
}

private fun DayOfWeek.toSpanishShortInitial(): String = when (this) {
    DayOfWeek.MONDAY -> "L"
    DayOfWeek.TUESDAY -> "M"
    DayOfWeek.WEDNESDAY -> "X"
    DayOfWeek.THURSDAY -> "J"
    DayOfWeek.FRIDAY -> "V"
    DayOfWeek.SATURDAY -> "S"
    DayOfWeek.SUNDAY -> "D"
}

private fun DayOfWeek.toSpanishFullName(): String = when (this) {
    DayOfWeek.MONDAY -> "Lunes"
    DayOfWeek.TUESDAY -> "Martes"
    DayOfWeek.WEDNESDAY -> "Miércoles"
    DayOfWeek.THURSDAY -> "Jueves"
    DayOfWeek.FRIDAY -> "Viernes"
    DayOfWeek.SATURDAY -> "Sábado"
    DayOfWeek.SUNDAY -> "Domingo"
}
