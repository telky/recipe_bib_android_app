package com.rezeptbibliothek.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezeptbibliothek.app.domain.SearchEngine
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel managing live search with debounce.
 *
 * Handles:
 * - Query state as StateFlow
 * - Debounced search (300ms) triggered when query ≥ 2 characters
 * - Clearing results when query < 2 characters
 * - Empty results state
 * - Error state for failed searches
 */
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchEngine: SearchEngine
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _searchResults = MutableStateFlow<List<RecipeSummary>>(emptyList())
    val searchResults: StateFlow<List<RecipeSummary>> = _searchResults.asStateFlow()

    private val _isEmpty = MutableStateFlow(false)
    val isEmpty: StateFlow<Boolean> = _isEmpty.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var searchJob: Job? = null

    companion object {
        internal const val DEBOUNCE_MS = 300L
        internal const val MIN_QUERY_LENGTH = 2
    }

    /**
     * Updates the search query. Triggers a debounced search if the query
     * is at least [MIN_QUERY_LENGTH] characters, or clears results if shorter.
     */
    fun setQuery(query: String) {
        _query.value = query
        _error.value = null

        // Cancel any pending search
        searchJob?.cancel()

        if (query.trim().length < MIN_QUERY_LENGTH) {
            // Clear results when query is too short
            _searchResults.value = emptyList()
            _isEmpty.value = false
            return
        }

        // Debounce search
        searchJob = viewModelScope.launch {
            delay(DEBOUNCE_MS)
            performSearch(query)
        }
    }

    private suspend fun performSearch(query: String) {
        searchEngine.search(query)
            .catch { e ->
                _error.value = e.message ?: "Suche konnte nicht ausgeführt werden"
                _searchResults.value = emptyList()
                _isEmpty.value = false
            }
            .collectLatest { results ->
                _searchResults.value = results
                _isEmpty.value = results.isEmpty()
                _error.value = null
            }
    }
}
