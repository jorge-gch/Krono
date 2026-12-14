package com.krono.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.krono.app.ui.theme.KronoCategoryPalette
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.KronoTheme
import com.krono.app.ui.theme.kronoColors

/**
 * Compact category badge or interactive chip with solid color dot and tonal container.
 */
@Composable
fun CategoryChip(
    name: String,
    colorHex: Long,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val isDark = MaterialTheme.kronoColors.isDark
    val isSelected = selected
    val dotColor = Color(colorHex)
    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            dotColor.copy(alpha = if (isDark) 0.34f else 0.22f)
        } else {
            KronoCategoryPalette.chipContainerColor(colorHex, isDark)
        },
        label = "categoryChipContainer",
    )
    val contentColor = KronoCategoryPalette.chipContentColor(colorHex, isDark)
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            dotColor
        } else {
            dotColor.copy(alpha = if (isDark) 0.30f else 0.22f)
        },
        label = "categoryChipBorder",
    )
    val border = BorderStroke(
        width = if (isSelected) 1.5.dp else 1.dp,
        color = borderColor,
    )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 36.dp)
                .semantics {
                    role = Role.Checkbox
                    this.selected = isSelected
                    stateDescription = if (isSelected) "Seleccionada" else "No seleccionada"
                },
            shape = MaterialTheme.shapes.small,
            color = containerColor,
            contentColor = contentColor,
            border = border,
        ) {
            CategoryChipContent(
                name = name,
                dotColor = dotColor,
                contentColor = contentColor,
                horizontalPadding = 10.dp,
                verticalPadding = 6.dp,
            )
        }
    } else {
        Surface(
            modifier = modifier.semantics(mergeDescendants = true) {
                contentDescription = "Categoría $name"
            },
            shape = MaterialTheme.shapes.extraSmall,
            color = containerColor,
            contentColor = contentColor,
            border = border,
        ) {
            CategoryChipContent(
                name = name,
                dotColor = dotColor,
                contentColor = contentColor,
                horizontalPadding = 7.dp,
                verticalPadding = 3.dp,
            )
        }
    }
}

@Composable
private fun CategoryChipContent(
    name: String,
    dotColor: Color,
    contentColor: Color,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    verticalPadding: androidx.compose.ui.unit.Dp,
) {
    Row(
        modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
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
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@PreviewLightDark
@Composable
private fun CategoryChipPreview() {
    KronoTheme {
        Surface {
            Row(
                modifier = Modifier.padding(KronoSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
            ) {
                CategoryChip(name = "Universidad", colorHex = KronoCategoryPalette.UNIVERSITY_ARGB)
                CategoryChip(
                    name = "Trabajo",
                    colorHex = KronoCategoryPalette.WORK_ARGB,
                    selected = true,
                    onClick = {},
                )
            }
        }
    }
}
