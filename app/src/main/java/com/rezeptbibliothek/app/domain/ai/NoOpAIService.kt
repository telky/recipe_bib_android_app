package com.rezeptbibliothek.app.domain.ai

import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecognitionResult

/**
 * No-operation fallback implementation of [AIService].
 * Returns null or empty results for all operations, ensuring the app
 * functions fully without any AI service connected.
 */
class NoOpAIService : AIService {
    override suspend fun structureRecipe(rawContent: String): RecognitionResult? = null
    override suspend fun suggestCategories(recipe: Recipe): List<String> = emptyList()
    override suspend fun suggestTags(recipe: Recipe): List<String> = emptyList()
    override suspend fun detectIngredients(text: String): List<Ingredient> = emptyList()
    override suspend fun estimateNutrition(ingredients: List<Ingredient>): NutritionValues? = null
    override suspend fun suggestImprovements(recipe: Recipe): List<String> = emptyList()
    override suspend fun suggestAlternatives(ingredient: Ingredient): List<Ingredient> = emptyList()
    override suspend fun adjustPortion(recipe: Recipe, newPortions: Int): Recipe = recipe
}
