package com.krono.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material Design 3 window width classes used to adapt Krono's navigation chrome,
 * horizontal margins, pane layout, and readable max line widths.
 */
enum class KronoWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED,
}

@Immutable
data class KronoWindowLayoutInfo(
    val widthClass: KronoWindowWidthClass,
    val horizontalMargin: Dp,
    val contentMaxWidth: Dp,
    val formMaxWidth: Dp,
    val useNavigationRail: Boolean,
)

private val CompactLayoutInfo = KronoWindowLayoutInfo(
    widthClass = KronoWindowWidthClass.COMPACT,
    horizontalMargin = 16.dp,
    contentMaxWidth = Dp.Unspecified,
    formMaxWidth = Dp.Unspecified,
    useNavigationRail = false,
)

private val MediumLayoutInfo = KronoWindowLayoutInfo(
    widthClass = KronoWindowWidthClass.MEDIUM,
    horizontalMargin = 24.dp,
    contentMaxWidth = 840.dp,
    formMaxWidth = 680.dp,
    useNavigationRail = true,
)

private val ExpandedLayoutInfo = KronoWindowLayoutInfo(
    widthClass = KronoWindowWidthClass.EXPANDED,
    horizontalMargin = 24.dp,
    contentMaxWidth = 960.dp,
    formMaxWidth = 720.dp,
    useNavigationRail = true,
)

val LocalKronoWindowLayout = staticCompositionLocalOf { CompactLayoutInfo }

@Composable
fun rememberKronoWindowLayoutInfo(): KronoWindowLayoutInfo {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    return remember(screenWidthDp) {
        val width = screenWidthDp.dp
        when {
            width < 600.dp -> CompactLayoutInfo
            width < 840.dp -> MediumLayoutInfo
            else -> ExpandedLayoutInfo
        }
    }
}

/**
 * Convenient accessor for the current [KronoWindowLayoutInfo] inside [KronoTheme].
 */
val MaterialTheme.kronoLayout: KronoWindowLayoutInfo
    @Composable
    @ReadOnlyComposable
    get() = LocalKronoWindowLayout.current

/**
 * Centers content within a readable maximum width on medium/expanded screens while spanning
 * full available width on compact screens.
 */
@Composable
fun KronoAdaptiveContainer(
    maxWidth: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .then(
                    if (maxWidth != Dp.Unspecified) {
                        Modifier.widthIn(max = maxWidth)
                    } else {
                        Modifier
                    },
                )
                .fillMaxWidth(),
            content = content,
        )
    }
}
