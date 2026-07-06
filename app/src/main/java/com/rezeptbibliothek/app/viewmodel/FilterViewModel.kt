package com.rezeptbibliothek.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezeptbibliothek.app.data.repository.RecipeSorter
import com.rezeptbibliothek.app.domain.FilterEngine
import com.rezeptbibliothek.app.domain.model.RecipeFilter
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import com.rezeptbibliothek.app.domain.model.SortConfig
import com.rezeptbibliothek.app.domain.model.SortCriterion
import com.rezeptbibliothek.app.domain.model.SortDirection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * ViewModel managing recipe filtering and sorting.
 *
 * Handles:
 * - Active filters as StateFlow (combined with AND logic)
 * - Sort criterion and direction selection
 * - Filtered + sorted results as StateFlow
 * - Filter count for UI display
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class FilterViewModel @Inject constructor(
    private val filterEngine: FilterEngine,
    private val recipeSorter: RecipeSorter
) : ViewModel() {

    private val _activeFilters = MutableStateFlow<Set<RecipeFilter>>(emptySet())
    val activeFilters: StateFlow<Set<RecipeFilter>> = _activeFilters.asStateFlow()

    private val _currentSort = MutableStateFlow(SortCriterion.NEWEST_ADDED)
    val currentSort: StateFlow<SortCriterion> = _currentSort.asStateFlow()

    private val _sortDirection = MutableStateFlow(SortDirection.DESCENDING)
    val sortDirection: StateFlow<SortDirection> = _sortDirection.asStateFlow()

    /**
     * Number of currently active filters.
     */
    val filterCount: StateFlow<Int> = _activeFilters
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /**
     * Filtered and sorted recipe results. Reacts to changes in filters, sort criterion,
     * and sort direction. Results are first filtered via the FilterEngine (AND logic),
     * then sorted via the RecipeSorter.
     */
    val filteredResults: StateFlow<List<RecipeSummary>> = _activeFilters
        .flatMapLatest { filters ->
            filterEngine.applyFilters(filters)
        }
        .combine(
            combine(_currentSort, _sortDirection) { criterion, direction ->
                SortConfig(criterion, direction)
            }
        ) { recipes, sortConfig ->
            recipeSorter.sort(recipes, sortConfig)
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Adds a filter to the active filter set. Filters are combined with AND logic.
     */
    fun addFilter(filter: RecipeFilter) {
        _activeFilters.value = _activeFilters.value + filter
    }

    /**
     * Removes a specific filter from the active set.
     */
    fun removeFilter(filter: RecipeFilter) {
        _activeFilters.value = _activeFilters.value - filter
    }

    /**
     * Clears all active filters, returning to an unfiltered view.
     */
    fun clearFilters() {
        _activeFilters.value = emptySet()
    }

    /**
     * Sets the sort criterion. Does not change the sort direction.
     */
    fun setSort(criteria: SortCriterion) {
        _currentSort.value = criteria
    }

    /**
     * Toggles the sort direction between ASCENDING and DESCENDING.
     */
    fun toggleSortDirection() {
        _sortDirection.value = when (_sortDirection.value) {
            SortDirection.ASCENDING -> SortDirection.DESCENDING
            SortDirection.DESCENDING -> SortDirection.ASCENDING
        }
    }
}
