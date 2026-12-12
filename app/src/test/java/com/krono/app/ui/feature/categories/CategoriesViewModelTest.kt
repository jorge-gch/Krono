package com.krono.app.ui.feature.categories

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.CategoryWithTaskCount
import com.krono.app.domain.usecase.category.DeleteCategoryUseCase
import com.krono.app.domain.usecase.category.ObserveCategoriesUseCase
import com.krono.app.domain.usecase.category.SaveCategoryUseCase
import com.krono.app.ui.theme.KronoCategoryPalette
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var observeCategoriesUseCase: ObserveCategoriesUseCase
    private lateinit var saveCategoryUseCase: SaveCategoryUseCase
    private lateinit var deleteCategoryUseCase: DeleteCategoryUseCase

    private val defaultPersonal = CategoryWithTaskCount(
        category = Category(
            id = 1L,
            name = "Personal",
            colorHex = KronoCategoryPalette.PERSONAL_ARGB,
            iconName = "person",
            isDefault = true,
            systemKey = Category.KEY_PERSONAL,
        ),
        totalTaskCount = 4,
        pendingTaskCount = 2,
        completedTaskCount = 2,
    )

    private val customGym = CategoryWithTaskCount(
        category = Category(
            id = 10L,
            name = "Gimnasio",
            colorHex = KronoCategoryPalette.TEAL_ARGB,
            iconName = "fitness_center",
            isDefault = false,
        ),
        totalTaskCount = 3,
        pendingTaskCount = 3,
        completedTaskCount = 0,
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        observeCategoriesUseCase = mockk()
        saveCategoryUseCase = mockk()
        deleteCategoryUseCase = mockk()

        every { observeCategoriesUseCase() } returns flowOf(listOf(defaultPersonal, customGym))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): CategoriesViewModel = CategoriesViewModel(
        observeCategoriesUseCase = observeCategoriesUseCase,
        saveCategoryUseCase = saveCategoryUseCase,
        deleteCategoryUseCase = deleteCategoryUseCase,
    )

    @Test
    fun `separates default and custom categories in uiState`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            advanceUntilIdle()
            val state = expectMostRecentItem()

            assertThat(state.isLoading).isFalse()
            assertThat(state.defaultCategories).containsExactly(defaultPersonal)
            assertThat(state.customCategories).containsExactly(customGym)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `creating custom category validates blank name and saves valid payload`() =
        runTest(testDispatcher) {
            coEvery {
                saveCategoryUseCase(
                    categoryId = null,
                    name = "Idiomas",
                    colorHex = KronoCategoryPalette.CYAN_ARGB,
                    iconName = "menu_book",
                )
            } returns AppResult.Success(11L)

            val viewModel = createViewModel()
            viewModel.effects.test {
                viewModel.uiState.test {
                    advanceUntilIdle()

                    viewModel.onEvent(CategoriesUiEvent.OpenCreateDialog)
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().dialogState).isNotNull()

                    viewModel.onEvent(CategoriesUiEvent.SaveCategory)
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().dialogState?.nameError).isNotNull()
                    coVerify(exactly = 0) { saveCategoryUseCase(any(), any(), any(), any()) }

                    viewModel.onEvent(CategoriesUiEvent.DialogNameChanged("Idiomas"))
                    viewModel.onEvent(
                        CategoriesUiEvent.DialogColorSelected(KronoCategoryPalette.CYAN_ARGB),
                    )
                    viewModel.onEvent(CategoriesUiEvent.DialogIconSelected("menu_book"))
                    viewModel.onEvent(CategoriesUiEvent.SaveCategory)
                    advanceUntilIdle()

                    assertThat(expectMostRecentItem().dialogState).isNull()
                    coVerify(exactly = 1) {
                        saveCategoryUseCase(
                            categoryId = null,
                            name = "Idiomas",
                            colorHex = KronoCategoryPalette.CYAN_ARGB,
                            iconName = "menu_book",
                        )
                    }
                    cancelAndIgnoreRemainingEvents()
                }
                val snackbar = awaitItem() as CategoriesUiEffect.ShowSnackbar
                assertThat(snackbar.message).contains("creada")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `deleting custom category opens confirmation and invokes delete use case`() =
        runTest(testDispatcher) {
            coEvery { deleteCategoryUseCase(10L) } returns AppResult.Success(Unit)

            val viewModel = createViewModel()
            viewModel.effects.test {
                viewModel.uiState.test {
                    advanceUntilIdle()

                    viewModel.onEvent(CategoriesUiEvent.RequestDelete(customGym))
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().categoryPendingDelete).isEqualTo(customGym)

                    viewModel.onEvent(CategoriesUiEvent.ConfirmDelete)
                    advanceUntilIdle()
                    assertThat(expectMostRecentItem().categoryPendingDelete).isNull()

                    coVerify(exactly = 1) { deleteCategoryUseCase(10L) }
                    cancelAndIgnoreRemainingEvents()
                }
                val snackbar = awaitItem() as CategoriesUiEffect.ShowSnackbar
                assertThat(snackbar.message).contains("Otros")
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `default categories are protected from edit and delete events`() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.uiState.test {
            advanceUntilIdle()

            viewModel.onEvent(CategoriesUiEvent.OpenEditDialog(defaultPersonal))
            viewModel.onEvent(CategoriesUiEvent.RequestDelete(defaultPersonal))
            advanceUntilIdle()

            val state = expectMostRecentItem()
            assertThat(state.dialogState).isNull()
            assertThat(state.categoryPendingDelete).isNull()
            coVerify(exactly = 0) { deleteCategoryUseCase(any()) }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
