package com.rezeptbibliothek.app.domain.model

/**
 * Defines the available criteria by which recipes can be sorted.
 */
enum class SortCriterion {
    TITLE,
    NEWEST_ADDED,
    OLDEST_ADDED,
    COOKING_TIME,
    PROTEIN,
    CALORIES,
    RATING,
    FREQUENCY_COOKED
}

/**
 * Defines the direction in which results are sorted.
 */
enum class SortDirection {
    ASCENDING,
    DESCENDING
}

/**
 * Configuration for sorting a list of recipes.
 * Default: newest added, descending (most recent first).
 */
data class SortConfig(
    val criterion: SortCriterion = SortCriterion.NEWEST_ADDED,
    val direction: SortDirection = SortDirection.DESCENDING
)
