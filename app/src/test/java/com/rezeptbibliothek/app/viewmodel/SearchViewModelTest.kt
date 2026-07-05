package com.rezeptbibliothek.app.viewmodel

import com.rezeptbibliothek.app.domain.SearchEngine
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeSearchEngine: FakeSearchEngine
    private lateinit var viewModel: SearchViewModel

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeSearchEngine = FakeSearchEngine()
        viewModel = SearchViewModel(fakeSearchEngine)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state has empty query and results`() = runTest {
        assertEquals("", viewModel.query.value)
        assertEquals(emptyList<RecipeSummary>(), viewModel.searchResults.value)
        assertFalse(viewModel.isEmpty.value)
        assertNull(viewModel.error.value)
    }

    @Test
    fun `setQuery updates query state immediately`() = runTest {
        viewModel.setQuery("ch")
        assertEquals("ch", viewModel.query.value)
    }

    @Test
    fun `query shorter than 2 chars clears results without searching`() = runTest {
        // First, set a valid query to get results
        fakeSearchEngine.results = listOf(sampleSummary(1, "Chicken"))
        viewModel.setQuery("ch")
        advanceTimeBy(350)
        advanceUntilIdle()

        // Now set query below min length
        viewModel.setQuery("c")

        assertEquals(emptyList<RecipeSummary>(), viewModel.searchResults.value)
        assertFalse(viewModel.isEmpty.value)
    }

    @Test
    fun `empty query clears results`() = runTest {
        viewModel.setQuery("")

        assertEquals(emptyList<RecipeSummary>(), viewModel.searchResults.value)
        assertFalse(viewModel.isEmpty.value)
    }

    @Test
    fun `valid query triggers search after debounce`() = runTest {
        fakeSearchEngine.results = listOf(sampleSummary(1, "Chicken Curry"))

        viewModel.setQuery("chi")

        // Before debounce expires: no results
        advanceTimeBy(200)
        assertEquals(emptyList<RecipeSummary>(), viewModel.searchResults.value)

        // After debounce expires: results appear
        advanceTimeBy(150)
        advanceUntilIdle()

        assertEquals(1, viewModel.searchResults.value.size)
        assertEquals("Chicken Curry", viewModel.searchResults.value[0].title)
        assertFalse(viewModel.isEmpty.value)
    }

    @Test
    fun `empty results set isEmpty to true`() = runTest {
        fakeSearchEngine.results = emptyList()

        viewModel.setQuery("xyz")
        advanceTimeBy(350)
        advanceUntilIdle()

        assertTrue(viewModel.isEmpty.value)
        assertEquals(emptyList<RecipeSummary>(), viewModel.searchResults.value)
    }

    @Test
    fun `rapid typing only triggers last search (debounce cancellation)`() = runTest {
        fakeSearchEngine.results = listOf(sampleSummary(1, "Result for last"))

        viewModel.setQuery("ch")
        advanceTimeBy(100)
        viewModel.setQuery("chi")
        advanceTimeBy(100)
        viewModel.setQuery("chic")
        advanceTimeBy(350)
        advanceUntilIdle()

        // Only the last query should be searched
        assertEquals("chic", fakeSearchEngine.lastSearchedQuery)
    }

    @Test
    fun `search error sets error state`() = runTest {
        fakeSearchEngine.shouldThrow = true

        viewModel.setQuery("test")
        advanceTimeBy(350)
        advanceUntilIdle()

        assertEquals("Search failed", viewModel.error.value)
        assertEquals(emptyList<RecipeSummary>(), viewModel.searchResults.value)
        assertFalse(viewModel.isEmpty.value)
    }

    @Test
    fun `new query clears previous error`() = runTest {
        fakeSearchEngine.shouldThrow = true
        viewModel.setQuery("err")
        advanceTimeBy(350)
        advanceUntilIdle()
        assertEquals("Search failed", viewModel.error.value)

        // New query clears error
        fakeSearchEngine.shouldThrow = false
        fakeSearchEngine.results = listOf(sampleSummary(1, "Good result"))
        viewModel.setQuery("good")
        // Error cleared immediately on new query
        assertNull(viewModel.error.value)
    }

    private fun sampleSummary(id: Long, title: String) = RecipeSummary(
        id = id,
        title = title,
        createdAt = Instant.now()
    )
}

/**
 * Fake SearchEngine for testing SearchViewModel in isolation.
 */
class FakeSearchEngine : SearchEngine {
    var results: List<RecipeSummary> = emptyList()
    var shouldThrow: Boolean = false
    var lastSearchedQuery: String? = null

    override fun search(query: String): Flow<List<RecipeSummary>> {
        lastSearchedQuery = query
        if (shouldThrow) {
            return kotlinx.coroutines.flow.flow { throw RuntimeException("Search failed") }
        }
        return flowOf(results)
    }

    override suspend fun rebuildIndex() {
        // no-op for testing
    }
}
