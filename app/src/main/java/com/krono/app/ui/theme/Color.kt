package com.krono.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Brand & primary palette (Indigo productivity)
val KronoIndigoLight = Color(0xFF3B5BDB)
val KronoOnIndigoLight = Color(0xFFFFFFFF)
val KronoIndigoContainerLight = Color(0xFFDCE4FF)
val KronoOnIndigoContainerLight = Color(0xFF0B1F66)

val KronoIndigoDark = Color(0xFF9DB4FF)
val KronoOnIndigoDark = Color(0xFF0E2472)
val KronoIndigoContainerDark = Color(0xFF223BA3)
val KronoOnIndigoContainerDark = Color(0xFFDCE4FF)

// Secondary slate blue palette
val KronoSecondaryLight = Color(0xFF4E5D78)
val KronoOnSecondaryLight = Color(0xFFFFFFFF)
val KronoSecondaryContainerLight = Color(0xFFD6E2F7)
val KronoOnSecondaryContainerLight = Color(0xFF131F36)

val KronoSecondaryDark = Color(0xFFB7C7E3)
val KronoOnSecondaryDark = Color(0xFF213048)
val KronoSecondaryContainerDark = Color(0xFF374660)
val KronoOnSecondaryContainerDark = Color(0xFFD6E2F7)

// Tertiary teal progress palette
val KronoTertiaryLight = Color(0xFF0F766E)
val KronoOnTertiaryLight = Color(0xFFFFFFFF)
val KronoTertiaryContainerLight = Color(0xFFCCFBF1)
val KronoOnTertiaryContainerLight = Color(0xFF042F2E)

val KronoTertiaryDark = Color(0xFF5EEAD4)
val KronoOnTertiaryDark = Color(0xFF003733)
val KronoTertiaryContainerDark = Color(0xFF0D5952)
val KronoOnTertiaryContainerDark = Color(0xFFCCFBF1)

// Error / Overdue palette
val KronoErrorLight = Color(0xFFC62828)
val KronoOnErrorLight = Color(0xFFFFFFFF)
val KronoErrorContainerLight = Color(0xFFFFDAD6)
val KronoOnErrorContainerLight = Color(0xFF410002)

val KronoErrorDark = Color(0xFFFFB4AB)
val KronoOnErrorDark = Color(0xFF690005)
val KronoErrorContainerDark = Color(0xFF93000A)
val KronoOnErrorContainerDark = Color(0xFFFFDAD6)

// Light neutral tonal surfaces
val KronoSurfaceLight = Color(0xFFF8FAFC)
val KronoOnSurfaceLight = Color(0xFF0F172A)
val KronoOnSurfaceVariantLight = Color(0xFF475569)
val KronoSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val KronoSurfaceContainerLowLight = Color(0xFFF1F5F9)
val KronoSurfaceContainerLight = Color(0xFFEBF0F6)
val KronoSurfaceContainerHighLight = Color(0xFFE2E8F0)
val KronoSurfaceContainerHighestLight = Color(0xFFD8E0EB)
val KronoOutlineLight = Color(0xFF94A3B8)
val KronoOutlineVariantLight = Color(0xFFE2E8F0)

// Dark slate tonal surfaces (avoids pure #000000 to prevent OLED halation)
val KronoSurfaceDark = Color(0xFF0F131A)
val KronoOnSurfaceDark = Color(0xFFE6ECF5)
val KronoOnSurfaceVariantDark = Color(0xFF9AA7BC)
val KronoSurfaceContainerLowestDark = Color(0xFF0A0D12)
val KronoSurfaceContainerLowDark = Color(0xFF151B24)
val KronoSurfaceContainerDark = Color(0xFF1B222E)
val KronoSurfaceContainerHighDark = Color(0xFF232B3A)
val KronoSurfaceContainerHighestDark = Color(0xFF2C3648)
val KronoOutlineDark = Color(0xFF64748B)
val KronoOutlineVariantDark = Color(0xFF2B3547)

