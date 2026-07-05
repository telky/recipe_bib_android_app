package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.RecipeRepository
import com.rezeptbibliothek.app.domain.model.Recipe
import javax.inject.Inject

/**
 * Use case for updating an existing recipe with validation.
 * Validates that the recipe has a valid id (> 0), title is 1-100 characters (trimmed),
 * and at least 1 ingredient exists.
 */
class UpdateRecipeUseCase @Inject constructor(
    private val repository: RecipeRepository
) {
    suspend operator fun invoke(recipe: Recipe): Result<Unit> {
        val errors = mutableListOf<String>()

        if (recipe.id <= 0) {
            errors.add("Recipe must have a valid id")
        }

        val trimmedTitle = recipe.title.trim()
        if (trimmedTitle.isEmpty()) {
            errors.add("Title is required")
        } else if (trimmedTitle.length > 100) {
            errors.add("Title must not exceed 100 characters")
        }

        if (recipe.ingredients.isEmpty()) {
            errors.add("At least one ingredient is required")
        }

        if (errors.isNotEmpty()) {
            return Result.failure(
                IllegalArgumentException(errors.joinToString("; "))
            )
        }

        val recipeToUpdate = recipe.copy(title = trimmedTitle)
        repository.update(recipeToUpdate)
        return Result.success(Unit)
    }
}
