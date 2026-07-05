package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.data.local.dao.CategoryDao
import com.rezeptbibliothek.app.data.local.dao.FilterDao
import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.RecipeFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import androidx.sqlite.db.SupportSQLiteQuery
import java.time.LocalDate

class FilterEngineImplTest {

    private lateinit var fakeFilterDao: FakeFilterDao
    private lateinit var fakeCategoryDao: FakeCategoryDaoForFilter
    private lateinit var filterEngine: FilterEngineImpl

    @BeforeEach
    fun setUp() {
        fakeFilterDao = FakeFilterDao()
        fakeCategoryDao = FakeCategoryDaoForFilter()
        filterEngine = FilterEngineImpl(fakeFilterDao, fakeCategoryDao)
    }

    // --- Base query tests ---

    @Test
    fun `empty filter set produces base query with no additional clauses`() {
        val query = filterEngine.buildFilterQuery(emptySet())
        val sql = query.sql

        assertEquals("SELECT * FROM recipe WHERE isArchived = 0 ORDER BY createdAt DESC", sql)
    }

    // --- ByCategory filter ---

    @Test
    fun `ByCategory filter adds subquery for category ids`() {
        val filters = setOf(RecipeFilter.ByCategory(setOf(1L, 2L, 3L)))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND id IN (SELECT recipeId FROM recipe_category WHERE categoryId IN (?,?,?))"))
    }

    @Test
    fun `ByCategory with empty set produces no additional clause`() {
        val filters = setOf(RecipeFilter.ByCategory(emptySet()))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertEquals("SELECT * FROM recipe WHERE isArchived = 0 ORDER BY createdAt DESC", sql)
    }

    // --- ByTags filter ---

    @Test
    fun `ByTags filter adds subquery for tag ids`() {
        val filters = setOf(RecipeFilter.ByTags(setOf(5L, 10L)))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND id IN (SELECT recipeId FROM recipe_tag WHERE tagId IN (?,?))"))
    }

    @Test
    fun `ByTags with empty set produces no additional clause`() {
        val filters = setOf(RecipeFilter.ByTags(emptySet()))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertEquals("SELECT * FROM recipe WHERE isArchived = 0 ORDER BY createdAt DESC", sql)
    }

    // --- ByCalories filter ---

    @Test
    fun `ByCalories with both min and max adds both bounds`() {
        val filters = setOf(RecipeFilter.ByCalories(min = 100, max = 500))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND caloriesKcal >= ?"))
        assertTrue(sql.contains("AND caloriesKcal <= ?"))
    }

    @Test
    fun `ByCalories with only min adds only lower bound`() {
        val filters = setOf(RecipeFilter.ByCalories(min = 100, max = null))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND caloriesKcal >= ?"))
        assertTrue(!sql.contains("AND caloriesKcal <= ?"))
    }

    @Test
    fun `ByCalories with only max adds only upper bound`() {
        val filters = setOf(RecipeFilter.ByCalories(min = null, max = 500))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(!sql.contains("AND caloriesKcal >= ?"))
        assertTrue(sql.contains("AND caloriesKcal <= ?"))
    }

    @Test
    fun `ByCalories with both null adds no clause`() {
        val filters = setOf(RecipeFilter.ByCalories(min = null, max = null))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertEquals("SELECT * FROM recipe WHERE isArchived = 0 ORDER BY createdAt DESC", sql)
    }

    // --- ByProtein filter ---

    @Test
    fun `ByProtein with both bounds adds both clauses`() {
        val filters = setOf(RecipeFilter.ByProtein(min = 20.0f, max = 50.0f))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND proteinGrams >= ?"))
        assertTrue(sql.contains("AND proteinGrams <= ?"))
    }

    @Test
    fun `ByProtein min-only adds only lower bound`() {
        val filters = setOf(RecipeFilter.ByProtein(min = 20.0f, max = null))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND proteinGrams >= ?"))
        assertTrue(!sql.contains("AND proteinGrams <= ?"))
    }

    // --- ByFat filter ---

    @Test
    fun `ByFat with both bounds adds both clauses`() {
        val filters = setOf(RecipeFilter.ByFat(min = 5.0f, max = 30.0f))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND fatGrams >= ?"))
        assertTrue(sql.contains("AND fatGrams <= ?"))
    }

    // --- ByCarbs filter ---

    @Test
    fun `ByCarbs with both bounds adds both clauses`() {
        val filters = setOf(RecipeFilter.ByCarbs(min = 10.0f, max = 60.0f))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND carbsGrams >= ?"))
        assertTrue(sql.contains("AND carbsGrams <= ?"))
    }

    // --- ByCookingTime filter ---

    @Test
    fun `ByCookingTime with both bounds adds both clauses`() {
        val filters = setOf(RecipeFilter.ByCookingTime(min = 10, max = 60))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND cookTimeMinutes >= ?"))
        assertTrue(sql.contains("AND cookTimeMinutes <= ?"))
    }

    @Test
    fun `ByCookingTime max-only adds only upper bound`() {
        val filters = setOf(RecipeFilter.ByCookingTime(min = null, max = 30))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(!sql.contains("AND cookTimeMinutes >= ?"))
        assertTrue(sql.contains("AND cookTimeMinutes <= ?"))
    }

    // --- ByPrepTime filter ---

    @Test
    fun `ByPrepTime with both bounds adds both clauses`() {
        val filters = setOf(RecipeFilter.ByPrepTime(min = 5, max = 20))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND prepTimeMinutes >= ?"))
        assertTrue(sql.contains("AND prepTimeMinutes <= ?"))
    }

