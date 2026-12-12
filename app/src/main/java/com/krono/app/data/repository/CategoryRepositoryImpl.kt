package com.krono.app.data.repository

import androidx.room.withTransaction
import com.krono.app.core.time.ClockProvider
import com.krono.app.data.local.dao.CategoryDao
import com.krono.app.data.local.dao.TaskDao
import com.krono.app.data.local.database.DefaultCategoriesSeed
import com.krono.app.data.local.database.KronoDatabase
import com.krono.app.data.mapper.toDomain
import com.krono.app.data.mapper.toEntity
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.CategoryWithTaskCount
import com.krono.app.domain.repository.CategoryRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val database: KronoDatabase,
    private val categoryDao: CategoryDao,
    private val taskDao: TaskDao,
    private val clockProvider: ClockProvider,
) : CategoryRepository {

    override fun observeAllCategories(): Flow<List<Category>> =
        categoryDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeCategoriesWithTaskCount(): Flow<List<CategoryWithTaskCount>> =
        categoryDao.observeWithTaskCount().map { rows -> rows.map { it.toDomain() } }

    override suspend fun getAllCategories(): List<Category> =
        categoryDao.getAll().map { it.toDomain() }

    override suspend fun getCategoryById(id: Long): Category? =
        categoryDao.getById(id)?.toDomain()

    override suspend fun getCategoryBySystemKey(systemKey: String): Category? =
        categoryDao.getBySystemKey(systemKey)?.toDomain()

    override suspend fun existsByNameIgnoreCase(name: String, excludeId: Long?): Boolean =
        categoryDao.existsByNameIgnoreCase(name = name, excludeId = excludeId)

    override suspend fun insertCategory(category: Category): Long =
        categoryDao.insert(category.toEntity())

    override suspend fun updateCategory(category: Category) {
        categoryDao.update(category.toEntity())
    }

    override suspend fun deleteCustomCategoryAndReassign(
        categoryId: Long,
        targetCategoryId: Long?,
    ) {
        database.withTransaction {
            val existing = categoryDao.getById(categoryId) ?: return@withTransaction
            require(!existing.isDefault) {
                "No se puede eliminar una categoría predeterminada del sistema."
            }
            val safeTargetId = targetCategoryId?.takeIf { it != categoryId }
            taskDao.reassignCategory(
                sourceCategoryId = categoryId,
                targetCategoryId = safeTargetId,
            )
            categoryDao.deleteById(categoryId)
        }
    }

    override suspend fun ensureDefaultCategories() {
        val now = clockProvider.nowMillis()
        categoryDao.insertOrIgnore(DefaultCategoriesSeed.toEntities(now))
    }
}