val KronoLightColorScheme = lightColorScheme(
    primary = KronoIndigoLight,
    onPrimary = KronoOnIndigoLight,
    primaryContainer = KronoIndigoContainerLight,
    onPrimaryContainer = KronoOnIndigoContainerLight,
    secondary = KronoSecondaryLight,
    onSecondary = KronoOnSecondaryLight,
    secondaryContainer = KronoSecondaryContainerLight,
    onSecondaryContainer = KronoOnSecondaryContainerLight,
    tertiary = KronoTertiaryLight,
    onTertiary = KronoOnTertiaryLight,
    tertiaryContainer = KronoTertiaryContainerLight,
    onTertiaryContainer = KronoOnTertiaryContainerLight,
    error = KronoErrorLight,
    onError = KronoOnErrorLight,
    errorContainer = KronoErrorContainerLight,
    onErrorContainer = KronoOnErrorContainerLight,
    background = KronoSurfaceLight,
    onBackground = KronoOnSurfaceLight,
    surface = KronoSurfaceLight,
    onSurface = KronoOnSurfaceLight,
    surfaceVariant = KronoSurfaceContainerLight,
    onSurfaceVariant = KronoOnSurfaceVariantLight,
    surfaceTint = KronoIndigoLight,
    surfaceDim = KronoSurfaceContainerHighestLight,
    surfaceBright = KronoSurfaceContainerLowestLight,
    surfaceContainerLowest = KronoSurfaceContainerLowestLight,
    surfaceContainerLow = KronoSurfaceContainerLowLight,
    surfaceContainer = KronoSurfaceContainerLight,
    surfaceContainerHigh = KronoSurfaceContainerHighLight,
    surfaceContainerHighest = KronoSurfaceContainerHighestLight,
    outline = KronoOutlineLight,
    outlineVariant = KronoOutlineVariantLight,
    inverseSurface = Color(0xFF1E293B),
    inverseOnSurface = Color(0xFFF1F5F9),
    inversePrimary = KronoIndigoDark,
    scrim = Color(0xFF000000),
)

val KronoDarkColorScheme = darkColorScheme(
    primary = KronoIndigoDark,
    onPrimary = KronoOnIndigoDark,
    primaryContainer = KronoIndigoContainerDark,
    onPrimaryContainer = KronoOnIndigoContainerDark,
    secondary = KronoSecondaryDark,
    onSecondary = KronoOnSecondaryDark,
    secondaryContainer = KronoSecondaryContainerDark,
    onSecondaryContainer = KronoOnSecondaryContainerDark,
    tertiary = KronoTertiaryDark,
    onTertiary = KronoOnTertiaryDark,
    tertiaryContainer = KronoTertiaryContainerDark,
    onTertiaryContainer = KronoOnTertiaryContainerDark,
    error = KronoErrorDark,
    onError = KronoOnErrorDark,
    errorContainer = KronoErrorContainerDark,
    onErrorContainer = KronoOnErrorContainerDark,
    background = KronoSurfaceDark,
    onBackground = KronoOnSurfaceDark,
    surface = KronoSurfaceDark,
    onSurface = KronoOnSurfaceDark,
    surfaceVariant = KronoSurfaceContainerDark,
    onSurfaceVariant = KronoOnSurfaceVariantDark,
    surfaceTint = KronoIndigoDark,
    surfaceDim = KronoSurfaceContainerLowestDark,
    surfaceBright = KronoSurfaceContainerHighestDark,
    surfaceContainerLowest = KronoSurfaceContainerLowestDark,
    surfaceContainerLow = KronoSurfaceContainerLowDark,
    surfaceContainer = KronoSurfaceContainerDark,
    surfaceContainerHigh = KronoSurfaceContainerHighDark,
    surfaceContainerHighest = KronoSurfaceContainerHighestDark,
    outline = KronoOutlineDark,
    outlineVariant = KronoOutlineVariantDark,
    inverseSurface = KronoOnSurfaceDark,
    inverseOnSurface = KronoSurfaceContainerLowDark,
    inversePrimary = KronoIndigoLight,
    scrim = Color(0xFF000000),
)
