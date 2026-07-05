package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.RecipeRepository
import com.rezeptbibliothek.app.domain.model.Recipe
import javax.inject.Inject

/**
 * Use case for creating a new recipe with validation.
 * Validates that the title is 1-100 characters (trimmed) and at least 1 ingredient exists.
 */
class CreateRecipeUseCase @Inject constructor(
    private val repository: RecipeRepository
) {
    suspend operator fun invoke(recipe: Recipe): Result<Long> {
        val errors = mutableListOf<String>()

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

        val recipeToInsert = recipe.copy(title = trimmedTitle)
        val recipeId = repository.insert(recipeToInsert)
        return Result.success(recipeId)
    }
}
