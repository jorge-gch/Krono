package com.krono.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Semantic colors that remain stable regardless of Material You Dynamic Color so priorities,
 * completion states, and warnings preserve universal meaning and WCAG AA contrast.
 */
@Immutable
data class KronoExtendedColors(
    val isDark: Boolean,
    val priorityLow: Color,
    val priorityLowContainer: Color,
    val onPriorityLowContainer: Color,
    val priorityMedium: Color,
    val priorityMediumContainer: Color,
    val onPriorityMediumContainer: Color,
    val priorityHigh: Color,
    val priorityHighContainer: Color,
    val onPriorityHighContainer: Color,
    val priorityUrgent: Color,
    val priorityUrgentContainer: Color,
    val onPriorityUrgentContainer: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
)

val LightKronoExtendedColors = KronoExtendedColors(
    isDark = false,
    priorityLow = Color(0xFF475569),
    priorityLowContainer = Color(0xFFE2E8F0),
    onPriorityLowContainer = Color(0xFF1E293B),
    priorityMedium = Color(0xFF2563EB),
    priorityMediumContainer = Color(0xFFDBEAFE),
    onPriorityMediumContainer = Color(0xFF1E3A8A),
    priorityHigh = Color(0xFFD97706),
    priorityHighContainer = Color(0xFFFEF3C7),
    onPriorityHighContainer = Color(0xFF78350F),
    priorityUrgent = Color(0xFFDC2626),
    priorityUrgentContainer = Color(0xFFFEE2E2),
    onPriorityUrgentContainer = Color(0xFF7F1D1D),
    success = Color(0xFF15803D),
    successContainer = Color(0xFFDCFCE7),
    onSuccessContainer = Color(0xFF14532D),
    warning = Color(0xFFB45309),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF78350F),
)

val DarkKronoExtendedColors = KronoExtendedColors(
    isDark = true,
    priorityLow = Color(0xFF94A3B8),
    priorityLowContainer = Color(0xFF273244),
    onPriorityLowContainer = Color(0xFFE2E8F0),
    priorityMedium = Color(0xFF93C5FD),
    priorityMediumContainer = Color(0xFF1E3A5F),
    onPriorityMediumContainer = Color(0xFFDBEAFE),
    priorityHigh = Color(0xFFFCD34D),
    priorityHighContainer = Color(0xFF4A3310),
    onPriorityHighContainer = Color(0xFFFEF3C7),
    priorityUrgent = Color(0xFFFCA5A5),
    priorityUrgentContainer = Color(0xFF52181B),
    onPriorityUrgentContainer = Color(0xFFFEE2E2),
    success = Color(0xFF86EFAC),
    successContainer = Color(0xFF143D25),
    onSuccessContainer = Color(0xFFDCFCE7),
    warning = Color(0xFFFCD34D),
    warningContainer = Color(0xFF452E0D),
    onWarningContainer = Color(0xFFFEF3C7),
)

/**
 * Curated 12-color palette for default and user-created categories.
 * The first 6 match the seeded base categories (Personal, Universidad, Trabajo, Salud, Compras, Otros).
 */
@Immutable
data class CategoryColorOption(
    val name: String,
    val argb: Long,
) {
    val color: Color get() = Color(argb)
}

object KronoCategoryPalette {
    const val PERSONAL_ARGB: Long = 0xFF6366F1L
    const val UNIVERSITY_ARGB: Long = 0xFF8B5CF6L
    const val WORK_ARGB: Long = 0xFF0284C7L
    const val HEALTH_ARGB: Long = 0xFF10B981L
    const val SHOPPING_ARGB: Long = 0xFFF59E0BL
    const val OTHER_ARGB: Long = 0xFF64748BL

    const val ROSE_ARGB: Long = 0xFFEC4899L
    const val CORAL_ARGB: Long = 0xFFEF4444L
    const val ORANGE_ARGB: Long = 0xFFF97316L
    const val TEAL_ARGB: Long = 0xFF14B8A6L
    const val CYAN_ARGB: Long = 0xFF06B6D4L
    const val LIME_ARGB: Long = 0xFF65A30DL

    val options: List<CategoryColorOption> = listOf(
        CategoryColorOption(name = "Índigo", argb = PERSONAL_ARGB),
        CategoryColorOption(name = "Violeta", argb = UNIVERSITY_ARGB),
        CategoryColorOption(name = "Azul", argb = WORK_ARGB),
        CategoryColorOption(name = "Esmeralda", argb = HEALTH_ARGB),
        CategoryColorOption(name = "Ámbar", argb = SHOPPING_ARGB),
        CategoryColorOption(name = "Pizarra", argb = OTHER_ARGB),
        CategoryColorOption(name = "Rosa", argb = ROSE_ARGB),
        CategoryColorOption(name = "Coral", argb = CORAL_ARGB),
        CategoryColorOption(name = "Naranja", argb = ORANGE_ARGB),
        CategoryColorOption(name = "Turquesa", argb = TEAL_ARGB),
        CategoryColorOption(name = "Cian", argb = CYAN_ARGB),
        CategoryColorOption(name = "Oliva", argb = LIME_ARGB),
    )

    val argbValues: List<Long> = options.map { it.argb }

    /**
     * Soft tonal chip background derived from a category ARGB color.
     */
    fun chipContainerColor(argb: Long, darkTheme: Boolean): Color {
        return Color(argb).copy(alpha = if (darkTheme) 0.22f else 0.14f)
    }

    /**
     * Accessible foreground tint derived from a category ARGB color for chip labels and icons.
     */
    fun chipContentColor(argb: Long, darkTheme: Boolean): Color {
        val base = Color(argb)
        return if (darkTheme) {
            lerp(base, Color.White, 0.50f)
        } else {
            lerp(base, Color(0xFF0F172A), 0.48f)
        }
    }
}

val LocalKronoColors = staticCompositionLocalOf { LightKronoExtendedColors }
