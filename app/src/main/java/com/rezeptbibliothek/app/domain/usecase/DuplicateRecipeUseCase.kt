package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.RecipeRepository
import javax.inject.Inject

/**
 * Use case for duplicating an existing recipe.
 * Creates an independent copy with all data fields preserved.
 */
class DuplicateRecipeUseCase @Inject constructor(
    private val repository: RecipeRepository
) {
    suspend operator fun invoke(recipeId: Long): Result<Long> {
        val newRecipeId = repository.duplicate(recipeId)
        return Result.success(newRecipeId)
    }
}
