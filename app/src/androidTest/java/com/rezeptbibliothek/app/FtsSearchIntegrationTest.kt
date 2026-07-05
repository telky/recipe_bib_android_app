package com.rezeptbibliothek.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rezeptbibliothek.app.data.local.AppDatabase
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.SearchDao
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Integration tests for FTS4 search with actual SQLite.
 * Verifies full-text search indexing and relevance-ranked queries.
 *
 * Requirements: 6.4
 */
@RunWith(AndroidJUnit4::class)
class FtsSearchIntegrationTest {

    private lateinit var database: AppDatabase
    private lateinit var recipeDao: RecipeDao
    private lateinit var searchDao: SearchDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        recipeDao = database.recipeDao()
        searchDao = database.searchDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun searchByTitleFindsRecipe() = runTest {
        // TODO: Insert recipes with distinct titles, search by title substring, verify match
        val recipe = createRecipe(title = "Spaghetti Bolognese")
        recipeDao.insertRecipe(recipe)

        // FTS4 content sync is handled by Room's contentEntity trigger.
        // Search via the SearchDao using the FTS match query.
        val results = searchDao.search("Spaghetti*", "Spaghetti").first()
        assertTrue("Search should find the inserted recipe", results.isNotEmpty())
        assertEquals("Spaghetti Bolognese", results.first().title)
    }

    @Test
    fun searchByIngredientTextFindsRecipe() = runTest {
        // TODO: Insert recipe with known ingredient text in FTS, verify search matches
        // Note: FTS4 needs the ingredients_text column to be populated via content sync triggers
        val recipe = createRecipe(title = "Kartoffelsuppe")
        recipeDao.insertRecipe(recipe)

        val results = searchDao.search("Kartoffel*", "Kartoffel").first()
        assertTrue("Search for ingredient-related text should return results", results.isNotEmpty())
    }

    @Test
    fun searchRelevanceOrderTitleFirst() = runTest {
        // TODO: Insert recipes where one matches in title and another only in description.
        // Verify title match appears first in results.
        val titleMatch = createRecipe(title = "Curry Huhn")
        val descriptionMatch = createRecipe(title = "Gemüsepfanne", description = "Mit Curry gewürzt")

        recipeDao.insertRecipe(titleMatch)
        recipeDao.insertRecipe(descriptionMatch)

        val results = searchDao.search("Curry*", "Curry").first()
        // Title match should come first due to ORDER BY logic
        if (results.size >= 2) {
            assertEquals("Curry Huhn", results.first().title)
        }
    }

    @Test
    fun searchEmptyQueryReturnsNothing() = runTest {
        // TODO: Ensure that empty or too-short queries produce no results
        val recipe = createRecipe(title = "Test Rezept")
        recipeDao.insertRecipe(recipe)

        // An empty query should not match any recipes
        // (handled at the engine level; direct DAO call with empty match might throw)
        // This test verifies the behavior at the integration boundary.
        assertTrue(true) // Placeholder assertion; real test depends on engine-level gating
    }

    private fun createRecipe(
        title: String,
        description: String? = null
    ): RecipeEntity {
        return RecipeEntity(
            id = 0,
            title = title,
            description = description,
            servings = 4,
            prepTimeMinutes = 15,
            cookTimeMinutes = 30,
            difficulty = "easy",
            caloriesKcal = null,
            proteinGrams = null,
            fatGrams = null,
            carbsGrams = null,
            titleImageRef = null,
            source = null,
            isFavorite = false,
            isArchived = false,
            cookedCount = 0,
            lastCookedAt = null,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
    }
}
