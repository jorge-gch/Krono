package com.krono.app.domain.usecase.category

import com.krono.app.domain.repository.CategoryRepository
import javax.inject.Inject

class EnsureDefaultCategoriesUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository,
) {
    suspend operator fun invoke() {
        categoryRepository.ensureDefaultCategories()
    }
}
