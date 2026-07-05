package com.rezeptbibliothek.app.domain.ai

import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecognitionResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.time.Instant

class AIServiceWrapperTest {

    private fun testRecipe() = Recipe(
        title = "Test Recipe",
        ingredients = listOf(Ingredient("Flour", 200.0, "g")),
        steps = listOf("Mix"),
        createdAt = Instant.now(),
        updatedAt = Instant.now()
    )

    /** A delegate that returns specific results for each method. */
    private class SuccessfulAIService : AIService {
        override suspend fun structureRecipe(rawContent: String) =
            RecognitionResult.Success(title = "AI Parsed: $rawContent")

        override suspend fun suggestCategories(recipe: Recipe) = listOf("AI Category")
        override suspend fun suggestTags(recipe: Recipe) = listOf("AI Tag")
        override suspend fun detectIngredients(text: String) = listOf(Ingredient("AI Detected", 1.0, "g"))
        override suspend fun estimateNutrition(ingredients: List<Ingredient>) =
            NutritionValues(caloriesKcal = 500.0)

        override suspend fun suggestImprovements(recipe: Recipe) = listOf("Add more protein")
        override suspend fun suggestAlternatives(ingredient: Ingredient) =
            listOf(Ingredient("Alternative", 1.0, "g"))

        override suspend fun adjustPortion(recipe: Recipe, newPortions: Int) =
            recipe.copy(servings = newPortions)
    }

    /** A delegate that always throws an exception. */
    private class FailingAIService : AIService {
        override suspend fun structureRecipe(rawContent: String): RecognitionResult? =
            throw RuntimeException("Service unavailable")

        override suspend fun suggestCategories(recipe: Recipe): List<String> =
            throw RuntimeException("Service unavailable")

        override suspend fun suggestTags(recipe: Recipe): List<String> =
            throw RuntimeException("Service unavailable")

        override suspend fun detectIngredients(text: String): List<Ingredient> =
            throw RuntimeException("Service unavailable")

        override suspend fun estimateNutrition(ingredients: List<Ingredient>): NutritionValues? =
            throw RuntimeException("Service unavailable")

        override suspend fun suggestImprovements(recipe: Recipe): List<String> =
            throw RuntimeException("Service unavailable")

        override suspend fun suggestAlternatives(ingredient: Ingredient): List<Ingredient> =
            throw RuntimeException("Service unavailable")

        override suspend fun adjustPortion(recipe: Recipe, newPortions: Int): Recipe =
            throw RuntimeException("Service unavailable")
    }

    /** A delegate that delays beyond the timeout. */
    private class SlowAIService(private val delayMs: Long) : AIService {
        override suspend fun structureRecipe(rawContent: String): RecognitionResult? {
            delay(delayMs)
            return RecognitionResult.Success(title = "Slow result")
        }

        override suspend fun suggestCategories(recipe: Recipe): List<String> {
            delay(delayMs)
            return listOf("Slow Category")
        }

        override suspend fun suggestTags(recipe: Recipe): List<String> {
            delay(delayMs)
            return listOf("Slow Tag")
        }

        override suspend fun detectIngredients(text: String): List<Ingredient> {
            delay(delayMs)
            return listOf(Ingredient("Slow", 1.0, "g"))
        }

        override suspend fun estimateNutrition(ingredients: List<Ingredient>): NutritionValues? {
            delay(delayMs)
            return NutritionValues(caloriesKcal = 999.0)
        }

        override suspend fun suggestImprovements(recipe: Recipe): List<String> {
            delay(delayMs)
            return listOf("Slow improvement")
        }

        override suspend fun suggestAlternatives(ingredient: Ingredient): List<Ingredient> {
            delay(delayMs)
            return listOf(Ingredient("Slow alt", 1.0, "g"))
        }

        override suspend fun adjustPortion(recipe: Recipe, newPortions: Int): Recipe {
            delay(delayMs)
            return recipe.copy(servings = newPortions)
        }
    }

    // === Success cases: delegate returns results within timeout ===

