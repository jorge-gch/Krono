package com.krono.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

@Immutable
data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * Maps persisted category icon keys to Material Rounded icons and provides the curated
 * selectable icon set for custom categories.
 */
object CategoryIconMapper {

    val selectableIcons: List<CategoryIconOption> = listOf(
        CategoryIconOption(key = "label", label = "Etiqueta", icon = Icons.AutoMirrored.Rounded.Label),
        CategoryIconOption(key = "person", label = "Personal", icon = Icons.Rounded.Person),
        CategoryIconOption(key = "school", label = "Estudio", icon = Icons.Rounded.School),
        CategoryIconOption(key = "work", label = "Trabajo", icon = Icons.Rounded.Work),
        CategoryIconOption(key = "favorite", label = "Salud", icon = Icons.Rounded.Favorite),
        CategoryIconOption(key = "shopping_bag", label = "Compras", icon = Icons.Rounded.ShoppingBag),
        CategoryIconOption(key = "home", label = "Hogar", icon = Icons.Rounded.Home),
        CategoryIconOption(key = "fitness_center", label = "Ejercicio", icon = Icons.Rounded.FitnessCenter),
        CategoryIconOption(key = "wallet", label = "Finanzas", icon = Icons.Rounded.AccountBalanceWallet),
        CategoryIconOption(key = "menu_book", label = "Lectura", icon = Icons.AutoMirrored.Rounded.MenuBook),
        CategoryIconOption(key = "flight", label = "Viajes", icon = Icons.Rounded.Flight),
        CategoryIconOption(key = "star", label = "Destacado", icon = Icons.Rounded.Star),
        CategoryIconOption(key = "code", label = "Proyecto", icon = Icons.Rounded.Code),
        CategoryIconOption(key = "pets", label = "Mascotas", icon = Icons.Rounded.Pets),
        CategoryIconOption(key = "music_note", label = "Ocio", icon = Icons.Rounded.MusicNote),
        CategoryIconOption(key = "build", label = "Trámites", icon = Icons.Rounded.Build),
    )

    private val iconMap: Map<String, ImageVector> = selectableIcons.associate { it.key to it.icon }

    fun mapIcon(iconName: String): ImageVector =
        iconMap[iconName.trim().lowercase()] ?: Icons.AutoMirrored.Rounded.Label
}
