package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.data.local.dao.CategoryDao
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeCategoryEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeTagEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class CategoryRepositoryImplTest {

    private lateinit var fakeCategoryDao: FakeCategoryDao
    private lateinit var fakeRecipeDao: FakeRecipeDaoForCategory
    private lateinit var repository: CategoryRepositoryImpl

    @BeforeEach
    fun setUp() {
        fakeCategoryDao = FakeCategoryDao()
        fakeRecipeDao = FakeRecipeDaoForCategory()
        repository = CategoryRepositoryImpl(fakeCategoryDao, fakeRecipeDao)
    }

    @Test
    fun `create valid category succeeds`() = runTest {
        val result = repository.create("Fitness")

        assertTrue(result.isSuccess)
        val id = result.getOrThrow()
        assertTrue(id > 0)
        assertEquals(1, fakeCategoryDao.categories.size)
        assertEquals("Fitness", fakeCategoryDao.categories[0].name)
        assertEquals(false, fakeCategoryDao.categories[0].isPredefined)
    }

    @Test
    fun `create trims whitespace from name`() = runTest {
        val result = repository.create("  Fitness  ")

        assertTrue(result.isSuccess)
        assertEquals("Fitness", fakeCategoryDao.categories[0].name)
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
    }

    @Test
    fun `create rejects name exceeding 30 characters`() = runTest {
        val longName = "a".repeat(31)
        val result = repository.create(longName)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun `create accepts name of exactly 30 characters`() = runTest {
        val name = "a".repeat(30)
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
    fun `create rejects when max 50 custom categories reached`() = runTest {
        // Add 50 custom categories
        repeat(50) { i ->
            fakeCategoryDao.categories.add(
                CategoryEntity(id = (i + 1).toLong(), name = "Cat$i", isPredefined = false)
            )
        }

        val result = repository.create("OneMore")

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("50"))
    }

    @Test
    fun `delete custom category succeeds`() = runTest {
        fakeCategoryDao.categories.add(
            CategoryEntity(id = 1, name = "Custom", isPredefined = false)
        )

        val result = repository.delete(1L)

        assertTrue(result.isSuccess)
        assertTrue(fakeCategoryDao.categories.isEmpty())
    }

    @Test
    fun `delete removes category associations from recipes`() = runTest {
        fakeCategoryDao.categories.add(
            CategoryEntity(id = 5, name = "Custom", isPredefined = false)
        )

        repository.delete(5L)

        assertTrue(fakeRecipeDao.deletedCategoryAssociations.contains(5L))
    }

    @Test
    fun `delete rejects predefined category`() = runTest {
        fakeCategoryDao.categories.add(
            CategoryEntity(id = 1, name = "Frühstück", isPredefined = true)
        )

        val result = repository.delete(1L)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertTrue(result.exceptionOrNull()!!.message!!.contains("Predefined"))
    }

    @Test
    fun `delete rejects non-existing category`() = runTest {
        val result = repository.delete(999L)

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is NoSuchElementException)
    }

    @Test
    fun `getCategoriesForRecipe returns category names`() = runTest {
        fakeCategoryDao.recipeCategoryMap[1L] = listOf(
            CategoryEntity(id = 1, name = "Fitness", isPredefined = false),
            CategoryEntity(id = 2, name = "High Protein", isPredefined = true)
        )

        val names = repository.getCategoriesForRecipe(1L)

        assertEquals(listOf("Fitness", "High Protein"), names)
    }

    @Test
    fun `getPredefined returns predefined category names`() = runTest {
        fakeCategoryDao.categories.addAll(
            listOf(
                CategoryEntity(id = 1, name = "Frühstück", isPredefined = true),
                CategoryEntity(id = 2, name = "Mittagessen", isPredefined = true),
                CategoryEntity(id = 3, name = "Custom", isPredefined = false)
            )
        )

        val names = repository.getPredefined()

        assertEquals(listOf("Frühstück", "Mittagessen"), names)
    }

    @Test
    fun `observeAll returns flow of categories`() = runTest {
        fakeCategoryDao.categories.addAll(
            listOf(
                CategoryEntity(id = 1, name = "Alpha", isPredefined = true),
                CategoryEntity(id = 2, name = "Beta", isPredefined = false)
            )
        )
        fakeCategoryDao.emitCategories()

        val result = repository.observeAll().first()

        assertEquals(2, result.size)
    }

    // --- Fake DAOs ---

    private class FakeCategoryDao : CategoryDao {
        val categories = mutableListOf<CategoryEntity>()
        val recipeCategoryMap = mutableMapOf<Long, List<CategoryEntity>>()
        private val flow = MutableStateFlow<List<CategoryEntity>>(emptyList())
        private var nextId = 100L

        fun emitCategories() {
            flow.value = categories.sortedBy { it.name }
        }

        override suspend fun insert(category: CategoryEntity): Long {
            val newCategory = if (category.id == 0L) category.copy(id = nextId++) else category
            categories.add(newCategory)
            emitCategories()
            return newCategory.id
        }

        override fun getAll(): Flow<List<CategoryEntity>> {
            emitCategories()
            return flow
        }

        override suspend fun getById(categoryId: Long): CategoryEntity? {
            return categories.find { it.id == categoryId }
        }

        override suspend fun getByName(name: String): CategoryEntity? {
            return categories.find { it.name.equals(name, ignoreCase = true) }
        }

        override suspend fun getPredefined(): List<CategoryEntity> {
            return categories.filter { it.isPredefined }.sortedBy { it.name }
        }

        override suspend fun getCustomCount(): Int {
            return categories.count { !it.isPredefined }
        }

        override suspend fun delete(categoryId: Long) {
            categories.removeAll { it.id == categoryId }
            emitCategories()
        }

        override suspend fun getCategoriesForRecipe(recipeId: Long): List<CategoryEntity> {
            return recipeCategoryMap[recipeId] ?: emptyList()
        }
    }

    private class FakeRecipeDaoForCategory : RecipeDao {
        val deletedCategoryAssociations = mutableListOf<Long>()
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
        override suspend fun deleteRecipesForCategory(categoryId: Long) {
            deletedCategoryAssociations.add(categoryId)
        }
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
