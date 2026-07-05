package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.data.local.dao.CategoryDao
import com.rezeptbibliothek.app.data.local.dao.IngredientDao
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.SearchDao
import com.rezeptbibliothek.app.data.local.dao.TagDao
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.data.mapper.toSummary
import com.rezeptbibliothek.app.domain.SearchEngine
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Implementation of [SearchEngine] using Room's FTS4 for full-text search.
 *
 * Handles:
 * - Query sanitization (escaping FTS4 special characters)
 * - Prefix matching for live search (appending * to each word)
 * - Minimum query length enforcement (at least 2 characters)
 * - Relevance ranking via SQL (title > ingredients > description)
 *
 * Debounce for live search (300ms) is handled at the ViewModel layer.
 * This engine is optimized for sub-300ms response times on up to 5000 recipes.
 */
class SearchEngineImpl @Inject constructor(
    private val searchDao: SearchDao,
    private val categoryDao: CategoryDao,
    private val recipeDao: RecipeDao,
    private val ingredientDao: IngredientDao,
    private val tagDao: TagDao
) : SearchEngine {

    /**
     * Performs a full-text search across recipe titles, descriptions, ingredients,
     * categories, and tags.
     *
     * @param query The raw user query string
     * @return Flow emitting matching recipes ordered by relevance, or empty list
     *         if query is shorter than 2 characters
     */
    override fun search(query: String): Flow<List<RecipeSummary>> {
        val trimmedQuery = query.trim()

        // Require minimum 2 characters for search
        if (trimmedQuery.length < 2) {
            return flowOf(emptyList())
        }

        // Sanitize and format for FTS4
        val sanitized = sanitizeQuery(trimmedQuery)
        val ftsQuery = formatFtsQuery(sanitized)

        // If sanitization results in empty query, return empty
        if (ftsQuery.isBlank()) {
            return flowOf(emptyList())
        }

        return searchDao.search(ftsQuery, trimmedQuery).map { entities ->
            if (entities.isEmpty()) return@map emptyList()
            val recipeIds = entities.map { it.id }
            val allCategories = categoryDao.getCategoriesForRecipes(recipeIds)
            val categoriesByRecipeId = allCategories.groupBy(
                keySelector = { it.recipeId },
                valueTransform = { com.rezeptbibliothek.app.data.local.entity.CategoryEntity(id = it.id, name = it.name, isPredefined = it.isPredefined) }
            )
            entities.map { entity ->
                val categories = categoriesByRecipeId[entity.id].orEmpty()
                entity.toSummary(categories)
            }
        }
    }

    /**
     * Rebuilds the FTS4 index from scratch.
     *
     * Loads all recipes (active and archived) with their associated ingredients,
     * categories, and tags, then re-inserts FTS entries with concatenated
     * searchable text for each field.
     */
    override suspend fun rebuildIndex() {
        // Clear the existing FTS index
        searchDao.deleteAllFtsEntries()

        // Load all recipes including archived for a complete index
        val activeRecipes = recipeDao.observeAllRecipes().first()
        val archivedRecipes = recipeDao.observeArchivedRecipes().first()
        val allRecipes = activeRecipes + archivedRecipes

        // Re-insert FTS entries with full text from related tables
        for (recipe in allRecipes) {
            insertFtsEntryForRecipe(recipe)
        }
    }

    /**
     * Builds and inserts a single FTS entry for a recipe, including concatenated
     * text from ingredients, categories, and tags.
     */
    private suspend fun insertFtsEntryForRecipe(recipe: RecipeEntity) {
        val ingredients = ingredientDao.getByRecipeId(recipe.id)
        val categories = categoryDao.getCategoriesForRecipe(recipe.id)
        val tags = tagDao.getTagsForRecipe(recipe.id)

        searchDao.insertFtsEntry(
            recipeId = recipe.id,
            title = recipe.title,
            description = recipe.description.orEmpty(),
            ingredientsText = ingredients.joinToString(" ") { it.name },
            categoriesText = categories.joinToString(" ") { it.name },
            tagsText = tags.joinToString(" ") { it.name }
        )
    }

    companion object {
        /**
         * Sanitizes a query string for safe use with FTS4 MATCH syntax.
         *
         * Escaping rules:
         * - Double quotes are escaped by doubling them ("" → """")
         * - Standalone asterisks are removed
         * - Parentheses are removed
         */
        internal fun sanitizeQuery(query: String): String {
            return query
                .replace("\"", "\"\"")  // Escape double quotes
                .replace("*", "")       // Remove standalone asterisks
                .replace("(", "")       // Remove opening parentheses
                .replace(")", "")       // Remove closing parentheses
        }

        /**
         * Formats a sanitized query string as an FTS4 prefix query.
         *
         * Splits the query into words and appends * to each word for prefix matching.
         * Example: "chicken rice" → "chicken* rice*"
         */
        internal fun formatFtsQuery(sanitizedQuery: String): String {
            return sanitizedQuery
                .split("\\s+".toRegex())
                .filter { it.isNotBlank() }
                .joinToString(" ") { "$it*" }
        }
    }
}
