package com.krono.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.KronoTheme
import com.krono.app.ui.theme.kronoLayout

@Composable
fun KronoLoadingView(
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    val accessibilityLabel = message ?: "Cargando contenido"
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityLabel
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .verticalScroll(rememberScrollState())
                .padding(KronoSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
            if (!message.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(KronoSpacing.lg))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun KronoDashboardSkeleton(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = MaterialTheme.kronoLayout.horizontalMargin,
    topPadding: Dp = KronoSpacing.lg,
) {
    val shimmer = rememberSkeletonPulseAlpha()
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlightColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = topPadding,
                bottom = KronoSpacing.xl,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "Cargando resumen del día"
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(KronoSpacing.lg),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm)) {
            SkeletonBlock(
                widthFraction = 0.58f,
                height = 28.dp,
                baseColor = baseColor,
                highlightColor = highlightColor,
                pulse = shimmer,
            )
            SkeletonBlock(
                widthFraction = 0.42f,
                height = 16.dp,
                baseColor = baseColor,
                highlightColor = highlightColor,
                pulse = shimmer,
            )
        }

        SkeletonCard(
            height = 112.dp,
            shape = MaterialTheme.shapes.large,
            baseColor = baseColor,
            highlightColor = highlightColor,
            pulse = shimmer,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
        ) {
            repeat(3) {
                SkeletonCard(
                    height = 84.dp,
                    shape = MaterialTheme.shapes.medium,
                    baseColor = baseColor,
                    highlightColor = highlightColor,
                    pulse = shimmer,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        SkeletonBlock(
            widthFraction = 0.40f,
            height = 20.dp,
            baseColor = baseColor,
            highlightColor = highlightColor,
            pulse = shimmer,
        )

        repeat(3) {
            SkeletonCard(
                height = 88.dp,
                shape = MaterialTheme.shapes.medium,
                baseColor = baseColor,
                highlightColor = highlightColor,
                pulse = shimmer,
            )
        }
    }
}

@Composable
fun KronoTaskListSkeleton(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = MaterialTheme.kronoLayout.horizontalMargin,
    itemCount: Int = 5,
) {
    val shimmer = rememberSkeletonPulseAlpha()
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val highlightColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                horizontal = horizontalPadding,
                vertical = KronoSpacing.sm,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "Cargando lista de tareas"
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(KronoSpacing.sm),
    ) {
        repeat(itemCount) {
            SkeletonCard(
                height = 92.dp,
                shape = MaterialTheme.shapes.medium,
                baseColor = baseColor,
                highlightColor = highlightColor,
                pulse = shimmer,
            )
        }
    }
}

@Composable
private fun rememberSkeletonPulseAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "skeletonPulse")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeletonProgress",
    )
    return progress
}

@Composable
private fun SkeletonBlock(
    widthFraction: Float,
    height: Dp,
    baseColor: Color,
    highlightColor: Color,
    pulse: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .drawBehind {
                val color = lerp(baseColor, highlightColor, pulse)
                val radius = size.height / 2f
                drawRoundRect(
                    color = color,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(radius, radius),
                )
            },
    )
}

@Composable
private fun SkeletonCard(
    height: Dp,
    shape: androidx.compose.ui.graphics.Shape,
    baseColor: Color,
    highlightColor: Color,
    pulse: Float,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val color = lerp(baseColor, highlightColor, pulse)
                    val corner = 8.dp.toPx()
                    val pad = 16.dp.toPx()
                    val barHeight = 14.dp.toPx()
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(pad, pad),
                        size = Size((size.width - pad * 2) * 0.68f, barHeight),
                        cornerRadius = CornerRadius(corner, corner),
                    )
                    if (size.height > 64.dp.toPx()) {
                        drawRoundRect(
                            color = color.copy(alpha = 0.72f),
                            topLeft = Offset(pad, pad + barHeight + 10.dp.toPx()),
                            size = Size((size.width - pad * 2) * 0.42f, 11.dp.toPx()),
                            cornerRadius = CornerRadius(corner, corner),
                        )
                    }
                },
        )
    }
}

@Composable
fun KronoErrorView(
    title: String,
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    retryLabel: String = "Reintentar",
    icon: ImageVector = Icons.Rounded.ErrorOutline,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .verticalScroll(rememberScrollState())
                .padding(KronoSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.40f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            Spacer(modifier = Modifier.height(KronoSpacing.lg))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(KronoSpacing.sm))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
            Spacer(modifier = Modifier.height(KronoSpacing.xl))
            FilledTonalButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(KronoSpacing.sm))
                Text(text = retryLabel)
            }
        }
    }
}

@Composable
fun KronoEmptyView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .verticalScroll(rememberScrollState())
                .padding(KronoSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(modifier = Modifier.height(KronoSpacing.lg))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(modifier = Modifier.height(KronoSpacing.sm))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(KronoSpacing.xl))
                Button(
                    onClick = onAction,
                    modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                ) {
                    Text(text = actionLabel)
                }
            }
            if (!secondaryActionLabel.isNullOrBlank() && onSecondaryAction != null) {
                Spacer(modifier = Modifier.height(KronoSpacing.sm))
                OutlinedButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                ) {
                    Text(text = secondaryActionLabel)
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun KronoEmptyViewPreview() {
    KronoTheme {
        Surface {
            KronoEmptyView(
                icon = Icons.Rounded.Inbox,
                title = "Todo despejado por hoy",
                subtitle = "Crea tu primera tarea y añade recordatorios para no perder ninguna fecha límite.",
                actionLabel = "Crear tarea",
                onAction = {},
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun KronoErrorViewPreview() {
    KronoTheme {
        Surface {
            KronoErrorView(
                title = "No se pudieron cargar las tareas",
                message = "Ocurrió un problema al consultar los datos locales. Inténtalo nuevamente.",
                onRetry = {},
            )
        }
    }
}
