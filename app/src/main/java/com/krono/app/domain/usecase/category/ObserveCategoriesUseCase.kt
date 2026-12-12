package com.krono.app.domain.usecase.category

import com.krono.app.domain.model.Category
import com.krono.app.domain.model.CategoryWithTaskCount
import com.krono.app.domain.repository.CategoryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ObserveCategoriesUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository,
) {
    operator fun invoke(): Flow<List<CategoryWithTaskCount>> =
        categoryRepository.observeCategoriesWithTaskCount()

    fun observeCategories(): Flow<List<Category>> =
        categoryRepository.observeAllCategories()
}
