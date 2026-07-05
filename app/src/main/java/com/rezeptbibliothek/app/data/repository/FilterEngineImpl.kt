package com.rezeptbibliothek.app.data.repository

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.rezeptbibliothek.app.data.local.dao.CategoryDao
import com.rezeptbibliothek.app.data.local.dao.FilterDao
import com.rezeptbibliothek.app.data.mapper.toSummary
import com.rezeptbibliothek.app.domain.FilterEngine
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.RecipeFilter
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/**
 * Implementation of [FilterEngine] that dynamically builds SQL queries at runtime
 * to combine multiple filter criteria with AND logic using Room's @RawQuery support.
 *
 * Each active filter adds an AND clause to the base query. Unbounded range filters
 * (min-only or max-only) only constrain the specified bound.
 */
class FilterEngineImpl @Inject constructor(
    private val filterDao: FilterDao,
    private val categoryDao: CategoryDao
) : FilterEngine {

    override fun applyFilters(filters: Set<RecipeFilter>): Flow<List<RecipeSummary>> {
        val query = buildFilterQuery(filters)
        return filterDao.filter(query).map { entities ->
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
     * Builds a dynamic SQL query combining all active filters with AND logic.
     * Base query selects non-archived recipes; each filter appends an AND clause.
     */
    internal fun buildFilterQuery(filters: Set<RecipeFilter>): SupportSQLiteQuery {
        val sql = StringBuilder("SELECT * FROM recipe WHERE isArchived = 0")
        val args = mutableListOf<Any>()

        for (filter in filters) {
            when (filter) {
                is RecipeFilter.ByCategory -> {
                    if (filter.categoryIds.isNotEmpty()) {
                        val placeholders = filter.categoryIds.joinToString(",") { "?" }
                        sql.append(" AND id IN (SELECT recipeId FROM recipe_category WHERE categoryId IN ($placeholders))")
                        args.addAll(filter.categoryIds)
                    }
                }

                is RecipeFilter.ByTags -> {
                    if (filter.tagIds.isNotEmpty()) {
                        val placeholders = filter.tagIds.joinToString(",") { "?" }
                        sql.append(" AND id IN (SELECT recipeId FROM recipe_tag WHERE tagId IN ($placeholders))")
                        args.addAll(filter.tagIds)
                    }
                }

                is RecipeFilter.ByCalories -> {
                    filter.min?.let {
                        sql.append(" AND caloriesKcal >= ?")
                        args.add(it)
                    }
                    filter.max?.let {
                        sql.append(" AND caloriesKcal <= ?")
                        args.add(it)
                    }
                }

                is RecipeFilter.ByProtein -> {
                    filter.min?.let {
                        sql.append(" AND proteinGrams >= ?")
                        args.add(it)
                    }
                    filter.max?.let {
                        sql.append(" AND proteinGrams <= ?")
                        args.add(it)
                    }
                }

                is RecipeFilter.ByFat -> {
                    filter.min?.let {
                        sql.append(" AND fatGrams >= ?")
                        args.add(it)
                    }
                    filter.max?.let {
                        sql.append(" AND fatGrams <= ?")
                        args.add(it)
                    }
                }

                is RecipeFilter.ByCarbs -> {
                    filter.min?.let {
                        sql.append(" AND carbsGrams >= ?")
                        args.add(it)
                    }
                    filter.max?.let {
                        sql.append(" AND carbsGrams <= ?")
                        args.add(it)
                    }
                }

                is RecipeFilter.ByCookingTime -> {
                    filter.min?.let {
                        sql.append(" AND cookTimeMinutes >= ?")
                        args.add(it)
                    }
                    filter.max?.let {
                        sql.append(" AND cookTimeMinutes <= ?")
                        args.add(it)
                    }
                }

                is RecipeFilter.ByPrepTime -> {
                    filter.min?.let {
                        sql.append(" AND prepTimeMinutes >= ?")
                        args.add(it)
                    }
                    filter.max?.let {
                        sql.append(" AND prepTimeMinutes <= ?")
                        args.add(it)
                    }
                }

                is RecipeFilter.ByDifficulty -> {
                    if (filter.levels.isNotEmpty()) {
                        val placeholders = filter.levels.joinToString(",") { "?" }
                        sql.append(" AND difficulty IN ($placeholders)")
                        args.addAll(filter.levels.map { it.toDbString() })
                    }
                }

                is RecipeFilter.ByFavorites -> {
                    if (filter.favoritesOnly) {
                        sql.append(" AND isFavorite = 1")
                    }
                }

                is RecipeFilter.ByLastCooked -> {
                    filter.from?.let {
                        sql.append(" AND lastCookedAt >= ?")
                        args.add(it.toEpochMillis())
                    }
                    filter.to?.let {
                        sql.append(" AND lastCookedAt <= ?")
                        args.add(it.toEndOfDayEpochMillis())
                    }
                }

                is RecipeFilter.ByDateAdded -> {
                    filter.from?.let {
                        sql.append(" AND createdAt >= ?")
                        args.add(it.toEpochMillis())
                    }
                    filter.to?.let {
                        sql.append(" AND createdAt <= ?")
                        args.add(it.toEndOfDayEpochMillis())
                    }
                }
            }
        }

        sql.append(" ORDER BY createdAt DESC")

        return SimpleSQLiteQuery(sql.toString(), args.toTypedArray())
    }

    /**
     * Converts a [Difficulty] enum to its lowercase database string representation.
     */
    private fun Difficulty.toDbString(): String = when (this) {
        Difficulty.EASY -> "easy"
        Difficulty.MEDIUM -> "medium"
        Difficulty.HARD -> "hard"
    }

    /**
     * Converts a [LocalDate] to epoch milliseconds at the start of that day (midnight UTC).
     */
    private fun LocalDate.toEpochMillis(): Long {
        return atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
    }

    /**
     * Converts a [LocalDate] to epoch milliseconds at the end of that day (23:59:59.999 UTC).
     */
    private fun LocalDate.toEndOfDayEpochMillis(): Long {
        return atTime(23, 59, 59, 999_000_000)
            .atZone(ZoneId.of("UTC"))
            .toInstant()
            .toEpochMilli()
    }
}
