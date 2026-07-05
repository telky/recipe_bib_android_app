package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.model.Ingredient
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject

/**
 * Scales ingredient amounts for a new portion count.
 *
 * Formula: round(original_amount * new_portions / original_portions, 2)
 *
 * Validates portion count (1-99). Returns Result.failure for invalid input.
 */
class ScalePortionsUseCase @Inject constructor() {

    /**
     * Scales ingredient amounts for a new portion count.
     *
     * @param ingredients The original ingredients list
     * @param originalPortions The recipe's original portion count (coerced to 1 if 0)
     * @param newPortions The desired portion count (must be 1-99)
     * @return Result containing scaled ingredients, or failure for invalid input
     */
    operator fun invoke(
        ingredients: List<Ingredient>,
        originalPortions: Int,
        newPortions: Int
    ): Result<List<Ingredient>> {
        if (newPortions < 1 || newPortions > 99) {
            return Result.failure(
                IllegalArgumentException("Portion count must be between 1 and 99")
            )
        }

        val effectiveOriginalPortions = if (originalPortions < 1) 1 else originalPortions

        val scaledIngredients = ingredients.map { ingredient ->
            if (ingredient.amount == null) {
                ingredient
            } else {
                val scaledAmount = BigDecimal.valueOf(ingredient.amount)
                    .multiply(BigDecimal.valueOf(newPortions.toLong()))
                    .divide(BigDecimal.valueOf(effectiveOriginalPortions.toLong()), 2, RoundingMode.HALF_UP)
                    .toDouble()
                ingredient.copy(amount = scaledAmount)
            }
        }

        return Result.success(scaledIngredients)
    }
}
