package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.TagDao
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

class TagRepositoryImplTest {

    private lateinit var fakeTagDao: FakeTagDao
    private lateinit var fakeRecipeDao: FakeRecipeDaoForTag
    private lateinit var repository: TagRepositoryImpl

    @BeforeEach
    fun setUp() {
        fakeTagDao = FakeTagDao()
        fakeRecipeDao = FakeRecipeDaoForTag()
        repository = TagRepositoryImpl(fakeTagDao, fakeRecipeDao)
    }

    @Test
    fun `create valid tag succeeds`() = runTest {
        val result = repository.create("Fitness")

        assertTrue(result.isSuccess)
        val id = result.getOrThrow()
        assertTrue(id > 0)
        assertEquals(1, fakeTagDao.tags.size)
        assertEquals("Fitness", fakeTagDao.tags[0].name)
        assertEquals("fitness", fakeTagDao.tags[0].normalizedName)
    }

    @Test
    fun `create trims whitespace from name`() = runTest {
        val result = repository.create("  Fitness  ")

        assertTrue(result.isSuccess)
        assertEquals("Fitness", fakeTagDao.tags[0].name)
        assertEquals("fitness", fakeTagDao.tags[0].normalizedName)
    }

    @Test
    fun `create rejects empty name`() = runTest {
        val result = repository.create("")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun `create rejects whitespace-only name`() = runTest {
        val result = repository.create("   ")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("empty"))
    }

