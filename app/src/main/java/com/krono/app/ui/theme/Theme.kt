package com.krono.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext

/**
 * Root Material Design 3 theme for Krono.
 *
 * Uses Krono's curated brand palette by default to preserve identity and semantic contrast,
 * while optionally supporting Material You Dynamic Color on Android 12+ (API 31+).
 */
@Composable
fun KronoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> KronoDarkColorScheme
        else -> KronoLightColorScheme
    }

    val extendedColors = if (darkTheme) {
        DarkKronoExtendedColors
    } else {
        LightKronoExtendedColors
    }
    val windowLayout = rememberKronoWindowLayoutInfo()

    CompositionLocalProvider(
        LocalKronoColors provides extendedColors,
        LocalKronoWindowLayout provides windowLayout,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KronoTypography,
            shapes = KronoShapes,
            content = content,
        )
    }
}

/**
 * Convenient accessor for Krono's semantic extended colors inside any [KronoTheme] composable.
 */
val MaterialTheme.kronoColors: KronoExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalKronoColors.current