    @Test
    fun `structureRecipe delegates successfully within timeout`() = runTest {
        val wrapper = AIServiceWrapper(SuccessfulAIService(), timeoutMs = 5_000)

        val result = wrapper.structureRecipe("raw content")

        assertNotNull(result)
        assertTrue(result is RecognitionResult.Success)
        assertEquals("AI Parsed: raw content", (result as RecognitionResult.Success).title)
    }

    @Test
    fun `suggestCategories delegates successfully`() = runTest {
        val wrapper = AIServiceWrapper(SuccessfulAIService(), timeoutMs = 5_000)

        val result = wrapper.suggestCategories(testRecipe())

        assertEquals(listOf("AI Category"), result)
    }

    @Test
    fun `suggestTags delegates successfully`() = runTest {
        val wrapper = AIServiceWrapper(SuccessfulAIService(), timeoutMs = 5_000)

        val result = wrapper.suggestTags(testRecipe())

        assertEquals(listOf("AI Tag"), result)
    }

    @Test
    fun `detectIngredients delegates successfully`() = runTest {
        val wrapper = AIServiceWrapper(SuccessfulAIService(), timeoutMs = 5_000)

        val result = wrapper.detectIngredients("100g Mehl")

        assertEquals(1, result.size)
        assertEquals("AI Detected", result[0].name)
    }

    @Test
    fun `estimateNutrition delegates successfully`() = runTest {
        val wrapper = AIServiceWrapper(SuccessfulAIService(), timeoutMs = 5_000)
        val ingredients = listOf(Ingredient("Flour", 200.0, "g"))

        val result = wrapper.estimateNutrition(ingredients)

        assertNotNull(result)
        assertEquals(500.0, result!!.caloriesKcal)
    }

    @Test
    fun `suggestImprovements delegates successfully`() = runTest {
        val wrapper = AIServiceWrapper(SuccessfulAIService(), timeoutMs = 5_000)

        val result = wrapper.suggestImprovements(testRecipe())

        assertEquals(listOf("Add more protein"), result)
    }

    @Test
    fun `suggestAlternatives delegates successfully`() = runTest {
        val wrapper = AIServiceWrapper(SuccessfulAIService(), timeoutMs = 5_000)

        val result = wrapper.suggestAlternatives(Ingredient("Butter", 50.0, "g"))

        assertEquals(1, result.size)
        assertEquals("Alternative", result[0].name)
    }

    @Test
    fun `adjustPortion delegates successfully`() = runTest {
        val wrapper = AIServiceWrapper(SuccessfulAIService(), timeoutMs = 5_000)
        val recipe = testRecipe()

        val result = wrapper.adjustPortion(recipe, 4)

        assertEquals(4, result.servings)
    }

    // === Failure cases: delegate throws exception, falls back to NoOpAIService ===

    @Test
    fun `structureRecipe falls back to null on exception`() = runTest {
        val wrapper = AIServiceWrapper(FailingAIService(), timeoutMs = 5_000)

        val result = wrapper.structureRecipe("raw content")

        assertNull(result)
    }

    @Test
    fun `suggestCategories falls back to empty list on exception`() = runTest {
        val wrapper = AIServiceWrapper(FailingAIService(), timeoutMs = 5_000)

        val result = wrapper.suggestCategories(testRecipe())

        assertTrue(result.isEmpty())
    }

    @Test
    fun `suggestTags falls back to empty list on exception`() = runTest {
        val wrapper = AIServiceWrapper(FailingAIService(), timeoutMs = 5_000)

        val result = wrapper.suggestTags(testRecipe())

        assertTrue(result.isEmpty())
    }

    @Test
    fun `detectIngredients falls back to empty list on exception`() = runTest {
        val wrapper = AIServiceWrapper(FailingAIService(), timeoutMs = 5_000)

        val result = wrapper.detectIngredients("some text")

        assertTrue(result.isEmpty())
    }

    @Test
    fun `estimateNutrition falls back to null on exception`() = runTest {
        val wrapper = AIServiceWrapper(FailingAIService(), timeoutMs = 5_000)

        val result = wrapper.estimateNutrition(listOf(Ingredient("Flour", 200.0, "g")))

        assertNull(result)
    }

