package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.domain.model.RecipeSummary
import com.rezeptbibliothek.app.domain.model.SortConfig
import com.rezeptbibliothek.app.domain.model.SortCriterion
import com.rezeptbibliothek.app.domain.model.SortDirection
import javax.inject.Inject

/**
 * Sorts a list of [RecipeSummary] based on a [SortConfig].
 *
 * Null handling: recipes with null values for the sort field are always placed at the end
 * of the sorted list, regardless of sort direction.
 *
 * Direction: each sort criterion has a natural direction. If the configured direction
 * matches the natural direction, the comparator is used as-is. If opposite, the comparator
 * is reversed (but nulls still go to the end).
 */
class RecipeSorter @Inject constructor() {

    /**
     * Sorts the given list of [RecipeSummary] according to [sortConfig].
     * Returns a new sorted list; the input list is not modified.
     */
    fun sort(recipes: List<RecipeSummary>, sortConfig: SortConfig): List<RecipeSummary> {
        val comparator = buildComparator(sortConfig)
        return recipes.sortedWith(comparator)
    }

    private fun buildComparator(sortConfig: SortConfig): Comparator<RecipeSummary> {
        return when (sortConfig.criterion) {
            SortCriterion.TITLE -> buildStringComparator(
                selector = { it.title },
                naturalDirection = SortDirection.ASCENDING,
                requestedDirection = sortConfig.direction
            )

            SortCriterion.NEWEST_ADDED -> buildComparableComparator(
                selector = { it.createdAt },
                naturalDirection = SortDirection.DESCENDING,
                requestedDirection = sortConfig.direction
            )

            SortCriterion.OLDEST_ADDED -> buildComparableComparator(
                selector = { it.createdAt },
                naturalDirection = SortDirection.ASCENDING,
                requestedDirection = sortConfig.direction
            )

            SortCriterion.COOKING_TIME -> buildNullableComparator(
                selector = { it.cookTimeMinutes },
                naturalDirection = SortDirection.ASCENDING,
                requestedDirection = sortConfig.direction
            )

            SortCriterion.PROTEIN -> buildNullableComparator(
                selector = { it.proteinGrams },
                naturalDirection = SortDirection.DESCENDING,
                requestedDirection = sortConfig.direction
            )

            SortCriterion.CALORIES -> buildNullableComparator(
                selector = { it.caloriesKcal },
                naturalDirection = SortDirection.ASCENDING,
                requestedDirection = sortConfig.direction
            )

            SortCriterion.RATING -> buildComparableComparator(
                selector = { it.cookedCount },
                naturalDirection = SortDirection.DESCENDING,
                requestedDirection = sortConfig.direction
            )

            SortCriterion.FREQUENCY_COOKED -> buildComparableComparator(
                selector = { it.cookedCount },
                naturalDirection = SortDirection.DESCENDING,
                requestedDirection = sortConfig.direction
            )
        }
    }

    /**
     * Builds a comparator for a non-null Comparable field (e.g., createdAt, cookedCount).
     * Since the field is never null, no null-at-end logic is needed.
     * The [requestedDirection] directly determines the sort order.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun <T : Comparable<T>> buildComparableComparator(
        selector: (RecipeSummary) -> T,
        naturalDirection: SortDirection,
        requestedDirection: SortDirection
    ): Comparator<RecipeSummary> {
        val baseComparator = compareBy(selector)
        return if (requestedDirection == SortDirection.ASCENDING) baseComparator
        else baseComparator.reversed()
    }

    /**
     * Builds a comparator for a String field with case-insensitive comparison.
     * String fields are never null in RecipeSummary (title is required).
     * The [requestedDirection] directly determines the sort order.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun buildStringComparator(
        selector: (RecipeSummary) -> String,
        naturalDirection: SortDirection,
        requestedDirection: SortDirection
    ): Comparator<RecipeSummary> {
        val baseComparator = Comparator<RecipeSummary> { a, b ->
            selector(a).compareTo(selector(b), ignoreCase = true)
        }
        return if (requestedDirection == SortDirection.ASCENDING) baseComparator
        else baseComparator.reversed()
    }

    /**
     * Builds a comparator for a nullable Comparable field.
     * Null values are always placed at the end regardless of sort direction.
     *
     * The [requestedDirection] directly determines the sort order:
     * ASCENDING = smallest values first, DESCENDING = largest values first.
     * The [naturalDirection] parameter is unused here but retained for API symmetry -
     * it serves as documentation of the field's default direction when first selected.
     */
    @Suppress("UNUSED_PARAMETER")
    private fun <T : Comparable<T>> buildNullableComparator(
        selector: (RecipeSummary) -> T?,
        naturalDirection: SortDirection,
        requestedDirection: SortDirection
    ): Comparator<RecipeSummary> {
        val ascending = requestedDirection == SortDirection.ASCENDING

        return Comparator { a, b ->
            val valA = selector(a)
            val valB = selector(b)

            // Null handling: nulls always go to the end
            if (valA == null && valB == null) return@Comparator 0
            if (valA == null) return@Comparator 1
            if (valB == null) return@Comparator -1

            // Compare non-null values with direction applied
            val comparison = valA.compareTo(valB)
            if (ascending) comparison else -comparison
        }
    }
}
