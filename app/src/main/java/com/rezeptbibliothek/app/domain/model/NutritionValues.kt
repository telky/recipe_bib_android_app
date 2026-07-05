package com.rezeptbibliothek.app.domain.model

import kotlinx.serialization.Serializable

/**
 * Nutrition information per portion of a recipe.
 */
@Serializable
data class NutritionValues(
    val caloriesKcal: Double? = null,
    val proteinGrams: Double? = null,
    val fatGrams: Double? = null,
    val carbsGrams: Double? = null
)
