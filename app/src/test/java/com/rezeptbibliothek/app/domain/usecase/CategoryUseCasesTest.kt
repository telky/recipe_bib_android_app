package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.domain.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class CategoryUseCasesTest {

    private lateinit var repository: FakeCategoryRepository
    private lateinit var createCategoryUseCase: CreateCategoryUseCase
    private lateinit var deleteCategoryUseCase: DeleteCategoryUseCase
    private lateinit var getCategoriesUseCase: GetCategoriesUseCase

    @BeforeEach
    fun setUp() {
        repository = FakeCategoryRepository()
        createCategoryUseCase = CreateCategoryUseCase(repository)
        deleteCategoryUseCase = DeleteCategoryUseCase(repository)
        getCategoriesUseCase = GetCategoriesUseCase(repository)
    }

    @Nested
    inner class CreateCategoryUseCaseTests {

        @Test
        fun `valid name creates category successfully`() = runTest {
            val result = createCategoryUseCase("Desserts")

            assertTrue(result.isSuccess)
            assertEquals(1L, result.getOrNull())
            assertEquals(1, repository.categories.size)
            assertEquals("Desserts", repository.categories.first().name)
        }

        @Test
        fun `name with leading and trailing whitespace is trimmed`() = runTest {
            val result = createCategoryUseCase("  Desserts  ")

            assertTrue(result.isSuccess)
            assertEquals("Desserts", repository.lastCreatedName)
        }

        @Test
        fun `empty name returns failure`() = runTest {
            val result = createCategoryUseCase("")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertTrue(result.exceptionOrNull()?.message?.contains("blank") == true)
            assertEquals(0, repository.categories.size)
        }

        @Test
        fun `whitespace-only name returns failure`() = runTest {
            val result = createCategoryUseCase("   ")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertTrue(result.exceptionOrNull()?.message?.contains("blank") == true)
            assertEquals(0, repository.categories.size)
        }

        @Test
        fun `name exceeding 30 chars returns failure`() = runTest {
            val longName = "A".repeat(31)
            val result = createCategoryUseCase(longName)

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertTrue(result.exceptionOrNull()?.message?.contains("30") == true)
            assertEquals(0, repository.categories.size)
        }

        @Test
        fun `name exactly 30 chars succeeds`() = runTest {
            val exactName = "A".repeat(30)
            val result = createCategoryUseCase(exactName)

            assertTrue(result.isSuccess)
            assertEquals(1, repository.categories.size)
        }

        @Test
        fun `name exactly 1 char succeeds`() = runTest {
            val result = createCategoryUseCase("X")

            assertTrue(result.isSuccess)
            assertEquals(1, repository.categories.size)
        }

        @Test
        fun `case-insensitive duplicate is rejected`() = runTest {
            // First creation succeeds
            createCategoryUseCase("Frühstück")
            // Case-insensitive duplicate is rejected by repository
            val result = createCategoryUseCase("frühstück")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("already exists") == true)
        }

        @Test
        fun `max 50 custom categories enforced`() = runTest {
            // Fill up to 50 categories
            repeat(50) { i ->
                createCategoryUseCase("Category$i")
            }
            assertEquals(50, repository.categories.size)

            // 51st should fail
            val result = createCategoryUseCase("Category51")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalStateException)
            assertTrue(result.exceptionOrNull()?.message?.contains("50") == true)
        }

        @Test
        fun `whitespace padded name over 30 chars after trim succeeds if trimmed is within limit`() = runTest {
            val paddedName = " " + "A".repeat(30) + " "
            val result = createCategoryUseCase(paddedName)

            assertTrue(result.isSuccess)
            assertEquals("A".repeat(30), repository.lastCreatedName)
        }

        @Test
        fun `whitespace padded name over 30 chars after trim fails if trimmed exceeds limit`() = runTest {
            val paddedName = " " + "A".repeat(31) + " "
            val result = createCategoryUseCase(paddedName)

            assertTrue(result.isFailure)
        }
    }

    @Nested
    inner class DeleteCategoryUseCaseTests {

        @Test
        fun `custom category can be deleted`() = runTest {
            createCategoryUseCase("MyCategory")
            val categoryId = repository.categories.first().id

            val result = deleteCategoryUseCase(categoryId)

            assertTrue(result.isSuccess)
            assertEquals(0, repository.categories.size)
        }

        @Test
        fun `predefined category cannot be deleted`() = runTest {
            // Add a predefined category to the repository
            repository.addPredefined("Hauptgericht")

            val predefinedId = repository.categories.first { it.isPredefined }.id
            val result = deleteCategoryUseCase(predefinedId)

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalStateException)
            assertTrue(result.exceptionOrNull()?.message?.contains("Predefined") == true)
        }

        @Test
        fun `deleting non-existent category returns failure`() = runTest {
            val result = deleteCategoryUseCase(999L)

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is NoSuchElementException)
        }

        @Test
        fun `cascade removes recipe-category associations`() = runTest {
            createCategoryUseCase("ToDelete")
            val categoryId = repository.categories.first().id

            // Simulate recipe associations
            repository.addRecipeCategoryAssociation(recipeId = 10L, categoryId = categoryId)
            repository.addRecipeCategoryAssociation(recipeId = 20L, categoryId = categoryId)

            val result = deleteCategoryUseCase(categoryId)

            assertTrue(result.isSuccess)
            assertTrue(repository.deletedAssociationsForCategory.contains(categoryId))
        }
    }

    @Nested
    inner class GetCategoriesUseCaseTests {

        @Test
        fun `observeAll returns all categories`() = runTest {
            repository.addPredefined("Hauptgericht")
            createCategoryUseCase("MyCustom")

            val categories = getCategoriesUseCase().first()

            assertEquals(2, categories.size)
        }

        @Test
        fun `getPredefined returns only predefined categories`() = runTest {
            repository.addPredefined("Hauptgericht")
            repository.addPredefined("Beilage")
            createCategoryUseCase("MyCustom")

            val predefined = getCategoriesUseCase.getPredefined()

            assertEquals(2, predefined.size)
            assertTrue(predefined.contains("Hauptgericht"))
            assertTrue(predefined.contains("Beilage"))
        }

        @Test
        fun `getForRecipe returns categories assigned to recipe`() = runTest {
            createCategoryUseCase("Desserts")
            val categoryId = repository.categories.first().id
            repository.addRecipeCategoryAssociation(recipeId = 5L, categoryId = categoryId)

            val recipeCategories = getCategoriesUseCase.getForRecipe(5L)

            assertEquals(1, recipeCategories.size)
            assertEquals("Desserts", recipeCategories.first())
        }
    }
}

