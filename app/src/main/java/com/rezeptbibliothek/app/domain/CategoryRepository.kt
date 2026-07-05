package com.rezeptbibliothek.app.domain

import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for category management operations.
 * Handles CRUD for both predefined and custom categories with
 * case-insensitive uniqueness enforcement.
 */
interface CategoryRepository {

    /**
     * Observes all categories (predefined and custom), ordered by name.
     */
    fun observeAll(): Flow<List<CategoryEntity>>

    /**
     * Creates a custom category with the given name.
     * Validates:
     * - Name length 1-30 characters
     * - Case-insensitive uniqueness
     * - Maximum 50 custom categories
     *
     * @return Result with the new category ID on success, or failure with a descriptive message.
     */
    suspend fun create(name: String): Result<Long>

    /**
     * Deletes a custom category by ID.
     * Prevents deletion of predefined categories.
     * Cascades by removing the category association from all recipes referencing it.
     *
     * @return Result.success on successful deletion, or failure if the category is predefined or not found.
     */
    suspend fun delete(categoryId: Long): Result<Unit>

    /**
     * Returns the category names associated with a specific recipe.
     */
    suspend fun getCategoriesForRecipe(recipeId: Long): List<String>

    /**
     * Returns the names of all predefined categories.
     */
    suspend fun getPredefined(): List<String>
}
