package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.RecipeRepository
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant

class CreateRecipeUseCaseTest {

    private lateinit var repository: FakeRecipeRepository
    private lateinit var useCase: CreateRecipeUseCase

    @BeforeEach
    fun setUp() {
        repository = FakeRecipeRepository()
        useCase = CreateRecipeUseCase(repository)
    }

    private fun validRecipe(
        title: String = "Test Recipe",
        ingredients: List<Ingredient> = listOf(Ingredient("Flour", 200.0, "g"))
    ): Recipe = Recipe(
        title = title,
        ingredients = ingredients,
        steps = listOf("Mix ingredients"),
        createdAt = Instant.now(),
        updatedAt = Instant.now()
    )

    @Test
    fun `valid recipe returns success with recipe id`() = runTest {
        val result = useCase(validRecipe())

        assertTrue(result.isSuccess)
        assertEquals(1L, result.getOrNull())
        assertEquals(1, repository.insertedRecipes.size)
    }

    @Test
    fun `empty title returns failure`() = runTest {
        val result = useCase(validRecipe(title = ""))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Title is required") == true)
        assertEquals(0, repository.insertedRecipes.size)
    }

    @Test
    fun `blank title (whitespace only) returns failure`() = runTest {
        val result = useCase(validRecipe(title = "   "))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Title is required") == true)
        assertEquals(0, repository.insertedRecipes.size)
    }

    @Test
    fun `title exceeding 100 chars returns failure`() = runTest {
        val longTitle = "A".repeat(101)
        val result = useCase(validRecipe(title = longTitle))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Title must not exceed 100 characters") == true)
        assertEquals(0, repository.insertedRecipes.size)
    }

    @Test
    fun `title exactly 100 chars succeeds`() = runTest {
        val exactTitle = "A".repeat(100)
        val result = useCase(validRecipe(title = exactTitle))

        assertTrue(result.isSuccess)
        assertEquals(1, repository.insertedRecipes.size)
    }

    @Test
    fun `title with leading and trailing whitespace is trimmed`() = runTest {
        val result = useCase(validRecipe(title = "  Pasta  "))

        assertTrue(result.isSuccess)
        assertEquals("Pasta", repository.insertedRecipes.first().title)
    }

    @Test
    fun `title with whitespace padding exceeding 100 chars after trim succeeds if trimmed is within limit`() = runTest {
        val paddedTitle = " " + "A".repeat(100) + " "
        val result = useCase(validRecipe(title = paddedTitle))

        assertTrue(result.isSuccess)
        assertEquals("A".repeat(100), repository.insertedRecipes.first().title)
    }

    @Test
    fun `empty ingredients list returns failure`() = runTest {
        val result = useCase(validRecipe(ingredients = emptyList()))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("At least one ingredient is required") == true)
        assertEquals(0, repository.insertedRecipes.size)
    }

    @Test
    fun `missing title and empty ingredients returns combined error`() = runTest {
        val result = useCase(validRecipe(title = "", ingredients = emptyList()))

        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()?.message ?: ""
        assertTrue(message.contains("Title is required"))
        assertTrue(message.contains("At least one ingredient is required"))
        assertEquals(0, repository.insertedRecipes.size)
    }

    @Test
    fun `single ingredient is sufficient`() = runTest {
        val result = useCase(validRecipe(ingredients = listOf(Ingredient("Salt"))))

        assertTrue(result.isSuccess)
        assertEquals(1, repository.insertedRecipes.size)
    }

    @Test
    fun `title with exactly 1 char succeeds`() = runTest {
        val result = useCase(validRecipe(title = "X"))

        assertTrue(result.isSuccess)
        assertEquals(1, repository.insertedRecipes.size)
    }
}

/**
 * Fake implementation of RecipeRepository for testing use cases in isolation.
 */
private class FakeRecipeRepository : RecipeRepository {
    val insertedRecipes = mutableListOf<Recipe>()
    val updatedRecipes = mutableListOf<Recipe>()
    val deletedIds = mutableListOf<Long>()
    private var nextId = 1L

    override suspend fun insert(recipe: Recipe): Long {
        val id = nextId++
        insertedRecipes.add(recipe.copy(id = id))
        return id
    }

    override suspend fun update(recipe: Recipe) {
        updatedRecipes.add(recipe)
    }

    override suspend fun delete(recipeId: Long) {
        deletedIds.add(recipeId)
    }

    override suspend fun getById(recipeId: Long): Recipe? {
        return insertedRecipes.find { it.id == recipeId }
    }

    override fun observeAll(): Flow<List<RecipeSummary>> = flowOf(emptyList())
    override fun observeByCategory(categoryId: Long): Flow<List<RecipeSummary>> = flowOf(emptyList())
    override fun observeFavorites(): Flow<List<RecipeSummary>> = flowOf(emptyList())
    override fun observeArchived(): Flow<List<RecipeSummary>> = flowOf(emptyList())

    override suspend fun duplicate(recipeId: Long): Long {
        val original = insertedRecipes.find { it.id == recipeId }
            ?: throw IllegalArgumentException("Recipe not found")
        val newId = nextId++
        insertedRecipes.add(original.copy(id = newId, title = "${original.title} (Kopie)"))
        return newId
    }

    override suspend fun setArchived(recipeId: Long, archived: Boolean) {
        // no-op for unit tests
    }

    override suspend fun setFavorite(recipeId: Long, favorite: Boolean) {
        // no-op for unit tests
    }

    override suspend fun markCooked(recipeId: Long, timestamp: Instant) {
        // no-op for unit tests
    }
}
