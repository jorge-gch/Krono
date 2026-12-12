package com.krono.app.ui.feature.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.krono.app.core.common.AppResult
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.CategoryWithTaskCount
import com.krono.app.domain.usecase.category.DeleteCategoryUseCase
import com.krono.app.domain.usecase.category.ObserveCategoriesUseCase
import com.krono.app.domain.usecase.category.SaveCategoryUseCase
import com.krono.app.ui.theme.KronoCategoryPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val observeCategoriesUseCase: ObserveCategoriesUseCase,
    private val saveCategoryUseCase: SaveCategoryUseCase,
    private val deleteCategoryUseCase: DeleteCategoryUseCase,
) : ViewModel() {

    private sealed interface LoadState {
        data object Loading : LoadState
        data class Content(val categories: List<CategoryWithTaskCount>) : LoadState
        data class Error(val message: String) : LoadState
    }

    private data class OverlayState(
        val dialogState: CategoryDialogState? = null,
        val categoryPendingDelete: CategoryWithTaskCount? = null,
    )

    private val retryTrigger = MutableStateFlow(0)
    private val overlayState = MutableStateFlow(OverlayState())

    private val _effects = Channel<CategoriesUiEffect>(Channel.BUFFERED)
    val effects: Flow<CategoriesUiEffect> = _effects.receiveAsFlow()

    private val categoriesLoadFlow: Flow<LoadState> = retryTrigger.flatMapLatest {
        observeCategoriesUseCase()
            .map<List<CategoryWithTaskCount>, LoadState> { LoadState.Content(it) }
            .onStart { emit(LoadState.Loading) }
            .catch { throwable ->
                emit(
                    LoadState.Error(
                        throwable.message?.takeIf { it.isNotBlank() }
                            ?: "No se pudieron cargar las categorías.",
                    ),
                )
            }
    }

    val uiState: StateFlow<CategoriesUiState> = combine(
        categoriesLoadFlow,
        overlayState,
    ) { loadState, overlay ->
        val all = (loadState as? LoadState.Content)?.categories.orEmpty()
        CategoriesUiState(
            isLoading = loadState is LoadState.Loading,
            errorMessage = (loadState as? LoadState.Error)?.message,
            defaultCategories = all.filter { it.category.isDefault }.toImmutableList(),
            customCategories = all.filter { !it.category.isDefault }.toImmutableList(),
            dialogState = overlay.dialogState,
            categoryPendingDelete = overlay.categoryPendingDelete,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CategoriesUiState(),
    )

    fun onEvent(event: CategoriesUiEvent) {
        when (event) {
            CategoriesUiEvent.OpenCreateDialog -> {
                overlayState.update {
                    it.copy(
                        dialogState = CategoryDialogState(
                            selectedColorHex = KronoCategoryPalette.ROSE_ARGB,
                            selectedIconName = Category.DEFAULT_ICON_NAME,
                        ),
                    )
                }
            }

            is CategoriesUiEvent.OpenEditDialog -> {
                val category = event.item.category
                if (category.isDefault) return
                overlayState.update {
                    it.copy(
                        dialogState = CategoryDialogState(
                            categoryId = category.id,
                            name = category.name,
                            selectedColorHex = category.colorHex,
                            selectedIconName = category.iconName,
                        ),
                    )
                }
            }

            CategoriesUiEvent.DismissDialog -> {
                if (overlayState.value.dialogState?.isSaving == true) return
                overlayState.update { it.copy(dialogState = null) }
            }

            is CategoriesUiEvent.DialogNameChanged -> {
                overlayState.update { current ->
                    current.copy(
                        dialogState = current.dialogState?.copy(
                            name = event.name.take(MAX_CATEGORY_NAME_LENGTH),
                            nameError = null,
                        ),
                    )
                }
            }

            is CategoriesUiEvent.DialogColorSelected -> {
                overlayState.update { current ->
                    current.copy(
                        dialogState = current.dialogState?.copy(selectedColorHex = event.colorHex),
                    )
                }
            }

            is CategoriesUiEvent.DialogIconSelected -> {
                overlayState.update { current ->
                    current.copy(
                        dialogState = current.dialogState?.copy(selectedIconName = event.iconName),
                    )
                }
            }

            CategoriesUiEvent.SaveCategory -> saveCategory()

            is CategoriesUiEvent.RequestDelete -> {
                if (event.item.category.isDefault) return
                overlayState.update { it.copy(categoryPendingDelete = event.item) }
            }

            CategoriesUiEvent.DismissDelete -> {
                overlayState.update { it.copy(categoryPendingDelete = null) }
            }

            CategoriesUiEvent.ConfirmDelete -> deleteCategory()

            CategoriesUiEvent.Retry -> retryTrigger.update { it + 1 }
        }
    }

    private fun saveCategory() {
        val dialog = overlayState.value.dialogState ?: return
        if (dialog.isSaving) return

        val trimmedName = dialog.name.trim()
        if (trimmedName.isEmpty()) {
            overlayState.update { current ->
                current.copy(
                    dialogState = current.dialogState?.copy(
                        nameError = "El nombre de la categoría es obligatorio",
                    ),
                )
            }
            return
        }

        overlayState.update { current ->
            current.copy(
                dialogState = current.dialogState?.copy(isSaving = true, nameError = null),
            )
        }

        viewModelScope.launch {
            when (
                val result = saveCategoryUseCase(
                    categoryId = dialog.categoryId,
                    name = trimmedName,
                    colorHex = dialog.selectedColorHex,
                    iconName = dialog.selectedIconName,
                )
            ) {
                is AppResult.Success -> {
                    overlayState.update { it.copy(dialogState = null) }
                    val message = if (dialog.isEditMode) {
                        "Categoría actualizada"
                    } else {
                        "Categoría creada"
                    }
                    _effects.send(CategoriesUiEffect.ShowSnackbar(message))
                }

                is AppResult.Error -> {
                    overlayState.update { current ->
                        current.copy(
                            dialogState = current.dialogState?.copy(
                                isSaving = false,
                                nameError = result.message,
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun deleteCategory() {
        val target = overlayState.value.categoryPendingDelete ?: return
        if (target.category.isDefault) {
            overlayState.update { it.copy(categoryPendingDelete = null) }
            return
        }
        overlayState.update { it.copy(categoryPendingDelete = null) }

        viewModelScope.launch {
            when (val result = deleteCategoryUseCase(target.category.id)) {
                is AppResult.Success -> {
                    val msg = if (target.totalTaskCount > 0) {
                        "Categoría eliminada (${target.totalTaskCount} tareas reasignadas a Otros)"
                    } else {
                        "Categoría eliminada"
                    }
                    _effects.send(CategoriesUiEffect.ShowSnackbar(msg))
                }

                is AppResult.Error -> {
                    _effects.send(CategoriesUiEffect.ShowSnackbar(result.message))
                }
            }
        }
    }

    companion object {
        const val MAX_CATEGORY_NAME_LENGTH = SaveCategoryUseCase.MAX_CATEGORY_NAME_LENGTH
    }
}
