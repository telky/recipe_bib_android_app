package com.rezeptbibliothek.app.domain.ai

import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecognitionResult
import kotlinx.coroutines.withTimeout

/**
 * Wraps an [AIService] delegate with a configurable timeout.
 * If the delegate throws any exception (including [kotlinx.coroutines.TimeoutCancellationException]),
 * the wrapper falls back to [NoOpAIService] results.
 *
 * This ensures the app remains fully functional even if AI service calls
 * are slow or unavailable (Requirements 16.3, 16.4).
 */
class AIServiceWrapper(
    private val delegate: AIService,
    private val fallback: NoOpAIService = NoOpAIService(),
    private val timeoutMs: Long = 10_000
) : AIService {

    override suspend fun structureRecipe(rawContent: String): RecognitionResult? {
        return withTimeoutOrFallback { delegate.structureRecipe(rawContent) }
            ?: fallback.structureRecipe(rawContent)
    }

    override suspend fun suggestCategories(recipe: Recipe): List<String> {
        return withTimeoutOrFallback { delegate.suggestCategories(recipe) }
            ?: fallback.suggestCategories(recipe)
    }

    override suspend fun suggestTags(recipe: Recipe): List<String> {
        return withTimeoutOrFallback { delegate.suggestTags(recipe) }
            ?: fallback.suggestTags(recipe)
    }

    override suspend fun detectIngredients(text: String): List<Ingredient> {
        return withTimeoutOrFallback { delegate.detectIngredients(text) }
            ?: fallback.detectIngredients(text)
    }

    override suspend fun estimateNutrition(ingredients: List<Ingredient>): NutritionValues? {
        return withTimeoutOrFallback { delegate.estimateNutrition(ingredients) }
            ?: fallback.estimateNutrition(ingredients)
    }

    override suspend fun suggestImprovements(recipe: Recipe): List<String> {
        return withTimeoutOrFallback { delegate.suggestImprovements(recipe) }
            ?: fallback.suggestImprovements(recipe)
    }

    override suspend fun suggestAlternatives(ingredient: Ingredient): List<Ingredient> {
        return withTimeoutOrFallback { delegate.suggestAlternatives(ingredient) }
            ?: fallback.suggestAlternatives(ingredient)
    }

    override suspend fun adjustPortion(recipe: Recipe, newPortions: Int): Recipe {
        return withTimeoutOrFallback { delegate.adjustPortion(recipe, newPortions) }
            ?: fallback.adjustPortion(recipe, newPortions)
    }

    /**
     * Executes the given [block] within a timeout boundary.
     * Returns null if the block times out or throws any exception,
     * allowing the caller to fall back to the no-op result.
     */
    private suspend fun <T> withTimeoutOrFallback(block: suspend () -> T): T? {
        return try {
            withTimeout(timeoutMs) { block() }
        } catch (_: Exception) {
            null
        }
    }
}
