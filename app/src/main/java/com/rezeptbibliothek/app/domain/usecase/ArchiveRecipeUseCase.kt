package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.RecipeRepository
import javax.inject.Inject

/**
 * Use case for archiving or un-archiving a recipe.
 */
class ArchiveRecipeUseCase @Inject constructor(
    private val repository: RecipeRepository
) {
    suspend operator fun invoke(recipeId: Long, archived: Boolean): Result<Unit> {
        repository.setArchived(recipeId, archived)
        return Result.success(Unit)
    }
}
