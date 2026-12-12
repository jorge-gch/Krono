package com.krono.app.domain.usecase.category

import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.domain.model.Category
import com.krono.app.domain.repository.CategoryRepository
import com.krono.app.testutil.FakeClockProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class CategoryUseCasesTest {

    private lateinit var categoryRepository: CategoryRepository
    private lateinit var clockProvider: FakeClockProvider

    @Before
    fun setUp() {
        categoryRepository = mockk(relaxed = true)
        clockProvider = FakeClockProvider()
    }

    @Test
    fun saveCategoryUseCase_validatesBlankDuplicateAndCreatesCustomCategory() = runTest {
        val useCase = SaveCategoryUseCase(categoryRepository, clockProvider)

        assertThat(useCase(name = "   ", colorHex = 0xFF10B981L)).isInstanceOf(AppResult.Error::class.java)

        coEvery { categoryRepository.existsByNameIgnoreCase("Deporte", null) } returns true
        assertThat(useCase(name = "Deporte", colorHex = 0xFF10B981L)).isInstanceOf(AppResult.Error::class.java)

        coEvery { categoryRepository.existsByNameIgnoreCase("Lectura", null) } returns false
        coEvery { categoryRepository.getAllCategories() } returns listOf(
            Category(id = 6L, name = "Otros", colorHex = 0xFF64748BL, isDefault = true, sortOrder = 5),
        )
        coEvery { categoryRepository.insertCategory(any()) } returns 7L

        val result = useCase(name = "  Lectura ", colorHex = 0xFFEC4899L, iconName = "book")
        assertThat(result).isEqualTo(AppResult.Success(7L))
    }

    @Test
    fun deleteCategoryUseCase_blocksDefaultsAndReassignsCustomToOther() = runTest {
        val useCase = DeleteCategoryUseCase(categoryRepository)

        coEvery { categoryRepository.getCategoryById(1L) } returns Category(
            id = 1L,
            name = "Personal",
            colorHex = 0xFF6366F1L,
            isDefault = true,
            systemKey = Category.KEY_PERSONAL,
        )
        assertThat(useCase(1L)).isInstanceOf(AppResult.Error::class.java)

        coEvery { categoryRepository.getCategoryById(9L) } returns Category(
            id = 9L,
            name = "Viajes",
            colorHex = 0xFF06B6D4L,
            isDefault = false,
        )
        coEvery { categoryRepository.getCategoryBySystemKey(Category.KEY_OTHER) } returns Category(
            id = 6L,
            name = "Otros",
            colorHex = 0xFF64748BL,
            isDefault = true,
            systemKey = Category.KEY_OTHER,
        )

        val deleteResult = useCase(9L)
        assertThat(deleteResult).isEqualTo(AppResult.Success(Unit))
        coVerify(exactly = 1) { categoryRepository.deleteCustomCategoryAndReassign(9L, 6L) }
    }

    @Test
    fun ensureDefaultCategoriesUseCase_delegatesToRepository() = runTest {
        val useCase = EnsureDefaultCategoriesUseCase(categoryRepository)
        useCase()
        coVerify(exactly = 1) { categoryRepository.ensureDefaultCategories() }
    }
}
