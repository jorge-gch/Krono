package com.krono.app.domain.model

data class Category(
    val id: Long = 0L,
    val name: String,
    val colorHex: Long,
    val iconName: String = DEFAULT_ICON_NAME,
    val isDefault: Boolean = false,
    val systemKey: String? = null,
    val sortOrder: Int = 0,
    val createdAtMillis: Long = 0L,
) {
    companion object {
        const val DEFAULT_ICON_NAME = "label"
        const val KEY_PERSONAL = "PERSONAL"
        const val KEY_UNIVERSITY = "UNIVERSITY"
        const val KEY_WORK = "WORK"
        const val KEY_HEALTH = "HEALTH"
        const val KEY_SHOPPING = "SHOPPING"
        const val KEY_OTHER = "OTHER"
    }
}

data class CategoryWithTaskCount(
    val category: Category,
    val totalTaskCount: Int,
    val pendingTaskCount: Int,
    val completedTaskCount: Int,
)
