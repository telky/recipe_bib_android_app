package com.rezeptbibliothek.app.domain

import com.rezeptbibliothek.app.domain.model.RecipeFilter
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import kotlinx.coroutines.flow.Flow

/**
 * Interface for applying combinable filters to the recipe collection.
 * All active filters are combined with AND logic.
 */
interface FilterEngine {
    fun applyFilters(filters: Set<RecipeFilter>): Flow<List<RecipeSummary>>
}
