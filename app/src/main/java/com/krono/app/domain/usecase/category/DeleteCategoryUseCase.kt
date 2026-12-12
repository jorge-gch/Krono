package com.krono.app.domain.usecase.category

import com.krono.app.core.common.AppResult
import com.krono.app.domain.model.Category
import com.krono.app.domain.repository.CategoryRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class DeleteCategoryUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository,
) {

    suspend operator fun invoke(categoryId: Long): AppResult<Unit> {
        return try {
            val category = categoryRepository.getCategoryById(categoryId)
                ?: return AppResult.Error("La categoría no existe.")

            if (category.isDefault) {
                return AppResult.Error("No se pueden eliminar las categorías predeterminadas.")
            }

            val otherCategoryId = categoryRepository.getCategoryBySystemKey(Category.KEY_OTHER)?.id
            categoryRepository.deleteCustomCategoryAndReassign(
                categoryId = category.id,
                targetCategoryId = otherCategoryId,
            )
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Error("No se pudo eliminar la categoría.", e)
        }
    }
}
