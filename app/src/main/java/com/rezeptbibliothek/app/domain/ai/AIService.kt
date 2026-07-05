package com.rezeptbibliothek.app.domain.ai

import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecognitionResult

/**
 * AI interface contract declaring separate operation signatures for each AI capability.
 * Each capability can be implemented independently without modifying the interface or core components.
 *
 * Operations:
 * 1. Recipe structuring
 * 2. Category recognition
 * 3. Tag generation
 * 4. Ingredient detection
 * 5. Nutrition estimation
 * 6. Recipe improvement suggestions
 * 7. Alternative ingredient suggestions
 * 8. Portion adjustment
 */
interface AIService {
    suspend fun structureRecipe(rawContent: String): RecognitionResult?
    suspend fun suggestCategories(recipe: Recipe): List<String>
    suspend fun suggestTags(recipe: Recipe): List<String>
    suspend fun detectIngredients(text: String): List<Ingredient>
    suspend fun estimateNutrition(ingredients: List<Ingredient>): NutritionValues?
    suspend fun suggestImprovements(recipe: Recipe): List<String>
    suspend fun suggestAlternatives(ingredient: Ingredient): List<Ingredient>
    suspend fun adjustPortion(recipe: Recipe, newPortions: Int): Recipe
}
