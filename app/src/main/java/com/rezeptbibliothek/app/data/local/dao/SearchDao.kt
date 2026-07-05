package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO for full-text search operations on recipes.
 *
 * Uses FTS4 MATCH for fast, index-backed search with relevance ranking:
 *   1. Title matches (highest priority)
 *   2. Ingredient matches
 *   3. Description matches (lowest priority)
 *
 * Only returns non-archived recipes. The FTS table's rowid is kept in sync
 * with RecipeEntity.id to enable efficient joins.
 */
@Dao
interface SearchDao {

    /**
     * Search recipes using FTS4 MATCH syntax with relevance ranking.
     *
     * Results are ordered by:
     *   1. Title matches first
     *   2. Ingredient matches second
     *   3. Description matches third
     *   4. Creation date (newest first) as tiebreaker
     *
     * @param query    The FTS4-formatted query (e.g. "chicken*" for prefix match)
     * @param rawQuery The raw user query for LIKE-based relevance ranking
     * @return Flow of matching non-archived recipes ordered by relevance
     */
    @Query("""
        SELECT r.* FROM recipe r
        JOIN recipe_fts f ON r.id = f.rowid
        WHERE recipe_fts MATCH :query
          AND r.isArchived = 0
        ORDER BY 
            CASE WHEN r.title LIKE '%' || :rawQuery || '%' THEN 0 ELSE 1 END,
            CASE WHEN f.ingredients_text LIKE '%' || :rawQuery || '%' THEN 0 ELSE 1 END,
            CASE WHEN r.description LIKE '%' || :rawQuery || '%' THEN 0 ELSE 1 END,
            r.createdAt DESC
    """)
    fun search(query: String, rawQuery: String): Flow<List<RecipeEntity>>

    /**
     * Insert an FTS entry for a recipe with an explicit rowid matching the recipe's ID.
     * This keeps the FTS index aligned with the recipe table for join operations.
     *
     * @param recipeId       The recipe ID (will be used as FTS rowid)
     * @param title          Recipe title
     * @param description    Recipe description (empty string if null)
     * @param ingredientsText Concatenated ingredient names for search indexing
     * @param categoriesText  Concatenated category names for search indexing
     * @param tagsText        Concatenated tag names for search indexing
     */
    @Query("""
        INSERT INTO recipe_fts(rowid, title, description, ingredients_text, categories_text, tags_text)
        VALUES (:recipeId, :title, :description, :ingredientsText, :categoriesText, :tagsText)
    """)
    suspend fun insertFtsEntry(
        recipeId: Long,
        title: String,
        description: String,
        ingredientsText: String,
        categoriesText: String,
        tagsText: String
    )

    /**
     * Delete the FTS entry for a recipe by its rowid.
     * Call this before updating or when deleting a recipe.
     */
    @Query("DELETE FROM recipe_fts WHERE rowid = :recipeId")
    suspend fun deleteFtsEntry(recipeId: Long)

    /**
     * Update the FTS entry for a recipe (delete + re-insert).
     * Convenience method for keeping the index in sync on recipe edits.
     */
    suspend fun updateFtsEntry(
        recipeId: Long,
        title: String,
        description: String,
        ingredientsText: String,
        categoriesText: String,
        tagsText: String
    ) {
        deleteFtsEntry(recipeId)
        insertFtsEntry(recipeId, title, description, ingredientsText, categoriesText, tagsText)
    }

    /**
     * Delete all FTS entries. Used as part of a full index rebuild.
     */
    @Query("DELETE FROM recipe_fts")
    suspend fun deleteAllFtsEntries()

    /**
     * Rebuild the FTS index from the recipe table.
     *
     * This indexes title and description from RecipeEntity directly.
     * For a complete rebuild including ingredients, categories, and tags text,
     * use deleteAllFtsEntries() followed by individual insertFtsEntry() calls
     * with fully composed text gathered from related tables.
     */
    @Query("""
        INSERT INTO recipe_fts(rowid, title, description, ingredients_text, categories_text, tags_text)
        SELECT r.id, r.title, COALESCE(r.description, ''), '', '', ''
        FROM recipe r
    """)
    suspend fun rebuildIndexFromRecipeTable()

    /**
     * Full index rebuild: clears and re-populates basic data from the recipe table.
     *
     * Note: This only indexes title and description. For a complete index
     * including ingredients/categories/tags, the repository layer should:
     * 1. Call deleteAllFtsEntries()
     * 2. Query all recipes with their related data
     * 3. Call insertFtsEntry() for each recipe with concatenated text
     */
    suspend fun rebuildIndex() {
        deleteAllFtsEntries()
        rebuildIndexFromRecipeTable()
    }
}
