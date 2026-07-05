package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.RecipeRepository
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant

class UpdateRecipeUseCaseTest {

    private lateinit var repository: FakeRecipeRepository
    private lateinit var useCase: UpdateRecipeUseCase

    @BeforeEach
    fun setUp() {
        repository = FakeRecipeRepository()
        useCase = UpdateRecipeUseCase(repository)
    }

    private fun validRecipe(
        id: Long = 1L,
        title: String = "Updated Recipe",
        ingredients: List<Ingredient> = listOf(Ingredient("Flour", 200.0, "g"))
    ): Recipe = Recipe(
        id = id,
        title = title,
        ingredients = ingredients,
        steps = listOf("Mix ingredients"),
        createdAt = Instant.now(),
        updatedAt = Instant.now()
    )

    @Test
    fun `valid update returns success`() = runTest {
        val result = useCase(validRecipe())

        assertTrue(result.isSuccess)
        assertEquals(1, repository.updatedRecipes.size)
    }

    @Test
    fun `recipe with id 0 returns failure`() = runTest {
        val result = useCase(validRecipe(id = 0))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Recipe must have a valid id") == true)
        assertEquals(0, repository.updatedRecipes.size)
    }

    @Test
    fun `recipe with negative id returns failure`() = runTest {
        val result = useCase(validRecipe(id = -1))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Recipe must have a valid id") == true)
        assertEquals(0, repository.updatedRecipes.size)
    }

    @Test
    fun `empty title returns failure`() = runTest {
        val result = useCase(validRecipe(title = ""))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Title is required") == true)
        assertEquals(0, repository.updatedRecipes.size)
    }

    @Test
    fun `title exceeding 100 chars returns failure`() = runTest {
        val result = useCase(validRecipe(title = "B".repeat(101)))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("Title must not exceed 100 characters") == true)
        assertEquals(0, repository.updatedRecipes.size)
    }

    @Test
    fun `empty ingredients returns failure`() = runTest {
        val result = useCase(validRecipe(ingredients = emptyList()))

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("At least one ingredient is required") == true)
        assertEquals(0, repository.updatedRecipes.size)
    }

    @Test
    fun `title is trimmed on update`() = runTest {
        val result = useCase(validRecipe(title = "  Pasta Carbonara  "))

        assertTrue(result.isSuccess)
        assertEquals("Pasta Carbonara", repository.updatedRecipes.first().title)
    }

    @Test
    fun `multiple validation errors are combined`() = runTest {
        val result = useCase(validRecipe(id = 0, title = "", ingredients = emptyList()))

        assertTrue(result.isFailure)
        val message = result.exceptionOrNull()?.message ?: ""
        assertTrue(message.contains("Recipe must have a valid id"))
        assertTrue(message.contains("Title is required"))
        assertTrue(message.contains("At least one ingredient is required"))
    }

    /**
     * Fake implementation of RecipeRepository for testing.
     */
    private class FakeRecipeRepository : RecipeRepository {
        val updatedRecipes = mutableListOf<Recipe>()

        override suspend fun insert(recipe: Recipe): Long = 0L
        override suspend fun update(recipe: Recipe) { updatedRecipes.add(recipe) }
        override suspend fun delete(recipeId: Long) {}
        override suspend fun getById(recipeId: Long): Recipe? = null
        override fun observeAll(): Flow<List<RecipeSummary>> = flowOf(emptyList())
        override fun observeByCategory(categoryId: Long): Flow<List<RecipeSummary>> = flowOf(emptyList())
        override fun observeFavorites(): Flow<List<RecipeSummary>> = flowOf(emptyList())
        override fun observeArchived(): Flow<List<RecipeSummary>> = flowOf(emptyList())
        override suspend fun duplicate(recipeId: Long): Long = 0L
        override suspend fun setArchived(recipeId: Long, archived: Boolean) {}
        override suspend fun setFavorite(recipeId: Long, favorite: Boolean) {}
        override suspend fun markCooked(recipeId: Long, timestamp: Instant) {}
    }
}