/**
 * Fake implementation of CategoryRepository for testing use cases in isolation.
 * Mimics the business logic from CategoryRepositoryImpl.
 */
private class FakeCategoryRepository : CategoryRepository {
    val categories = mutableListOf<CategoryEntity>()
    val recipeCategoryAssociations = mutableListOf<Pair<Long, Long>>() // (recipeId, categoryId)
    val deletedAssociationsForCategory = mutableListOf<Long>()
    var lastCreatedName: String? = null
    private var nextId = 1L

    private val categoriesFlow = MutableStateFlow<List<CategoryEntity>>(emptyList())

    fun addPredefined(name: String) {
        val entity = CategoryEntity(id = nextId++, name = name, isPredefined = true)
        categories.add(entity)
        categoriesFlow.value = categories.toList()
    }

    fun addRecipeCategoryAssociation(recipeId: Long, categoryId: Long) {
        recipeCategoryAssociations.add(recipeId to categoryId)
    }

    override fun observeAll(): Flow<List<CategoryEntity>> = categoriesFlow

    override suspend fun create(name: String): Result<Long> {
        // Simulate case-insensitive uniqueness check
        val existing = categories.find { it.name.equals(name, ignoreCase = true) }
        if (existing != null) {
            return Result.failure(
                IllegalArgumentException("A category with this name already exists.")
            )
        }

        // Simulate max 50 custom categories
        val customCount = categories.count { !it.isPredefined }
        if (customCount >= 50) {
            return Result.failure(
                IllegalStateException("Maximum of 50 custom categories reached.")
            )
        }

        val entity = CategoryEntity(id = nextId++, name = name, isPredefined = false)
        categories.add(entity)
        lastCreatedName = name
        categoriesFlow.value = categories.toList()
        return Result.success(entity.id)
    }

    override suspend fun delete(categoryId: Long): Result<Unit> {
        val category = categories.find { it.id == categoryId }
            ?: return Result.failure(NoSuchElementException("Category not found."))

        if (category.isPredefined) {
            return Result.failure(
                IllegalStateException("Predefined categories cannot be deleted.")
            )
        }

        // Cascade: remove associations
        deletedAssociationsForCategory.add(categoryId)
        recipeCategoryAssociations.removeAll { it.second == categoryId }
        categories.remove(category)
        categoriesFlow.value = categories.toList()
        return Result.success(Unit)
    }

    override suspend fun getCategoriesForRecipe(recipeId: Long): List<String> {
        val categoryIds = recipeCategoryAssociations
            .filter { it.first == recipeId }
            .map { it.second }
        return categories.filter { it.id in categoryIds }.map { it.name }
    }

    override suspend fun getPredefined(): List<String> {
        return categories.filter { it.isPredefined }.map { it.name }
    }
}
