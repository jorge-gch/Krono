package com.krono.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.krono.app.data.local.entity.CategoryEntity
import com.krono.app.data.local.entity.CategoryWithTaskCountRow
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories ORDER BY sort_order ASC, name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query(
        """
        SELECT c.id, c.name, c.color_hex, c.icon_name, c.is_default, c.system_key, c.sort_order, c.created_at,
               COUNT(t.id) AS total_task_count,
               COALESCE(SUM(CASE WHEN t.status = 'PENDING' THEN 1 ELSE 0 END), 0) AS pending_task_count,
               COALESCE(SUM(CASE WHEN t.status = 'COMPLETED' THEN 1 ELSE 0 END), 0) AS completed_task_count
        FROM categories c
        LEFT JOIN tasks t ON t.category_id = c.id
        GROUP BY c.id
        ORDER BY c.sort_order ASC, c.name COLLATE NOCASE ASC
        """,
    )
    fun observeWithTaskCount(): Flow<List<CategoryWithTaskCountRow>>

    @Query("SELECT * FROM categories ORDER BY sort_order ASC, name COLLATE NOCASE ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE system_key = :systemKey LIMIT 1")
    suspend fun getBySystemKey(systemKey: String): CategoryEntity?

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM categories
            WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name))
              AND (:excludeId IS NULL OR id != :excludeId)
        )
        """,
    )
    suspend fun existsByNameIgnoreCase(name: String, excludeId: Long? = null): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOrIgnore(categories: List<CategoryEntity>): List<Long>

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM categories WHERE is_default = 0")
    suspend fun deleteAllCustomCategories()

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}
