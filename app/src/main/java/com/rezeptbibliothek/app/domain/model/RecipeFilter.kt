package com.rezeptbibliothek.app.domain.model

import java.time.LocalDate

/**
 * Sealed class representing all available filter criteria for recipes.
 * Multiple filters are combined with AND logic by the FilterEngine.
 */
sealed class RecipeFilter {
    data class ByCategory(val categoryIds: Set<Long>) : RecipeFilter()
    data class ByTags(val tagIds: Set<Long>) : RecipeFilter()
    data class ByCalories(val min: Int?, val max: Int?) : RecipeFilter()
    data class ByProtein(val min: Float?, val max: Float?) : RecipeFilter()
    data class ByFat(val min: Float?, val max: Float?) : RecipeFilter()
    data class ByCarbs(val min: Float?, val max: Float?) : RecipeFilter()
    data class ByCookingTime(val min: Int?, val max: Int?) : RecipeFilter()
    data class ByPrepTime(val min: Int?, val max: Int?) : RecipeFilter()
    data class ByDifficulty(val levels: Set<Difficulty>) : RecipeFilter()
    data class ByFavorites(val favoritesOnly: Boolean) : RecipeFilter()
    data class ByLastCooked(val from: LocalDate?, val to: LocalDate?) : RecipeFilter()
    data class ByDateAdded(val from: LocalDate?, val to: LocalDate?) : RecipeFilter()
}
