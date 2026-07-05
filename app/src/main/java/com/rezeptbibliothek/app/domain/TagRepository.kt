package com.rezeptbibliothek.app.domain

import com.rezeptbibliothek.app.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for tag management operations.
 * Tags use normalized names (lowercase, trimmed) for case-insensitive uniqueness.
 */
interface TagRepository {

    /**
     * Observes all tags, ordered by name.
     */
    fun observeAll(): Flow<List<TagEntity>>

    /**
     * Creates a new tag with the given name.
     * Validates:
     * - Name length 1-50 characters after trimming
     * - Not whitespace-only
     * - Case-insensitive uniqueness via normalizedName
     *
     * @return Result with the new tag ID on success, or failure with a descriptive message.
     */
    suspend fun create(name: String): Result<Long>

    /**
     * Deletes a tag by ID. Removes tag associations from all recipes.
     */
    suspend fun delete(tagId: Long)

    /**
     * Searches for tags whose names contain the query (case-insensitive substring match).
     * Returns at most 10 results for autocomplete.
     */
    suspend fun searchByName(query: String): List<String>

    /**
     * Returns the tag names associated with a specific recipe.
     */
    suspend fun getTagsForRecipe(recipeId: Long): List<String>

    /**
     * Finds an existing tag by normalizedName or creates a new one.
     * Useful for import/assign flows where we want to reuse existing tags.
     *
     * @return The ID of the existing or newly created tag.
     */
    suspend fun getOrCreate(name: String): Long
}
