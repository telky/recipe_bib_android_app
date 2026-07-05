package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.data.local.dao.CategoryDao
import com.rezeptbibliothek.app.data.local.dao.IngredientDao
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.SearchDao
import com.rezeptbibliothek.app.data.local.dao.TagDao
import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.data.local.entity.IngredientEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeCategoryEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeTagEntity
import com.rezeptbibliothek.app.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SearchEngineImplTest {

    private lateinit var fakeSearchDao: FakeSearchDao
    private lateinit var fakeCategoryDao: FakeCategoryDaoForSearch
    private lateinit var fakeRecipeDao: FakeRecipeDaoForSearch
    private lateinit var fakeIngredientDao: FakeIngredientDaoForSearch
    private lateinit var fakeTagDao: FakeTagDaoForSearch
    private lateinit var searchEngine: SearchEngineImpl

    @BeforeEach
    fun setUp() {
        fakeSearchDao = FakeSearchDao()
        fakeCategoryDao = FakeCategoryDaoForSearch()
        fakeRecipeDao = FakeRecipeDaoForSearch()
        fakeIngredientDao = FakeIngredientDaoForSearch()
        fakeTagDao = FakeTagDaoForSearch()
        searchEngine = SearchEngineImpl(
            searchDao = fakeSearchDao,
            categoryDao = fakeCategoryDao,
            recipeDao = fakeRecipeDao,
            ingredientDao = fakeIngredientDao,
            tagDao = fakeTagDao
        )
    }

    // --- Query sanitization tests ---

    @Test
    fun `sanitizeQuery escapes double quotes`() {
        val result = SearchEngineImpl.sanitizeQuery("\"chicken\"")
        assertEquals("\"\"chicken\"\"", result)
    }

    @Test
    fun `sanitizeQuery removes asterisks`() {
        val result = SearchEngineImpl.sanitizeQuery("chick*en")
        assertEquals("chicken", result)
    }

    @Test
    fun `sanitizeQuery removes parentheses`() {
        val result = SearchEngineImpl.sanitizeQuery("chicken (grilled)")
        assertEquals("chicken grilled", result)
    }

    @Test
    fun `sanitizeQuery handles combined special characters`() {
        val result = SearchEngineImpl.sanitizeQuery("\"test*\" (value)")
        assertEquals("\"\"test\"\" value", result)
    }

    @Test
    fun `sanitizeQuery leaves normal text unchanged`() {
        val result = SearchEngineImpl.sanitizeQuery("chicken rice")
        assertEquals("chicken rice", result)
    }

    // --- FTS query formatting tests ---

    @Test
    fun `formatFtsQuery appends asterisk to single word`() {
        val result = SearchEngineImpl.formatFtsQuery("chicken")
        assertEquals("chicken*", result)
    }

    @Test
    fun `formatFtsQuery appends asterisk to each word`() {
        val result = SearchEngineImpl.formatFtsQuery("chicken rice")
        assertEquals("chicken* rice*", result)
    }

    @Test
    fun `formatFtsQuery handles multiple spaces`() {
        val result = SearchEngineImpl.formatFtsQuery("chicken   rice")
        assertEquals("chicken* rice*", result)
    }

    @Test
    fun `formatFtsQuery returns empty for blank input`() {
        val result = SearchEngineImpl.formatFtsQuery("   ")
        assertEquals("", result)
    }

    // --- Search behavior tests ---

    @Test
    fun `search returns empty for query shorter than 2 characters`() = runTest {
        val result = searchEngine.search("a").first()
        assertTrue(result.isEmpty())
    }

    @Test
    fun `search returns empty for single character query`() = runTest {
        val result = searchEngine.search("x").first()
        assertTrue(result.isEmpty())
    }

    @Test
    fun `search returns empty for empty query`() = runTest {
        val result = searchEngine.search("").first()
        assertTrue(result.isEmpty())
    }

    @Test
    fun `search returns empty for whitespace-only query`() = runTest {
        val result = searchEngine.search("   ").first()
        assertTrue(result.isEmpty())
    }

    @Test
    fun `search returns empty for query that sanitizes to empty`() = runTest {
        val result = searchEngine.search("**").first()
        assertTrue(result.isEmpty())
    }

    @Test
    fun `search returns results for valid query of 2 characters`() = runTest {
        val recipe = createRecipeEntity(id = 1, title = "Chicken Curry")
        fakeSearchDao.setSearchResults(listOf(recipe))

        val result = searchEngine.search("ch").first()

        assertEquals(1, result.size)
        assertEquals("Chicken Curry", result[0].title)
    }

    @Test
    fun `search formats query as FTS prefix match`() = runTest {
        fakeSearchDao.setSearchResults(emptyList())

        searchEngine.search("chicken rice").first()

        assertEquals("chicken* rice*", fakeSearchDao.lastQuery)
        assertEquals("chicken rice", fakeSearchDao.lastRawQuery)
    }

    @Test
    fun `search sanitizes special characters before querying`() = runTest {
        fakeSearchDao.setSearchResults(emptyList())

        searchEngine.search("chicken (grilled)").first()

        assertEquals("chicken* grilled*", fakeSearchDao.lastQuery)
    }

    @Test
    fun `search trims whitespace from query`() = runTest {
        fakeSearchDao.setSearchResults(emptyList())

        searchEngine.search("  chicken  ").first()

        assertEquals("chicken*", fakeSearchDao.lastQuery)
        assertEquals("chicken", fakeSearchDao.lastRawQuery)
    }

    @Test
    fun `search maps entities to RecipeSummary with categories`() = runTest {
        val recipe = createRecipeEntity(id = 1, title = "Test Recipe")
        fakeSearchDao.setSearchResults(listOf(recipe))
        fakeCategoryDao.recipeCategoryMap[1L] = listOf(
            CategoryEntity(id = 10, name = "High Protein", isPredefined = true)
        )

        val result = searchEngine.search("test").first()

        assertEquals(1, result.size)
        assertEquals("Test Recipe", result[0].title)
        assertEquals(listOf("High Protein"), result[0].categories)
    }

    // --- Rebuild index tests ---

    @Test
    fun `rebuildIndex clears existing entries and re-inserts`() = runTest {
        val recipe = createRecipeEntity(id = 1, title = "Chicken Curry")
        fakeRecipeDao.activeRecipes = listOf(recipe)
        fakeIngredientDao.ingredientMap[1L] = listOf(
            IngredientEntity(id = 1, recipeId = 1, name = "Chicken", amount = 500.0, unit = "g", sortOrder = 0),
            IngredientEntity(id = 2, recipeId = 1, name = "Curry Paste", amount = 2.0, unit = "EL", sortOrder = 1)
        )
        fakeCategoryDao.recipeCategoryMap[1L] = listOf(
            CategoryEntity(id = 1, name = "High Protein", isPredefined = true)
        )
        fakeTagDao.tagMap[1L] = listOf(
            TagEntity(id = 1, name = "Fitness", normalizedName = "fitness")
        )

        searchEngine.rebuildIndex()

        assertTrue(fakeSearchDao.allEntriesDeleted)
        assertEquals(1, fakeSearchDao.insertedEntries.size)

        val entry = fakeSearchDao.insertedEntries[0]
        assertEquals(1L, entry.recipeId)
        assertEquals("Chicken Curry", entry.title)
        assertEquals("Chicken Curry Paste", entry.ingredientsText)
        assertEquals("High Protein", entry.categoriesText)
        assertEquals("Fitness", entry.tagsText)
    }

    @Test
    fun `rebuildIndex includes archived recipes`() = runTest {
        val active = createRecipeEntity(id = 1, title = "Active Recipe", isArchived = false)
        val archived = createRecipeEntity(id = 2, title = "Archived Recipe", isArchived = true)
        fakeRecipeDao.activeRecipes = listOf(active)
        fakeRecipeDao.archivedRecipes = listOf(archived)

        searchEngine.rebuildIndex()

        assertEquals(2, fakeSearchDao.insertedEntries.size)
        assertTrue(fakeSearchDao.insertedEntries.any { it.recipeId == 1L })
        assertTrue(fakeSearchDao.insertedEntries.any { it.recipeId == 2L })
    }

    @Test
    fun `rebuildIndex handles recipe with no ingredients or categories or tags`() = runTest {
        val recipe = createRecipeEntity(id = 1, title = "Simple Recipe")
        fakeRecipeDao.activeRecipes = listOf(recipe)

        searchEngine.rebuildIndex()

        assertEquals(1, fakeSearchDao.insertedEntries.size)
        val entry = fakeSearchDao.insertedEntries[0]
        assertEquals("", entry.ingredientsText)
        assertEquals("", entry.categoriesText)
        assertEquals("", entry.tagsText)
    }

    // --- Helpers ---

    private fun createRecipeEntity(
        id: Long = 1,
        title: String = "Test Recipe",
        isArchived: Boolean = false
    ): RecipeEntity = RecipeEntity(
        id = id,
        title = title,
        description = "A test recipe",
        servings = 4,
        prepTimeMinutes = 10,
        cookTimeMinutes = 30,
        difficulty = "easy",
        caloriesKcal = 400.0,
        proteinGrams = 35.0,
        fatGrams = 15.0,
        carbsGrams = 30.0,
        titleImageRef = null,
        source = null,
        isFavorite = false,
        isArchived = isArchived,
        cookedCount = 0,
        lastCookedAt = null,
        createdAt = System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis()
    )

    // --- Fake DAOs ---

    private class FakeSearchDao : SearchDao {
        var lastQuery: String? = null
        var lastRawQuery: String? = null
        var allEntriesDeleted = false
        val insertedEntries = mutableListOf<FtsEntry>()
        private val searchResults = MutableStateFlow<List<RecipeEntity>>(emptyList())

        data class FtsEntry(
            val recipeId: Long,
            val title: String,
            val description: String,
            val ingredientsText: String,
            val categoriesText: String,
            val tagsText: String
        )

        fun setSearchResults(results: List<RecipeEntity>) {
            searchResults.value = results
        }

        override fun search(query: String, rawQuery: String): Flow<List<RecipeEntity>> {
            lastQuery = query
            lastRawQuery = rawQuery
            return searchResults
        }

        override suspend fun insertFtsEntry(
            recipeId: Long,
            title: String,
            description: String,
            ingredientsText: String,
            categoriesText: String,
            tagsText: String
        ) {
            insertedEntries.add(
                FtsEntry(recipeId, title, description, ingredientsText, categoriesText, tagsText)
            )
        }

        override suspend fun deleteFtsEntry(recipeId: Long) {
            insertedEntries.removeAll { it.recipeId == recipeId }
        }

        override suspend fun updateFtsEntry(
            recipeId: Long,
            title: String,
            description: String,
            ingredientsText: String,
            categoriesText: String,
            tagsText: String
        ) {
            deleteFtsEntry(recipeId)
            insertFtsEntry(recipeId, title, description, ingredientsText, categoriesText, tagsText)
        }

        override suspend fun deleteAllFtsEntries() {
            allEntriesDeleted = true
            insertedEntries.clear()
        }

        override suspend fun rebuildIndexFromRecipeTable() {
            // No-op for fake
        }

        override suspend fun rebuildIndex() {
            deleteAllFtsEntries()
            rebuildIndexFromRecipeTable()
        }
    }

    private class FakeCategoryDaoForSearch : CategoryDao {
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

    private class FakeRecipeDaoForSearch : RecipeDao {
        var activeRecipes: List<RecipeEntity> = emptyList()
        var archivedRecipes: List<RecipeEntity> = emptyList()

        override suspend fun insertRecipe(entity: RecipeEntity): Long = entity.id
        override suspend fun updateRecipe(entity: RecipeEntity) {}
        override suspend fun deleteRecipe(recipeId: Long) {}
        override suspend fun getRecipeById(recipeId: Long): RecipeEntity? = null
        override fun observeAllRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(activeRecipes)
        override fun observeFavoriteRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
        override fun observeArchivedRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(archivedRecipes)
        override suspend fun setArchived(recipeId: Long, archived: Boolean, updatedAt: Long) {}
        override suspend fun setFavorite(recipeId: Long, favorite: Boolean, updatedAt: Long) {}
        override suspend fun updateTitleImageRef(recipeId: Long, titleImageRef: String?, updatedAt: Long) {}
        override suspend fun incrementCookedCount(recipeId: Long, updatedAt: Long) {}
        override suspend fun updateLastCookedAt(recipeId: Long, timestamp: Long, updatedAt: Long) {}
        override fun observeRecipesByCategory(categoryId: Long): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
        override fun getRecentlyAdded(limit: Int): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
        override fun getRecentlyCooked(limit: Int): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
        override fun getMostCooked(limit: Int): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
        override suspend fun insertRecipeCategory(entity: RecipeCategoryEntity) {}
        override suspend fun deleteRecipeCategories(recipeId: Long) {}
        override suspend fun deleteRecipesForCategory(categoryId: Long) {}
        override suspend fun insertRecipeTag(entity: RecipeTagEntity) {}
        override suspend fun deleteRecipeTags(recipeId: Long) {}
        override suspend fun deleteRecipesForTag(tagId: Long) {}
        override suspend fun insertRecipeWithCategories(recipe: RecipeEntity, categoryIds: List<Long>): Long = recipe.id
        override suspend fun insertRecipeWithTags(recipe: RecipeEntity, tagIds: List<Long>): Long = recipe.id
        override suspend fun replaceRecipeCategories(recipeId: Long, categoryIds: List<Long>) {}
        override suspend fun replaceRecipeTags(recipeId: Long, tagIds: List<Long>) {}
    }

    private class FakeIngredientDaoForSearch : IngredientDao {
        val ingredientMap = mutableMapOf<Long, List<IngredientEntity>>()

        override suspend fun insertAll(ingredients: List<IngredientEntity>) {}
        override suspend fun getByRecipeId(recipeId: Long): List<IngredientEntity> {
            return ingredientMap[recipeId] ?: emptyList()
        }
        override suspend fun deleteByRecipeId(recipeId: Long) {}
    }

    private class FakeTagDaoForSearch : TagDao {
        val tagMap = mutableMapOf<Long, List<TagEntity>>()

        override suspend fun insert(tag: TagEntity): Long = tag.id
        override fun getAll(): Flow<List<TagEntity>> = MutableStateFlow(emptyList())
        override suspend fun getByNormalizedName(normalizedName: String): TagEntity? = null
        override suspend fun searchByName(query: String): List<TagEntity> = emptyList()
        override suspend fun delete(tagId: Long) {}
        override suspend fun getTagsForRecipe(recipeId: Long): List<TagEntity> {
            return tagMap[recipeId] ?: emptyList()
        }
    }
}
