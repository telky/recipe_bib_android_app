package com.rezeptbibliothek.app.viewmodel

import com.rezeptbibliothek.app.data.repository.RecipeSorter
import com.rezeptbibliothek.app.domain.FilterEngine
import com.rezeptbibliothek.app.domain.model.RecipeFilter
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import com.rezeptbibliothek.app.domain.model.SortCriterion
import com.rezeptbibliothek.app.domain.model.SortDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class FilterViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeFilterEngine: FakeFilterEngine
    private lateinit var viewModel: FilterViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeFilterEngine = FakeFilterEngine()
        viewModel = FilterViewModel(fakeFilterEngine, RecipeSorter())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state has no active filters`() = runTest {
        assertEquals(emptySet<RecipeFilter>(), viewModel.activeFilters.value)
        assertEquals(SortCriterion.NEWEST_ADDED, viewModel.currentSort.value)
        assertEquals(SortDirection.DESCENDING, viewModel.sortDirection.value)
    }

    @Test
    fun `addFilter adds to active set`() = runTest {
        val filter = RecipeFilter.ByFavorites(true)

        viewModel.addFilter(filter)

        assertEquals(setOf(filter), viewModel.activeFilters.value)
    }

    @Test
    fun `addFilter multiple filters combines them`() = runTest {
        val filter1 = RecipeFilter.ByFavorites(true)
        val filter2 = RecipeFilter.ByCookingTime(min = 10, max = 30)

        viewModel.addFilter(filter1)
        viewModel.addFilter(filter2)

        assertEquals(setOf(filter1, filter2), viewModel.activeFilters.value)
    }

    @Test
    fun `removeFilter removes from active set`() = runTest {
        val filter1 = RecipeFilter.ByFavorites(true)
        val filter2 = RecipeFilter.ByCookingTime(min = 10, max = 30)
        viewModel.addFilter(filter1)
        viewModel.addFilter(filter2)

        viewModel.removeFilter(filter1)

        assertEquals(setOf(filter2), viewModel.activeFilters.value)
    }

    @Test
    fun `clearFilters empties active set`() = runTest {
        viewModel.addFilter(RecipeFilter.ByFavorites(true))
        viewModel.addFilter(RecipeFilter.ByCookingTime(min = 10, max = 30))

        viewModel.clearFilters()

        assertEquals(emptySet<RecipeFilter>(), viewModel.activeFilters.value)
    }

    @Test
    fun `setSort updates current sort criterion`() = runTest {
        viewModel.setSort(SortCriterion.TITLE)

        assertEquals(SortCriterion.TITLE, viewModel.currentSort.value)
    }

    @Test
    fun `toggleSortDirection switches between ASC and DESC`() = runTest {
        assertEquals(SortDirection.DESCENDING, viewModel.sortDirection.value)

        viewModel.toggleSortDirection()
        assertEquals(SortDirection.ASCENDING, viewModel.sortDirection.value)

        viewModel.toggleSortDirection()
        assertEquals(SortDirection.DESCENDING, viewModel.sortDirection.value)
    }

    @Test
    fun `filterCount reflects number of active filters`() = runTest {
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.filterCount.collect {}
        }

        viewModel.addFilter(RecipeFilter.ByFavorites(true))
        viewModel.addFilter(RecipeFilter.ByCookingTime(min = 5, max = null))
        advanceUntilIdle()

        assertEquals(2, viewModel.filterCount.value)
        collectJob.cancel()
    }

    @Test
    fun `filteredResults applies filters and sort`() = runTest {
        val recipe1 = sampleSummary(1, "Banana Smoothie", createdAt = Instant.ofEpochMilli(1000))
        val recipe2 = sampleSummary(2, "Apple Pie", createdAt = Instant.ofEpochMilli(2000))
        fakeFilterEngine.results = listOf(recipe1, recipe2)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.filteredResults.collect {}
        }

        viewModel.addFilter(RecipeFilter.ByFavorites(true))
        viewModel.setSort(SortCriterion.TITLE)
        viewModel.toggleSortDirection() // -> ASCENDING (A first)
        advanceUntilIdle()

        val results = viewModel.filteredResults.value
        assertEquals(2, results.size)
        assertEquals("Apple Pie", results[0].title)
        assertEquals("Banana Smoothie", results[1].title)
        collectJob.cancel()
    }

    @Test
    fun `filteredResults empty when no recipes match filters`() = runTest {
        fakeFilterEngine.results = emptyList()

        viewModel.addFilter(RecipeFilter.ByCalories(min = 9999, max = null))
        advanceUntilIdle()

        assertTrue(viewModel.filteredResults.value.isEmpty())
    }

    @Test
    fun `adding filter passes correct filter set to engine`() = runTest {
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.filteredResults.collect {}
        }

        val filter = RecipeFilter.ByCategory(setOf(1L, 2L))
        viewModel.addFilter(filter)
        advanceUntilIdle()

        assertEquals(setOf(filter), fakeFilterEngine.lastFilters)
        collectJob.cancel()
    }

    private fun sampleSummary(id: Long, title: String, createdAt: Instant = Instant.now()) = RecipeSummary(
        id = id,
        title = title,
        createdAt = createdAt
    )
}

/**
 * Fake FilterEngine for testing FilterViewModel in isolation.
 */
class FakeFilterEngine : FilterEngine {
    var results: List<RecipeSummary> = emptyList()
    var lastFilters: Set<RecipeFilter>? = null

    override fun applyFilters(filters: Set<RecipeFilter>): Flow<List<RecipeSummary>> {
        lastFilters = filters
        return flowOf(results)
    }
}
