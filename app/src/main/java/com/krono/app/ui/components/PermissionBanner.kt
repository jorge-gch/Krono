package com.krono.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.krono.app.ui.theme.KronoSpacing
import com.krono.app.ui.theme.KronoTheme
import com.krono.app.ui.theme.kronoColors

enum class PermissionBannerSeverity {
    INFO,
    WARNING,
    CRITICAL,
}

/**
 * Non-intrusive Material Design 3 banner used to surface actionable notices for
 * POST_NOTIFICATIONS, SCHEDULE_EXACT_ALARM, or OEM battery optimization guidance.
 */
@Composable
fun PermissionBanner(
    title: String,
    message: String,
    actionLabel: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.NotificationsOff,
    severity: PermissionBannerSeverity = PermissionBannerSeverity.WARNING,
    onDismiss: (() -> Unit)? = null,
    dismissContentDescription: String = "Descartar aviso",
) {
    val extendedColors = MaterialTheme.kronoColors
    val containerColor = when (severity) {
        PermissionBannerSeverity.INFO -> MaterialTheme.colorScheme.primaryContainer
        PermissionBannerSeverity.WARNING -> extendedColors.warningContainer
        PermissionBannerSeverity.CRITICAL -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (severity) {
        PermissionBannerSeverity.INFO -> MaterialTheme.colorScheme.onPrimaryContainer
        PermissionBannerSeverity.WARNING -> extendedColors.onWarningContainer
        PermissionBannerSeverity.CRITICAL -> MaterialTheme.colorScheme.onErrorContainer
    }
    val accentColor = when (severity) {
        PermissionBannerSeverity.INFO -> MaterialTheme.colorScheme.primary
        PermissionBannerSeverity.WARNING -> extendedColors.warning
        PermissionBannerSeverity.CRITICAL -> MaterialTheme.colorScheme.error
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = accentColor.copy(alpha = 0.28f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = KronoSpacing.lg,
                    end = if (onDismiss != null) KronoSpacing.xs else KronoSpacing.lg,
                    top = KronoSpacing.md,
                    bottom = KronoSpacing.md,
                ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = accentColor,
                )
                Spacer(modifier = Modifier.width(KronoSpacing.sm))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
                if (onDismiss != null) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = dismissContentDescription,
                            tint = contentColor,
                        )
                    }
                }
            }

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor.copy(alpha = 0.9f),
                modifier = Modifier.padding(
                    top = if (onDismiss != null) 0.dp else KronoSpacing.xs,
                    end = if (onDismiss != null) KronoSpacing.md else 0.dp,
                ),
            )

            Spacer(modifier = Modifier.height(KronoSpacing.md))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = if (onDismiss != null) KronoSpacing.md else 0.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                FilledTonalButton(
                    onClick = onActionClick,
                    modifier = Modifier.heightIn(min = KronoSpacing.minTouchTarget),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = accentColor.copy(alpha = 0.16f),
                        contentColor = contentColor,
                    ),
                ) {
                    Text(text = actionLabel)
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun PermissionBannerWarningPreview() {
    KronoTheme {
        Surface {
            PermissionBanner(
                title = "Recordatorios al minuto exacto",
                message = "Permite Alarmas y recordatorios en Ajustes para recibir avisos exactos. Mientras tanto, Krono usará avisos aproximados.",
                actionLabel = "Activar en Ajustes",
                onActionClick = {},
                icon = Icons.Rounded.Alarm,
                severity = PermissionBannerSeverity.WARNING,
                onDismiss = {},
                modifier = Modifier.padding(KronoSpacing.lg),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun PermissionBannerCriticalPreview() {
    KronoTheme {
        Surface {
            PermissionBanner(
                title = "Notificaciones desactivadas",
                message = "Activa las notificaciones para recibir avisos anticipados antes de tus fechas límite.",
                actionLabel = "Activar",
                onActionClick = {},
                icon = Icons.Rounded.NotificationsOff,
                severity = PermissionBannerSeverity.CRITICAL,
                modifier = Modifier.padding(KronoSpacing.lg),
            )
        }
    }
}
