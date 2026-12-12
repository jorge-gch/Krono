package com.krono.app.domain.usecase.category

import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.Category
import com.krono.app.domain.repository.CategoryRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class SaveCategoryUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val clockProvider: ClockProvider,
) {

    suspend operator fun invoke(
        categoryId: Long? = null,
        name: String,
        colorHex: Long,
        iconName: String = Category.DEFAULT_ICON_NAME,
    ): AppResult<Long> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return AppResult.Error("El nombre de la categoría es obligatorio.")
        }
        if (trimmedName.length > MAX_CATEGORY_NAME_LENGTH) {
            return AppResult.Error(
                "El nombre no puede superar $MAX_CATEGORY_NAME_LENGTH caracteres.",
            )
        }

        val normalizedIcon = iconName.trim().ifEmpty { Category.DEFAULT_ICON_NAME }

        return try {
            val duplicate = categoryRepository.existsByNameIgnoreCase(
                name = trimmedName,
                excludeId = categoryId,
            )
            if (duplicate) {
                return AppResult.Error("Ya existe una categoría con ese nombre.")
            }

            if (categoryId != null) {
                val existing = categoryRepository.getCategoryById(categoryId)
                    ?: return AppResult.Error("La categoría no existe.")
                if (existing.isDefault && !existing.name.equals(trimmedName, ignoreCase = false)) {
                    return AppResult.Error("No se puede renombrar una categoría predeterminada.")
                }

                val updated = existing.copy(
                    name = if (existing.isDefault) existing.name else trimmedName,
                    colorHex = colorHex,
                    iconName = normalizedIcon,
                )
                categoryRepository.updateCategory(updated)
                AppResult.Success(updated.id)
            } else {
                val nextSortOrder = (categoryRepository.getAllCategories().maxOfOrNull { it.sortOrder } ?: 5) + 1
                val created = Category(
                    id = 0L,
                    name = trimmedName,
                    colorHex = colorHex,
                    iconName = normalizedIcon,
                    isDefault = false,
                    systemKey = null,
                    sortOrder = nextSortOrder,
                    createdAtMillis = clockProvider.nowMillis(),
                )
                val newId = categoryRepository.insertCategory(created)
                AppResult.Success(newId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Error("No se pudo guardar la categoría.", e)
        }
    }

    companion object {
        const val MAX_CATEGORY_NAME_LENGTH = 40
    }
}
