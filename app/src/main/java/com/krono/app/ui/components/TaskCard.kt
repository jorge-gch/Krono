package com.krono.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.core.time.DateTimeCalculator
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.TaskWithDetails
import com.krono.app.ui.theme.KronoCategoryPalette
import com.krono.app.ui.theme.KronoNumericTypography
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.KronoTheme
import com.krono.app.ui.theme.kronoColors
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskCard(
    taskWithDetails: TaskWithDetails,
    today: LocalDate,
    nowTime: LocalTime,
    onToggleComplete: () -> Unit,
    onClick: () -> Unit,
    onPostpone: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val task = taskWithDetails.task
    val category = taskWithDetails.category
    val isCompleted = task.isCompleted
    val isOverdue = remember(task.status, task.dueDate, task.dueTime, today, nowTime) {
        DateTimeCalculator.isTaskOverdue(
            status = task.status,
            dueDate = task.dueDate,
            dueTime = task.dueTime,
            nowDate = today,
            nowTime = nowTime,
        )
    }
    val activeReminderCount = remember(taskWithDetails.reminders) {
        taskWithDetails.reminders.count {
            it.status == ReminderStatus.SCHEDULED && it.kind != ReminderKind.OVERDUE
        }
    }
    val dueLabel = remember(task.dueDate, task.dueTime, today) {
        task.dueDate?.let { DateTimeFormatters.formatDateTimeSummary(it, task.dueTime, today) }
    }

    var menuExpanded by remember { mutableStateOf(false) }

    val extendedColors = MaterialTheme.kronoColors
    val cardContainerColor = if (extendedColors.isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        MaterialTheme.colorScheme.surfaceContainerLowest
    }
    val borderColor = when {
        isOverdue -> MaterialTheme.colorScheme.error.copy(alpha = 0.42f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    val accessibilitySummary = buildString {
        append(task.title)
        if (isCompleted) append(", completada")
        if (isOverdue) append(", vencida")
        if (dueLabel != null) append(", fecha $dueLabel")
        append(", prioridad ${task.priority.toSpanishLabel()}")
        if (category != null) append(", categoría ${category.name}")
    }

    val accessibilityActions = buildList {
        add(
            CustomAccessibilityAction(
                label = if (isCompleted) "Reabrir tarea" else "Completar tarea",
                action = {
                    onToggleComplete()
                    true
                },
            ),
        )
        if (!isCompleted) {
            add(
                CustomAccessibilityAction(
                    label = "Posponer tarea",
                    action = {
                        onPostpone()
                        true
                    },
                ),
            )
        }
        add(
            CustomAccessibilityAction(
                label = "Editar tarea",
                action = {
                    onEdit()
                    true
                },
            ),
        )
        add(
            CustomAccessibilityAction(
                label = "Eliminar tarea",
                action = {
                    onDelete()
                    true
                },
            ),
        )
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilitySummary
                customActions = accessibilityActions
            },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(width = 1.dp, color = borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = KronoSpacing.xs,
                    end = KronoSpacing.xs,
                    top = KronoSpacing.sm,
                    bottom = KronoSpacing.sm,
                ),
            verticalAlignment = Alignment.Top,
        ) {
            TaskCircularCheckbox(
                checked = isCompleted,
                priority = task.priority,
                onClick = onToggleComplete,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 10.dp, bottom = 4.dp),
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (task.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(KronoSpacing.sm))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (dueLabel != null) {
                        DueDatePill(
                            label = dueLabel,
                            isOverdue = isOverdue,
                            isCompleted = isCompleted,
                        )
                    }

                    if (category != null) {
                        CategoryChip(
                            name = category.name,
                            colorHex = category.colorHex,
                        )
                    }

                    PriorityBadge(priority = task.priority)

                    if (!isCompleted && (activeReminderCount > 0 || task.isPersistentReminder)) {
                        ReminderCountPill(
                            count = activeReminderCount,
                            isPersistent = task.isPersistentReminder,
                        )
                    }
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Más acciones para ${task.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    if (!isCompleted) {
                        DropdownMenuItem(
                            text = { Text("Posponer") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Snooze,
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onPostpone()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Editar") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Eliminar",
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun TaskCircularCheckbox(
    checked: Boolean,
    priority: TaskPriority,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = if (checked) {
        MaterialTheme.kronoColors.success
    } else {
        priority.semanticColor()
    }
    val fillColor by animateColorAsState(
        targetValue = if (checked) activeColor else Color.Transparent,
        label = "checkboxFill",
    )
    val borderColor by animateColorAsState(
        targetValue = activeColor,
        label = "checkboxBorder",
    )

    Box(
        modifier = modifier
            .size(KronoSpacing.minTouchTarget)
            .clip(CircleShape)
            .clickable(
                role = Role.Checkbox,
                onClickLabel = if (checked) "Marcar como pendiente" else "Marcar como completada",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(fillColor)
                .border(width = 2.dp, color = borderColor, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun DueDatePill(
    label: String,
    isOverdue: Boolean,
    isCompleted: Boolean,
) {
    val containerColor = when {
        isOverdue -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        isOverdue -> MaterialTheme.colorScheme.onErrorContainer
        isCompleted -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val iconTint = when {
        isOverdue -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = iconTint,
            )
            Text(
                text = if (isOverdue) "Vencida · $label" else label,
                style = KronoNumericTypography.chartAxis,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ReminderCountPill(
    count: Int,
    isPersistent: Boolean,
) {
    val containerColor = if (isPersistent) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isPersistent) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = if (isPersistent) {
                    Icons.Rounded.Repeat
                } else {
                    Icons.Rounded.NotificationsActive
                },
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = contentColor,
            )
            Text(
                text = when {
                    isPersistent && count > 1 -> "Persistente ($count)"
                    isPersistent -> "Persistente"
                    else -> "$count"
                },
                style = KronoNumericTypography.chartAxis,
                color = contentColor,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun TaskCardPreview() {
    val today = LocalDate.of(2026, 12, 11)
    KronoTheme {
        Surface {
            Column(
                modifier = Modifier.padding(KronoSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(KronoSpacing.md),
            ) {
                TaskCard(
                    taskWithDetails = TaskWithDetails(
                        task = Task(
                            id = 1L,
                            title = "Entregar informe final de arquitectura",
                            description = "Revisar diagramas y adjuntar PDF",
                            priority = TaskPriority.URGENT,
                            status = TaskStatus.PENDING,
                            dueDate = today,
                            dueTime = LocalTime.of(10, 0),
                            isPersistentReminder = true,
                        ),
                        category = Category(
                            id = 2L,
                            name = "Universidad",
                            colorHex = KronoCategoryPalette.UNIVERSITY_ARGB,
                            iconName = "school",
                            isDefault = true,
                        ),
                        reminders = listOf(
                            TaskReminder(
                                id = 1L,
                                taskId = 1L,
                                kind = ReminderKind.BEFORE_DUE,
                                offsetMinutes = 15,
                                triggerAtEpochMillis = 0L,
                            ),
                            TaskReminder(
                                id = 2L,
                                taskId = 1L,
                                kind = ReminderKind.AT_DUE,
                                offsetMinutes = 0,
                                triggerAtEpochMillis = 0L,
                                isPersistent = true,
                            ),
                        ),
                    ),
                    today = today,
                    nowTime = LocalTime.of(12, 0),
                    onToggleComplete = {},
                    onClick = {},
                    onPostpone = {},
                    onEdit = {},
                    onDelete = {},
                )
            }
        }
    }
}