    @Test
    fun `create rejects name exceeding 50 characters`() = runTest {
        val longName = "a".repeat(51)
        val result = repository.create(longName)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("50"))
    }

    @Test
    fun `create accepts name of exactly 50 characters`() = runTest {
        val name = "a".repeat(50)
        val result = repository.create(name)

        assertTrue(result.isSuccess)
    }

    @Test
    fun `create rejects case-insensitive duplicate`() = runTest {
        repository.create("Fitness")
        val result = repository.create("FITNESS")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("already exists"))
    }

    @Test
    fun `create normalizes name to lowercase for uniqueness`() = runTest {
        repository.create("High Protein")

        val tag = fakeTagDao.tags[0]
        assertEquals("High Protein", tag.name)
        assertEquals("high protein", tag.normalizedName)
    }

    @Test
    fun `delete removes tag and recipe associations`() = runTest {
        fakeTagDao.tags.add(TagEntity(id = 5, name = "Old", normalizedName = "old"))

        repository.delete(5L)

        assertTrue(fakeTagDao.tags.isEmpty())
        assertTrue(fakeRecipeDao.deletedTagAssociations.contains(5L))
    }

    @Test
    fun `searchByName returns matching tag names`() = runTest {
        fakeTagDao.tags.addAll(
            listOf(
                TagEntity(id = 1, name = "Fitness", normalizedName = "fitness"),
                TagEntity(id = 2, name = "High Protein", normalizedName = "high protein"),
                TagEntity(id = 3, name = "Low Fat", normalizedName = "low fat")
            )
        )

        val results = repository.searchByName("fit")

        assertEquals(listOf("Fitness"), results)
    }

    @Test
    fun `searchByName returns empty for blank query`() = runTest {
        fakeTagDao.tags.add(TagEntity(id = 1, name = "Fitness", normalizedName = "fitness"))

        val results = repository.searchByName("   ")

        assertTrue(results.isEmpty())
    }

    @Test
    fun `searchByName trims query`() = runTest {
        fakeTagDao.tags.add(TagEntity(id = 1, name = "Fitness", normalizedName = "fitness"))

        val results = repository.searchByName("  fit  ")

        assertEquals(listOf("Fitness"), results)
    }

    @Test
    fun `getTagsForRecipe returns tag names`() = runTest {
        fakeTagDao.recipeTagMap[1L] = listOf(
            TagEntity(id = 1, name = "Fitness", normalizedName = "fitness"),
            TagEntity(id = 2, name = "Quick", normalizedName = "quick")
        )

        val names = repository.getTagsForRecipe(1L)

        assertEquals(listOf("Fitness", "Quick"), names)
    }

    @Test
    fun `getOrCreate returns existing tag id when found`() = runTest {
        fakeTagDao.tags.add(TagEntity(id = 42, name = "Fitness", normalizedName = "fitness"))

        val id = repository.getOrCreate("FITNESS")

        assertEquals(42L, id)
        // No new tag created
        assertEquals(1, fakeTagDao.tags.size)
    }

    @Test
    fun `getOrCreate creates new tag when not found`() = runTest {
        val id = repository.getOrCreate("Newtag")

        assertTrue(id > 0)
        assertEquals(1, fakeTagDao.tags.size)
        assertEquals("Newtag", fakeTagDao.tags[0].name)
        assertEquals("newtag", fakeTagDao.tags[0].normalizedName)
    }

    @Test
    fun `getOrCreate trims name before lookup`() = runTest {
        fakeTagDao.tags.add(TagEntity(id = 10, name = "Fitness", normalizedName = "fitness"))

        val id = repository.getOrCreate("  fitness  ")

        assertEquals(10L, id)
    }

    @Test
    fun `observeAll returns flow of tags`() = runTest {
        fakeTagDao.tags.addAll(
            listOf(
                TagEntity(id = 1, name = "Alpha", normalizedName = "alpha"),
                TagEntity(id = 2, name = "Beta", normalizedName = "beta")
            )
        )
        fakeTagDao.emitTags()

        val result = repository.observeAll().first()

        assertEquals(2, result.size)
    }

    // --- Fake DAOs ---

    private class FakeTagDao : TagDao {
        val tags = mutableListOf<TagEntity>()
        val recipeTagMap = mutableMapOf<Long, List<TagEntity>>()
        private val flow = MutableStateFlow<List<TagEntity>>(emptyList())
        private var nextId = 100L

        fun emitTags() {
            flow.value = tags.sortedBy { it.name }
        }

        override suspend fun insert(tag: TagEntity): Long {
            val newTag = if (tag.id == 0L) tag.copy(id = nextId++) else tag
            tags.add(newTag)
            emitTags()
            return newTag.id
        }

        override fun getAll(): Flow<List<TagEntity>> {
            emitTags()
            return flow
        }

        override suspend fun getByNormalizedName(normalizedName: String): TagEntity? {
            return tags.find { it.normalizedName == normalizedName }
        }

        override suspend fun searchByName(query: String): List<TagEntity> {
            return tags.filter { it.name.contains(query, ignoreCase = true) }
                .sortedBy { it.name }
                .take(10)
        }

        override suspend fun delete(tagId: Long) {
            tags.removeAll { it.id == tagId }
            emitTags()
        }

        override suspend fun getTagsForRecipe(recipeId: Long): List<TagEntity> {
            return recipeTagMap[recipeId] ?: emptyList()
        }
    }

    private class FakeRecipeDaoForTag : RecipeDao {
        val deletedTagAssociations = mutableListOf<Long>()

        override suspend fun insertRecipe(entity: RecipeEntity): Long = entity.id
        override suspend fun updateRecipe(entity: RecipeEntity) {}
        override suspend fun deleteRecipe(recipeId: Long) {}
        override suspend fun getRecipeById(recipeId: Long): RecipeEntity? = null
        override fun observeAllRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
        override fun observeFavoriteRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
        override fun observeArchivedRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
        override suspend fun setArchived(recipeId: Long, archived: Boolean, updatedAt: Long) {}
        override suspend fun setFavorite(recipeId: Long, favorite: Boolean, updatedAt: Long) {}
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
        override suspend fun deleteRecipesForTag(tagId: Long) {
            deletedTagAssociations.add(tagId)
        }
        override suspend fun updateTitleImageRef(recipeId: Long, titleImageRef: String?, updatedAt: Long) {}
        override suspend fun insertRecipeWithCategories(recipe: RecipeEntity, categoryIds: List<Long>): Long = recipe.id
        override suspend fun insertRecipeWithTags(recipe: RecipeEntity, tagIds: List<Long>): Long = recipe.id
        override suspend fun replaceRecipeCategories(recipeId: Long, categoryIds: List<Long>) {}
        override suspend fun replaceRecipeTags(recipeId: Long, tagIds: List<Long>) {}
    }
}
