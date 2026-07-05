package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.RecipeRepository
import javax.inject.Inject

/**
 * Use case for deleting a recipe by its id.
 */
class DeleteRecipeUseCase @Inject constructor(
    private val repository: RecipeRepository
) {
    suspend operator fun invoke(recipeId: Long): Result<Unit> {
        repository.delete(recipeId)
        return Result.success(Unit)
    }
}
