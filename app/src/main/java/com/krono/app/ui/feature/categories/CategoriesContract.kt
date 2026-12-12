package com.krono.app.ui.feature.categories

import androidx.compose.runtime.Immutable
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.CategoryWithTaskCount
import com.krono.app.ui.theme.KronoCategoryPalette
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class CategoryDialogState(
    val categoryId: Long? = null,
    val name: String = "",
    val selectedColorHex: Long = KronoCategoryPalette.PERSONAL_ARGB,
    val selectedIconName: String = Category.DEFAULT_ICON_NAME,
    val nameError: String? = null,
    val isSaving: Boolean = false,
) {
    val isEditMode: Boolean get() = categoryId != null
}

@Immutable
data class CategoriesUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val defaultCategories: ImmutableList<CategoryWithTaskCount> = persistentListOf(),
    val customCategories: ImmutableList<CategoryWithTaskCount> = persistentListOf(),
    val dialogState: CategoryDialogState? = null,
    val categoryPendingDelete: CategoryWithTaskCount? = null,
) {
    val isEmpty: Boolean
        get() = !isLoading && errorMessage == null &&
            defaultCategories.isEmpty() && customCategories.isEmpty()
}

sealed interface CategoriesUiEvent {
    data object OpenCreateDialog : CategoriesUiEvent
    data class OpenEditDialog(val item: CategoryWithTaskCount) : CategoriesUiEvent
    data object DismissDialog : CategoriesUiEvent
    data class DialogNameChanged(val name: String) : CategoriesUiEvent
    data class DialogColorSelected(val colorHex: Long) : CategoriesUiEvent
    data class DialogIconSelected(val iconName: String) : CategoriesUiEvent
    data object SaveCategory : CategoriesUiEvent
    data class RequestDelete(val item: CategoryWithTaskCount) : CategoriesUiEvent
    data object DismissDelete : CategoriesUiEvent
    data object ConfirmDelete : CategoriesUiEvent
    data object Retry : CategoriesUiEvent
}

sealed interface CategoriesUiEffect {
    data class ShowSnackbar(val message: String) : CategoriesUiEffect
}
