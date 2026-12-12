package com.krono.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.krono.app.domain.model.TaskPriority
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.KronoTheme
import com.krono.app.ui.theme.kronoColors

fun TaskPriority.toSpanishLabel(): String = when (this) {
    TaskPriority.LOW -> "Baja"
    TaskPriority.MEDIUM -> "Media"
    TaskPriority.HIGH -> "Alta"
    TaskPriority.URGENT -> "Urgente"
}

fun TaskPriority.toIcon(): ImageVector = when (this) {
    TaskPriority.LOW -> Icons.Rounded.KeyboardArrowDown
    TaskPriority.MEDIUM -> Icons.Rounded.Remove
    TaskPriority.HIGH -> Icons.Rounded.KeyboardArrowUp
    TaskPriority.URGENT -> Icons.Rounded.PriorityHigh
}

@Composable
@ReadOnlyComposable
fun TaskPriority.semanticColor(): Color {
    val colors = MaterialTheme.kronoColors
    return when (this) {
        TaskPriority.LOW -> colors.priorityLow
        TaskPriority.MEDIUM -> colors.priorityMedium
        TaskPriority.HIGH -> colors.priorityHigh
        TaskPriority.URGENT -> colors.priorityUrgent
    }
}

@Composable
@ReadOnlyComposable
fun TaskPriority.semanticContainerColor(): Color {
    val colors = MaterialTheme.kronoColors
    return when (this) {
        TaskPriority.LOW -> colors.priorityLowContainer
        TaskPriority.MEDIUM -> colors.priorityMediumContainer
        TaskPriority.HIGH -> colors.priorityHighContainer
        TaskPriority.URGENT -> colors.priorityUrgentContainer
    }
}

@Composable
@ReadOnlyComposable
fun TaskPriority.semanticOnContainerColor(): Color {
    val colors = MaterialTheme.kronoColors
    return when (this) {
        TaskPriority.LOW -> colors.onPriorityLowContainer
        TaskPriority.MEDIUM -> colors.onPriorityMediumContainer
        TaskPriority.HIGH -> colors.onPriorityHighContainer
        TaskPriority.URGENT -> colors.onPriorityUrgentContainer
    }
}

@Composable
fun PriorityBadge(
    priority: TaskPriority,
    modifier: Modifier = Modifier,
) {
    val label = priority.toSpanishLabel()
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "Prioridad $label"
        },
        shape = MaterialTheme.shapes.extraSmall,
        color = priority.semanticContainerColor(),
        contentColor = priority.semanticOnContainerColor(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = priority.toIcon(),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = priority.semanticColor(),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = priority.semanticOnContainerColor(),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun PriorityBadgePreview() {
    KronoTheme {
        Surface {
            Row(
                modifier = Modifier.padding(KronoSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
            ) {
                TaskPriority.entries.forEach { priority ->
                    PriorityBadge(priority = priority)
                }
            }
        }
    }
}
