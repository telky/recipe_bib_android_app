package com.rezeptbibliothek.app.domain.model

/**
 * Represents the result of the RecognitionEngine processing raw recipe content.
 * Either a Success containing all extracted fields, or an Error with a message.
 */
sealed class RecognitionResult {
    data class Success(
        val title: String?,
        val description: String? = null,
        val ingredients: List<Ingredient> = emptyList(),
        val steps: List<String> = emptyList(),
        val servings: Int? = null,
        val prepTimeMinutes: Int? = null,
        val cookTimeMinutes: Int? = null,
        val difficulty: Difficulty? = null,
        val nutrition: NutritionValues? = null,
        val suggestedCategories: List<String> = emptyList(),
        val suggestedTags: List<String> = emptyList()
    ) : RecognitionResult()

    data class Error(val message: String) : RecognitionResult()
}
