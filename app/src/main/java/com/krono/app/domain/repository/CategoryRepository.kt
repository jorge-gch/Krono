package com.krono.app.domain.repository

import com.krono.app.domain.model.Category
import com.krono.app.domain.model.CategoryWithTaskCount
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    fun observeAllCategories(): Flow<List<Category>>
    fun observeCategoriesWithTaskCount(): Flow<List<CategoryWithTaskCount>>
    suspend fun getAllCategories(): List<Category>
    suspend fun getCategoryById(id: Long): Category?
    suspend fun getCategoryBySystemKey(systemKey: String): Category?
    suspend fun existsByNameIgnoreCase(name: String, excludeId: Long? = null): Boolean
    suspend fun insertCategory(category: Category): Long
    suspend fun updateCategory(category: Category)
    suspend fun deleteCustomCategoryAndReassign(categoryId: Long, targetCategoryId: Long?)
    suspend fun ensureDefaultCategories()
}
