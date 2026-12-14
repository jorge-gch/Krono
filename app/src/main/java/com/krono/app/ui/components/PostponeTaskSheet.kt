package com.krono.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.ui.theme.KronoAdaptiveContainer
import com.krono.app.ui.theme.KronoBottomSheetShape
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.kronoLayout
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * Bottom sheet separating reminder snooze (+10m without altering due date) from
 * full due-date rescheduling (+1h, tomorrow at default time, or custom date/time).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostponeTaskSheet(
    taskTitle: String,
    currentDueDate: LocalDate?,
    currentDueTime: LocalTime?,
    today: LocalDate,
    nowTime: LocalTime,
    defaultReminderTime: LocalTime,
    defaultSnoozeMinutes: Int,
    onSnoozeReminder: () -> Unit,
    onRescheduleDue: (LocalDate, LocalTime?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDatePicker by remember { mutableStateOf(false) }
    var pickedDateForTime by remember { mutableStateOf<LocalDate?>(null) }

    val plusOneHourTarget = remember(currentDueDate, currentDueTime, today, nowTime) {
        val nowDateTime = LocalDateTime.of(today, nowTime.withSecond(0).withNano(0))
        val currentDueDateTime = if (currentDueDate != null && currentDueTime != null) {
            LocalDateTime.of(currentDueDate, currentDueTime)
        } else {
            null
        }
        val base = if (currentDueDateTime != null && currentDueDateTime.isAfter(nowDateTime)) {
            currentDueDateTime
        } else {
            nowDateTime
        }
        base.plusHours(1)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = KronoBottomSheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        KronoAdaptiveContainer(maxWidth = MaterialTheme.kronoLayout.formMaxWidth) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = KronoSpacing.lg),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = KronoSpacing.xl),
                ) {
                    Text(
                        text = "Posponer tarea",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = taskTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(KronoSpacing.lg))

                SectionHeader(title = "Recordatorio")
                PostponeActionRow(
                    icon = Icons.Rounded.Snooze,
                    title = "Posponer aviso $defaultSnoozeMinutes min",
                    subtitle = "Mantiene la fecha de vencimiento sin cambios",
                    onClick = onSnoozeReminder,
                )

                Spacer(modifier = Modifier.height(KronoSpacing.sm))
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = KronoSpacing.xl),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                Spacer(modifier = Modifier.height(KronoSpacing.sm))

                SectionHeader(title = "Reprogramar vencimiento")
                PostponeActionRow(
                    icon = Icons.Rounded.MoreTime,
                    title = "Mover +1 hora",
                    subtitle = DateTimeFormatters.formatDateTimeSummary(
                        date = plusOneHourTarget.toLocalDate(),
                        time = plusOneHourTarget.toLocalTime(),
                        today = today,
                    ),
                    onClick = {
                        onRescheduleDue(
                            plusOneHourTarget.toLocalDate(),
                            plusOneHourTarget.toLocalTime(),
                        )
                    },
                )
                PostponeActionRow(
                    icon = Icons.Rounded.WbSunny,
                    title = "Mañana (${DateTimeFormatters.formatTime(defaultReminderTime)})",
                    subtitle = DateTimeFormatters.formatFullDate(today.plusDays(1)),
                    onClick = {
                        onRescheduleDue(today.plusDays(1), defaultReminderTime)
                    },
                )
                PostponeActionRow(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Elegir fecha y hora...",
                    subtitle = "Selecciona un nuevo día y hora personalizados",
                    onClick = { showDatePicker = true },
                )
            }
        }
    }

    if (showDatePicker) {
        val initialDate = currentDueDate ?: today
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
                            pickedDateForTime = Instant.ofEpochMilli(selectedMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                ) {
                    Text("Siguiente")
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

    val chosenDate = pickedDateForTime
    if (chosenDate != null) {
        val initialTime = currentDueTime ?: defaultReminderTime
        val timePickerState = rememberTimePickerState(
            initialHour = initialTime.hour,
            initialMinute = initialTime.minute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { pickedDateForTime = null },
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = "Elegir hora",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                TimePicker(state = timePickerState)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosenTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        pickedDateForTime = null
                        onRescheduleDue(chosenDate, chosenTime)
                    },
                    modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                ) {
                    Text("Aplicar")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(KronoSpacing.xs)) {
                    TextButton(
                        onClick = {
                            pickedDateForTime = null
                            onRescheduleDue(chosenDate, null)
                        },
                        modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                    ) {
                        Text("Sin hora")
                    }
                    TextButton(
                        onClick = { pickedDateForTime = null },
                        modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                    ) {
                        Text("Cancelar")
                    }
                }
            },
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(
                horizontal = KronoSpacing.xl,
                vertical = KronoSpacing.xs,
            )
            .semantics { heading() },
    )
}

@Composable
private fun PostponeActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = KronoSpacing.xl, vertical = KronoSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(modifier = Modifier.width(KronoSpacing.lg))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
