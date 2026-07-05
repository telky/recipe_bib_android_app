package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.RecipeRepository
import javax.inject.Inject

/**
 * Use case for toggling the favorite status of a recipe.
 */
class ToggleFavoriteUseCase @Inject constructor(
    private val repository: RecipeRepository
) {
    suspend operator fun invoke(recipeId: Long, favorite: Boolean): Result<Unit> {
        repository.setFavorite(recipeId, favorite)
        return Result.success(Unit)
    }
}
