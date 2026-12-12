package com.krono.app.ui.navigation

import android.os.Bundle
import androidx.navigation.NavType
import kotlin.reflect.KType
import kotlin.reflect.typeOf
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes for Krono.
 */
@Serializable
data object DashboardRoute

@Serializable
data object CalendarRoute

@Serializable
data object TasksRoute

@Serializable
data object StatisticsRoute

@Serializable
data object SettingsRoute

@Serializable
data class TaskDetailRoute(val taskId: Long)

@Serializable
data object CategoriesRoute

@Serializable
data class TaskEditorRoute(
    val taskId: Long? = null,
    val initialDateEpochDay: Long? = null,
)

/**
 * Custom NavType enabling nullable [Long?] arguments in Navigation Compose 2.8.x while storing
 * native Long values in the underlying [Bundle] so `SavedStateHandle.get<Long>(key)` works cleanly.
 */
val NullableLongNavType: NavType<Long?> = object : NavType<Long?>(isNullableAllowed = true) {
    override fun get(bundle: Bundle, key: String): Long? =
        if (bundle.containsKey(key)) bundle.getLong(key) else null

    override fun parseValue(value: String): Long? =
        if (value == NULL_SENTINEL || value.isBlank()) null else value.toLong()

    override fun put(bundle: Bundle, key: String, value: Long?) {
        if (value != null) {
            bundle.putLong(key, value)
        } else {
            bundle.remove(key)
        }
    }

    override fun serializeAsValue(value: Long?): String = value?.toString() ?: NULL_SENTINEL

    private val NULL_SENTINEL = "null"
}

val TaskEditorTypeMap: Map<KType, NavType<*>> = mapOf(
    typeOf<Long?>() to NullableLongNavType,
)