    @Test
    fun `suggestImprovements falls back to empty list on exception`() = runTest {
        val wrapper = AIServiceWrapper(FailingAIService(), timeoutMs = 5_000)

        val result = wrapper.suggestImprovements(testRecipe())

        assertTrue(result.isEmpty())
    }

    @Test
    fun `suggestAlternatives falls back to empty list on exception`() = runTest {
        val wrapper = AIServiceWrapper(FailingAIService(), timeoutMs = 5_000)

        val result = wrapper.suggestAlternatives(Ingredient("Butter", 50.0, "g"))

        assertTrue(result.isEmpty())
    }

    @Test
    fun `adjustPortion falls back to original recipe on exception`() = runTest {
        val wrapper = AIServiceWrapper(FailingAIService(), timeoutMs = 5_000)
        val recipe = testRecipe()

        val result = wrapper.adjustPortion(recipe, 8)

        assertEquals(recipe, result)
    }

    // === Timeout cases: delegate exceeds timeout, falls back to NoOpAIService ===

    @Test
    fun `structureRecipe falls back on timeout`() = runTest {
        val wrapper = AIServiceWrapper(SlowAIService(delayMs = 500), timeoutMs = 100)

        val result = wrapper.structureRecipe("raw content")

        assertNull(result)
    }

    @Test
    fun `suggestCategories falls back on timeout`() = runTest {
        val wrapper = AIServiceWrapper(SlowAIService(delayMs = 500), timeoutMs = 100)

        val result = wrapper.suggestCategories(testRecipe())

        assertTrue(result.isEmpty())
    }

    @Test
    fun `suggestTags falls back on timeout`() = runTest {
        val wrapper = AIServiceWrapper(SlowAIService(delayMs = 500), timeoutMs = 100)

        val result = wrapper.suggestTags(testRecipe())

        assertTrue(result.isEmpty())
    }

    @Test
    fun `detectIngredients falls back on timeout`() = runTest {
        val wrapper = AIServiceWrapper(SlowAIService(delayMs = 500), timeoutMs = 100)

        val result = wrapper.detectIngredients("text")

        assertTrue(result.isEmpty())
    }

    @Test
    fun `estimateNutrition falls back on timeout`() = runTest {
        val wrapper = AIServiceWrapper(SlowAIService(delayMs = 500), timeoutMs = 100)

        val result = wrapper.estimateNutrition(listOf(Ingredient("Flour", 200.0, "g")))

        assertNull(result)
    }

    @Test
    fun `suggestImprovements falls back on timeout`() = runTest {
        val wrapper = AIServiceWrapper(SlowAIService(delayMs = 500), timeoutMs = 100)

        val result = wrapper.suggestImprovements(testRecipe())

        assertTrue(result.isEmpty())
    }

    @Test
    fun `suggestAlternatives falls back on timeout`() = runTest {
        val wrapper = AIServiceWrapper(SlowAIService(delayMs = 500), timeoutMs = 100)

        val result = wrapper.suggestAlternatives(Ingredient("Butter", 50.0, "g"))

        assertTrue(result.isEmpty())
    }

    @Test
    fun `adjustPortion falls back on timeout`() = runTest {
        val wrapper = AIServiceWrapper(SlowAIService(delayMs = 500), timeoutMs = 100)
        val recipe = testRecipe()

        val result = wrapper.adjustPortion(recipe, 4)

        assertEquals(recipe, result)
    }

    // === Edge cases ===

    @Test
    fun `fast delegate completes within tight timeout`() = runTest {
        val wrapper = AIServiceWrapper(SlowAIService(delayMs = 10), timeoutMs = 5_000)

        val result = wrapper.structureRecipe("content")

        assertNotNull(result)
        assertTrue(result is RecognitionResult.Success)
        assertEquals("Slow result", (result as RecognitionResult.Success).title)
    }

    @Test
    fun `custom fallback is used when provided`() = runTest {
        val customFallback = NoOpAIService()
        val wrapper = AIServiceWrapper(FailingAIService(), fallback = customFallback, timeoutMs = 5_000)

        val result = wrapper.structureRecipe("content")

        // NoOpAIService.structureRecipe returns null
        assertNull(result)
    }
}