    // --- ByDifficulty filter ---

    @Test
    fun `ByDifficulty adds IN clause with difficulty strings`() {
        val filters = setOf(RecipeFilter.ByDifficulty(setOf(Difficulty.EASY, Difficulty.MEDIUM)))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND difficulty IN (?,?)"))
    }

    @Test
    fun `ByDifficulty with empty set produces no additional clause`() {
        val filters = setOf(RecipeFilter.ByDifficulty(emptySet()))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertEquals("SELECT * FROM recipe WHERE isArchived = 0 ORDER BY createdAt DESC", sql)
    }

    // --- ByFavorites filter ---

    @Test
    fun `ByFavorites true adds isFavorite clause`() {
        val filters = setOf(RecipeFilter.ByFavorites(favoritesOnly = true))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND isFavorite = 1"))
    }

    @Test
    fun `ByFavorites false adds no clause`() {
        val filters = setOf(RecipeFilter.ByFavorites(favoritesOnly = false))
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertEquals("SELECT * FROM recipe WHERE isArchived = 0 ORDER BY createdAt DESC", sql)
    }

    // --- ByLastCooked filter ---

    @Test
    fun `ByLastCooked with both dates adds both bounds`() {
        val filters = setOf(
            RecipeFilter.ByLastCooked(
                from = LocalDate.of(2024, 1, 1),
                to = LocalDate.of(2024, 12, 31)
            )
        )
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND lastCookedAt >= ?"))
        assertTrue(sql.contains("AND lastCookedAt <= ?"))
    }

    @Test
    fun `ByLastCooked from-only adds only lower bound`() {
        val filters = setOf(
            RecipeFilter.ByLastCooked(from = LocalDate.of(2024, 6, 1), to = null)
        )
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND lastCookedAt >= ?"))
        assertTrue(!sql.contains("AND lastCookedAt <= ?"))
    }

    // --- ByDateAdded filter ---

    @Test
    fun `ByDateAdded with both dates adds both bounds`() {
        val filters = setOf(
            RecipeFilter.ByDateAdded(
                from = LocalDate.of(2024, 1, 1),
                to = LocalDate.of(2024, 6, 30)
            )
        )
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND createdAt >= ?"))
        assertTrue(sql.contains("AND createdAt <= ?"))
    }

    // --- Combined filters ---

    @Test
    fun `multiple filters combine with AND logic`() {
        val filters = setOf(
            RecipeFilter.ByFavorites(favoritesOnly = true),
            RecipeFilter.ByCookingTime(min = null, max = 30),
            RecipeFilter.ByDifficulty(setOf(Difficulty.EASY))
        )
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.contains("AND isFavorite = 1"))
        assertTrue(sql.contains("AND cookTimeMinutes <= ?"))
        assertTrue(sql.contains("AND difficulty IN (?)"))
    }

    @Test
    fun `query always ends with ORDER BY createdAt DESC`() {
        val filters = setOf(
            RecipeFilter.ByCalories(min = 100, max = 500),
            RecipeFilter.ByFavorites(favoritesOnly = true)
        )
        val query = filterEngine.buildFilterQuery(filters)
        val sql = query.sql

        assertTrue(sql.endsWith("ORDER BY createdAt DESC"))
    }

    // --- Integration test with Flow ---

    @Test
    fun `applyFilters returns mapped RecipeSummary list`() = runTest {
        val recipe = RecipeEntity(
            id = 1, title = "Test Recipe", description = null, servings = 4,
            prepTimeMinutes = 10, cookTimeMinutes = 30, difficulty = "easy",
            caloriesKcal = 400.0, proteinGrams = 35.0, fatGrams = 15.0, carbsGrams = 30.0,
            titleImageRef = null, source = null, isFavorite = true, isArchived = false,
            cookedCount = 5, lastCookedAt = null,
            createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()
        )
        fakeFilterDao.setResults(listOf(recipe))
        fakeCategoryDao.recipeCategoryMap[1L] = listOf(
            CategoryEntity(id = 1, name = "High Protein", isPredefined = true)
        )

        val results = filterEngine.applyFilters(
            setOf(RecipeFilter.ByFavorites(favoritesOnly = true))
        ).first()

        assertEquals(1, results.size)
        assertEquals("Test Recipe", results[0].title)
        assertEquals(true, results[0].isFavorite)
        assertEquals(listOf("High Protein"), results[0].categories)
    }

    // --- Fake DAOs ---

    private class FakeFilterDao : FilterDao {
        private val results = MutableStateFlow<List<RecipeEntity>>(emptyList())

        fun setResults(entities: List<RecipeEntity>) {
            results.value = entities
        }

        override fun filter(query: SupportSQLiteQuery): Flow<List<RecipeEntity>> {
            return results
        }
    }

    private class FakeCategoryDaoForFilter : CategoryDao {
        val recipeCategoryMap = mutableMapOf<Long, List<CategoryEntity>>()

        override suspend fun insert(category: CategoryEntity): Long = category.id
        override fun getAll(): Flow<List<CategoryEntity>> = MutableStateFlow(emptyList())
        override suspend fun getById(categoryId: Long): CategoryEntity? = null
        override suspend fun getByName(name: String): CategoryEntity? = null
        override suspend fun getPredefined(): List<CategoryEntity> = emptyList()
        override suspend fun getCustomCount(): Int = 0
        override suspend fun delete(categoryId: Long) {}
        override suspend fun getCategoriesForRecipe(recipeId: Long): List<CategoryEntity> {
            return recipeCategoryMap[recipeId] ?: emptyList()
        }
    }
}
