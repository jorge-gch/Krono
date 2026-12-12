package com.krono.app.data.local.database

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.krono.app.data.local.entity.CategoryEntity
import com.krono.app.domain.model.Category

object DefaultCategoriesSeed {

    data class SeedCategory(
        val name: String,
        val colorHex: Long,
        val iconName: String,
        val systemKey: String,
        val sortOrder: Int,
    )

    val entries: List<SeedCategory> = listOf(
        SeedCategory(
            name = "Personal",
            colorHex = 0xFF6366F1L,
            iconName = "person",
            systemKey = Category.KEY_PERSONAL,
            sortOrder = 0,
        ),
        SeedCategory(
            name = "Universidad",
            colorHex = 0xFF8B5CF6L,
            iconName = "school",
            systemKey = Category.KEY_UNIVERSITY,
            sortOrder = 1,
        ),
        SeedCategory(
            name = "Trabajo",
            colorHex = 0xFF0284C7L,
            iconName = "work",
            systemKey = Category.KEY_WORK,
            sortOrder = 2,
        ),
        SeedCategory(
            name = "Salud",
            colorHex = 0xFF10B981L,
            iconName = "favorite",
            systemKey = Category.KEY_HEALTH,
            sortOrder = 3,
        ),
        SeedCategory(
            name = "Compras",
            colorHex = 0xFFF59E0BL,
            iconName = "shopping_bag",
            systemKey = Category.KEY_SHOPPING,
            sortOrder = 4,
        ),
        SeedCategory(
            name = "Otros",
            colorHex = 0xFF64748BL,
            iconName = "label",
            systemKey = Category.KEY_OTHER,
            sortOrder = 5,
        ),
    )

    fun toEntities(createdAtMillis: Long): List<CategoryEntity> = entries.map { seed ->
        CategoryEntity(
            name = seed.name,
            colorHex = seed.colorHex,
            iconName = seed.iconName,
            isDefault = true,
            systemKey = seed.systemKey,
            sortOrder = seed.sortOrder,
            createdAt = createdAtMillis,
        )
    }
}

class KronoDatabaseCallback : RoomDatabase.Callback() {

    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        val now = System.currentTimeMillis()
        DefaultCategoriesSeed.entries.forEach { seed ->
            db.execSQL(
                """
                INSERT OR IGNORE INTO categories
                    (name, color_hex, icon_name, is_default, system_key, sort_order, created_at)
                VALUES (?, ?, ?, 1, ?, ?, ?)
                """.trimIndent(),
                arrayOf<Any>(
                    seed.name,
                    seed.colorHex,
                    seed.iconName,
                    seed.systemKey,
                    seed.sortOrder,
                    now,
                ),
            )
        }
    }
}
