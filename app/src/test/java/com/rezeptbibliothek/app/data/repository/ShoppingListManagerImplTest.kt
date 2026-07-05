package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.data.local.dao.IngredientDao
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.ShoppingItemDao
import com.rezeptbibliothek.app.data.local.entity.IngredientEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeCategoryEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeTagEntity
import com.rezeptbibliothek.app.data.local.entity.ShoppingItemEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ShoppingListManagerImplTest {

    private lateinit var fakeShoppingItemDao: FakeShoppingItemDao
    private lateinit var fakeRecipeDao: FakeRecipeDao
    private lateinit var fakeIngredientDao: FakeIngredientDao
    private lateinit var manager: ShoppingListManagerImpl

    @BeforeEach
    fun setUp() {
        fakeShoppingItemDao = FakeShoppingItemDao()
        fakeRecipeDao = FakeRecipeDao()
        fakeIngredientDao = FakeIngredientDao()
        manager = ShoppingListManagerImpl(fakeShoppingItemDao, fakeRecipeDao, fakeIngredientDao)
    }

    @Test
    fun `observeShoppingList returns mapped domain items ordered unpurchased first`() = runTest {
        fakeShoppingItemDao.items.add(
            ShoppingItemEntity(id = 1, ingredientName = "Mehl", amount = 500.0, unit = "g", isPurchased = true, sourceRecipeId = 1L)
        )
        fakeShoppingItemDao.items.add(
            ShoppingItemEntity(id = 2, ingredientName = "Zucker", amount = 200.0, unit = "g", isPurchased = false, sourceRecipeId = 1L)
        )
        fakeShoppingItemDao.emitItems()

        val result = manager.observeShoppingList().first()

        assertEquals(2, result.size)
        // DAO orders: isPurchased ASC => unpurchased (false=0) first
        assertEquals("Zucker", result[0].ingredientName)
        assertEquals("Mehl", result[1].ingredientName)
    }

    @Test
    fun `addRecipeIngredients scales amounts correctly`() = runTest {
        val recipe = createRecipe(id = 1L, servings = 4)
        fakeRecipeDao.recipes[1L] = recipe
        fakeIngredientDao.ingredientsByRecipe[1L] = listOf(
            IngredientEntity(id = 1, recipeId = 1L, name = "Mehl", amount = 200.0, unit = "g", sortOrder = 0),
            IngredientEntity(id = 2, recipeId = 1L, name = "Milch", amount = 0.5, unit = "l", sortOrder = 1)
        )

        manager.addRecipeIngredients(recipeId = 1L, portionCount = 2)

        val items = fakeShoppingItemDao.items
        assertEquals(2, items.size)
        // Mehl: 200.0 * 2 / 4 = 100.0
        val mehl = items.find { it.ingredientName == "Mehl" }!!
        assertEquals(100.0, mehl.amount)
        assertEquals("g", mehl.unit)
        // Milch: 0.5 * 2 / 4 = 0.25
        val milch = items.find { it.ingredientName == "Milch" }!!
        assertEquals(0.25, milch.amount)
        assertEquals("l", milch.unit)
    }

    @Test
    fun `addRecipeIngredients merges same name and same unit`() = runTest {
        // Pre-existing item
        fakeShoppingItemDao.items.add(
            ShoppingItemEntity(id = 1, ingredientName = "Mehl", amount = 100.0, unit = "g", isPurchased = false, sourceRecipeId = 1L)
        )
        val recipe = createRecipe(id = 2L, servings = 2)
        fakeRecipeDao.recipes[2L] = recipe
        fakeIngredientDao.ingredientsByRecipe[2L] = listOf(
            IngredientEntity(id = 3, recipeId = 2L, name = "Mehl", amount = 200.0, unit = "g", sortOrder = 0)
        )

        manager.addRecipeIngredients(recipeId = 2L, portionCount = 2)

        // Mehl scaled: 200.0 * 2 / 2 = 200.0, merged: 100.0 + 200.0 = 300.0
        val mehlItems = fakeShoppingItemDao.items.filter { it.ingredientName == "Mehl" }
        assertEquals(1, mehlItems.size)
        assertEquals(300.0, mehlItems[0].amount)
    }

    @Test
    fun `addRecipeIngredients keeps separate entries for same name but different unit`() = runTest {
        // Pre-existing Milch in "l"
        fakeShoppingItemDao.items.add(
            ShoppingItemEntity(id = 1, ingredientName = "Milch", amount = 1.0, unit = "l", isPurchased = false, sourceRecipeId = 1L)
        )
        val recipe = createRecipe(id = 2L, servings = 1)
        fakeRecipeDao.recipes[2L] = recipe
        fakeIngredientDao.ingredientsByRecipe[2L] = listOf(
            // Same name "Milch" but unit is "ml" (different)
            IngredientEntity(id = 3, recipeId = 2L, name = "Milch", amount = 250.0, unit = "ml", sortOrder = 0)
        )

        manager.addRecipeIngredients(recipeId = 2L, portionCount = 1)

        val milchItems = fakeShoppingItemDao.items.filter { it.ingredientName == "Milch" }
        assertEquals(2, milchItems.size)
        assertTrue(milchItems.any { it.unit == "l" && it.amount == 1.0 })
        assertTrue(milchItems.any { it.unit == "ml" && it.amount == 250.0 })
    }

    @Test
    fun `addRecipeIngredients handles null amount as 0`() = runTest {
        val recipe = createRecipe(id = 1L, servings = 2)
        fakeRecipeDao.recipes[1L] = recipe
        fakeIngredientDao.ingredientsByRecipe[1L] = listOf(
            IngredientEntity(id = 1, recipeId = 1L, name = "Salz", amount = null, unit = "Prise", sortOrder = 0)
        )

        manager.addRecipeIngredients(recipeId = 1L, portionCount = 4)

        val items = fakeShoppingItemDao.items
        assertEquals(1, items.size)
        // null amount treated as 0.0: 0.0 * 4 / 2 = 0.0
        assertEquals(0.0, items[0].amount)
        assertEquals("Salz", items[0].ingredientName)
    }

    @Test
    fun `addRecipeIngredients does nothing when recipe not found`() = runTest {
        manager.addRecipeIngredients(recipeId = 999L, portionCount = 2)
        assertTrue(fakeShoppingItemDao.items.isEmpty())
    }

    @Test
    fun `addRecipeIngredients handles recipe with servings of 0 by coercing to 1`() = runTest {
        val recipe = createRecipe(id = 1L, servings = 0)
        fakeRecipeDao.recipes[1L] = recipe
        fakeIngredientDao.ingredientsByRecipe[1L] = listOf(
            IngredientEntity(id = 1, recipeId = 1L, name = "Butter", amount = 100.0, unit = "g", sortOrder = 0)
        )

        manager.addRecipeIngredients(recipeId = 1L, portionCount = 3)

        val items = fakeShoppingItemDao.items
        assertEquals(1, items.size)
        // 100.0 * 3 / 1 = 300.0
        assertEquals(300.0, items[0].amount)
    }

    @Test
    fun `removeItem delegates to DAO`() = runTest {
        fakeShoppingItemDao.items.add(
            ShoppingItemEntity(id = 5, ingredientName = "Eier", amount = 6.0, unit = null, isPurchased = false, sourceRecipeId = 1L)
        )

        manager.removeItem(5L)

        assertTrue(fakeShoppingItemDao.items.none { it.id == 5L })
    }

    @Test
    fun `markPurchased delegates to DAO`() = runTest {
        fakeShoppingItemDao.items.add(
            ShoppingItemEntity(id = 3, ingredientName = "Butter", amount = 250.0, unit = "g", isPurchased = false, sourceRecipeId = 1L)
        )

        manager.markPurchased(3L, true)

        assertEquals(true, fakeShoppingItemDao.items.find { it.id == 3L }?.isPurchased)
    }

    @Test
    fun `clearList removes all items`() = runTest {
        fakeShoppingItemDao.items.add(
            ShoppingItemEntity(id = 1, ingredientName = "A", amount = 1.0, unit = "g", isPurchased = false, sourceRecipeId = 1L)
        )
        fakeShoppingItemDao.items.add(
            ShoppingItemEntity(id = 2, ingredientName = "B", amount = 2.0, unit = "g", isPurchased = true, sourceRecipeId = 1L)
        )

        manager.clearList()

        assertTrue(fakeShoppingItemDao.items.isEmpty())
    }

    @Test
    fun `addRecipeIngredients with portionCount equal to servings adds exact amounts`() = runTest {
        val recipe = createRecipe(id = 1L, servings = 4)
        fakeRecipeDao.recipes[1L] = recipe
        fakeIngredientDao.ingredientsByRecipe[1L] = listOf(
            IngredientEntity(id = 1, recipeId = 1L, name = "Mehl", amount = 200.0, unit = "g", sortOrder = 0)
        )

        manager.addRecipeIngredients(recipeId = 1L, portionCount = 4)

        assertEquals(200.0, fakeShoppingItemDao.items[0].amount)
    }

    @Test
    fun `addRecipeIngredients case-insensitive name matching for merge`() = runTest {
        // Pre-existing item with uppercase
        fakeShoppingItemDao.items.add(
            ShoppingItemEntity(id = 1, ingredientName = "MEHL", amount = 100.0, unit = "g", isPurchased = false, sourceRecipeId = 1L)
        )
        val recipe = createRecipe(id = 2L, servings = 1)
        fakeRecipeDao.recipes[2L] = recipe
        fakeIngredientDao.ingredientsByRecipe[2L] = listOf(
            // Lowercase "mehl" should merge with "MEHL" (case-insensitive DAO query)
            IngredientEntity(id = 3, recipeId = 2L, name = "mehl", amount = 50.0, unit = "g", sortOrder = 0)
        )

        manager.addRecipeIngredients(recipeId = 2L, portionCount = 1)

        val mehlItems = fakeShoppingItemDao.items.filter { it.ingredientName.lowercase() == "mehl" }
        assertEquals(1, mehlItems.size)
        assertEquals(150.0, mehlItems[0].amount)
    }

    // --- Helper method and fakes ---

    private fun createRecipe(id: Long, servings: Int): RecipeEntity {
        return RecipeEntity(
            id = id,
            title = "Test Recipe",
            description = null,
            servings = servings,
            prepTimeMinutes = null,
            cookTimeMinutes = null,
            difficulty = null,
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

    // --- Fake DAOs ---

    private class FakeShoppingItemDao : ShoppingItemDao {
        val items = mutableListOf<ShoppingItemEntity>()
        private val flow = MutableStateFlow<List<ShoppingItemEntity>>(emptyList())
        private var nextId = 100L

        fun emitItems() {
            flow.value = items.sortedWith(compareBy({ it.isPurchased }, { it.ingredientName }))
        }

        override suspend fun insert(item: ShoppingItemEntity): Long {
            val newItem = if (item.id == 0L) item.copy(id = nextId++) else item
            items.add(newItem)
            emitItems()
            return newItem.id
        }

        override suspend fun insertAll(items: List<ShoppingItemEntity>) {
            items.forEach { insert(it) }
        }

        override fun getAll(): Flow<List<ShoppingItemEntity>> {
            emitItems()
            return flow
        }

        override suspend fun getByNameAndUnit(name: String, unit: String?): ShoppingItemEntity? {
            return items.find { 
                it.ingredientName.equals(name, ignoreCase = true) && it.unit == unit 
            }
        }

        override suspend fun updateAmount(itemId: Long, newAmount: Double) {
            val index = items.indexOfFirst { it.id == itemId }
            if (index >= 0) {
                items[index] = items[index].copy(amount = newAmount)
            }
            emitItems()
        }

        override suspend fun delete(itemId: Long) {
            items.removeAll { it.id == itemId }
            emitItems()
        }

        override suspend fun clearAll() {
            items.clear()
            emitItems()
        }

        override suspend fun markPurchased(itemId: Long, purchased: Boolean) {
            val index = items.indexOfFirst { it.id == itemId }
            if (index >= 0) {
                items[index] = items[index].copy(isPurchased = purchased)
            }
            emitItems()
        }
    }

    private class FakeRecipeDao : RecipeDao {
        val recipes = mutableMapOf<Long, RecipeEntity>()

        override suspend fun insertRecipe(entity: RecipeEntity): Long {
            recipes[entity.id] = entity
            return entity.id
        }

        override suspend fun updateRecipe(entity: RecipeEntity) {
            recipes[entity.id] = entity
        }

        override suspend fun deleteRecipe(recipeId: Long) {
            recipes.remove(recipeId)
        }

        override suspend fun getRecipeById(recipeId: Long): RecipeEntity? = recipes[recipeId]

        override fun observeAllRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
        override fun observeFavoriteRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
        override fun observeArchivedRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())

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

    private class FakeIngredientDao : IngredientDao {
        val ingredientsByRecipe = mutableMapOf<Long, List<IngredientEntity>>()

        override suspend fun insertAll(ingredients: List<IngredientEntity>) {
            ingredients.groupBy { it.recipeId }.forEach { (recipeId, list) ->
                ingredientsByRecipe[recipeId] = (ingredientsByRecipe[recipeId] ?: emptyList()) + list
            }
        }

        override suspend fun getByRecipeId(recipeId: Long): List<IngredientEntity> {
            return ingredientsByRecipe[recipeId] ?: emptyList()
        }

        override suspend fun deleteByRecipeId(recipeId: Long) {
            ingredientsByRecipe.remove(recipeId)
        }
    }
}
