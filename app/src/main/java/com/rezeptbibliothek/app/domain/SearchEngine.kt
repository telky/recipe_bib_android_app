package com.rezeptbibliothek.app.domain

import com.rezeptbibliothek.app.domain.model.RecipeSummary
import kotlinx.coroutines.flow.Flow

/**
 * Interface for full-text search across recipes using FTS4.
 */
interface SearchEngine {
    fun search(query: String): Flow<List<RecipeSummary>>
    suspend fun rebuildIndex()
}
