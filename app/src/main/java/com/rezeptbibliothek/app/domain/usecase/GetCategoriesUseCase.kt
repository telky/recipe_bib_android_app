package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.domain.CategoryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Use case for observing all categories (predefined + custom).
 *
 * Provides a reactive stream of categories for UI consumption.
 */
class GetCategoriesUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository
) {
    /**
     * Observes all categories ordered by name.
     *
     * @return Flow emitting the current list of all categories whenever it changes
     */
    operator fun invoke(): Flow<List<CategoryEntity>> {
        return categoryRepository.observeAll()
    }

    /**
     * Returns the names of all predefined categories.
     */
    suspend fun getPredefined(): List<String> {
        return categoryRepository.getPredefined()
    }

    /**
     * Returns the category names for a specific recipe.
     */
    suspend fun getForRecipe(recipeId: Long): List<String> {
        return categoryRepository.getCategoriesForRecipe(recipeId)
    }
}
