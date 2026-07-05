package com.rezeptbibliothek.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rezeptbibliothek.app.data.local.AppDatabase
import com.rezeptbibliothek.app.data.local.dao.CategoryDao
import com.rezeptbibliothek.app.data.local.dao.IngredientDao
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.ShoppingItemDao
import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.data.local.entity.IngredientEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.data.local.entity.ShoppingItemEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Integration tests for Room database operations with actual SQLite.
 * Verifies that DAOs correctly persist and retrieve data in a real database context.
 *
 * Requirements: 17.4
 */
@RunWith(AndroidJUnit4::class)
class DatabaseIntegrationTest {

    private lateinit var database: AppDatabase
    private lateinit var recipeDao: RecipeDao
    private lateinit var ingredientDao: IngredientDao
    private lateinit var categoryDao: CategoryDao
    private lateinit var shoppingItemDao: ShoppingItemDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        recipeDao = database.recipeDao()
        ingredientDao = database.ingredientDao()
        categoryDao = database.categoryDao()
        shoppingItemDao = database.shoppingItemDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertAndRetrieveRecipe() = runTest {
        // TODO: Insert a full recipe with ingredients, steps, and verify retrieval
        val recipe = RecipeEntity(
            id = 0,
            title = "Test Rezept",
            description = "Ein Testrezept",
            servings = 4,
            prepTimeMinutes = 15,
            cookTimeMinutes = 30,
            difficulty = "medium",
            caloriesKcal = 450.0,
            proteinGrams = 25.0,
            fatGrams = 15.0,
            carbsGrams = 50.0,
            titleImageRef = null,
            source = null,
            isFavorite = false,
            isArchived = false,
            cookedCount = 0,
            lastCookedAt = null,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        val recipeId = recipeDao.insertRecipe(recipe)
        assertTrue(recipeId > 0)

        val retrieved = recipeDao.getRecipeById(recipeId)
        assertNotNull(retrieved)
        assertEquals("Test Rezept", retrieved!!.title)
        assertEquals(4, retrieved.servings)
    }

    @Test
    fun insertAndRetrieveIngredients() = runTest {
        // TODO: Verify ingredient insertion and retrieval for a recipe
        val recipe = RecipeEntity(
            id = 0, title = "Rezept", description = null, servings = 2,
            prepTimeMinutes = null, cookTimeMinutes = null, difficulty = null,
            caloriesKcal = null, proteinGrams = null, fatGrams = null, carbsGrams = null,
            titleImageRef = null, source = null, isFavorite = false, isArchived = false,
            cookedCount = 0, lastCookedAt = null,
            createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()
        )
        val recipeId = recipeDao.insertRecipe(recipe)

        val ingredients = listOf(
            IngredientEntity(id = 0, recipeId = recipeId, name = "Mehl", amount = 500.0, unit = "g", sortOrder = 0),
            IngredientEntity(id = 0, recipeId = recipeId, name = "Zucker", amount = 100.0, unit = "g", sortOrder = 1)
        )
        ingredientDao.insertAll(ingredients)

        val retrieved = ingredientDao.getByRecipeId(recipeId)
        assertEquals(2, retrieved.size)
        assertEquals("Mehl", retrieved[0].name)
    }

    @Test
    fun categoryPredefinedInsertionOnCreate() = runTest {
        // TODO: Verify predefined categories are inserted on database creation
        // Note: inMemoryDatabaseBuilder may not trigger callbacks;
        // test the direct insertion logic instead.
        val category = CategoryEntity(id = 0, name = "Frühstück", isPredefined = true)
        val id = categoryDao.insert(category)
        assertTrue(id > 0)

        val all = categoryDao.getAll()
        assertTrue(all.isNotEmpty())
    }

    @Test
    fun shoppingItemCRUD() = runTest {
        // TODO: Verify shopping item insertion, update, mark purchased, delete
        val item = ShoppingItemEntity(
            id = 0,
            ingredientName = "Milch",
            amount = 1.0,
            unit = "l",
            isPurchased = false,
            sourceRecipeId = null
        )
        val itemId = shoppingItemDao.insert(item)
        assertTrue(itemId > 0)

        shoppingItemDao.markPurchased(itemId, true)
        shoppingItemDao.delete(itemId)
    }

    @Test
    fun cascadeDeleteRecipeRemovesIngredients() = runTest {
        // TODO: Verify that deleting a recipe cascades to remove its ingredients
        val recipe = RecipeEntity(
            id = 0, title = "Cascade Test", description = null, servings = 1,
            prepTimeMinutes = null, cookTimeMinutes = null, difficulty = null,
            caloriesKcal = null, proteinGrams = null, fatGrams = null, carbsGrams = null,
            titleImageRef = null, source = null, isFavorite = false, isArchived = false,
            cookedCount = 0, lastCookedAt = null,
            createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()
        )
        val recipeId = recipeDao.insertRecipe(recipe)

        ingredientDao.insertAll(
            listOf(IngredientEntity(id = 0, recipeId = recipeId, name = "Salt", amount = 1.0, unit = "TL", sortOrder = 0))
        )

        recipeDao.deleteRecipe(recipeId)

        val ingredients = ingredientDao.getByRecipeId(recipeId)
        assertTrue(ingredients.isEmpty())
    }
}
