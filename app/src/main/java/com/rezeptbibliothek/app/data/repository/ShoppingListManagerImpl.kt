package com.rezeptbibliothek.app.data.repository

import androidx.room.withTransaction
import com.rezeptbibliothek.app.data.local.AppDatabase
import com.rezeptbibliothek.app.data.local.dao.IngredientDao
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.ShoppingItemDao
import com.rezeptbibliothek.app.data.local.entity.ShoppingItemEntity
import com.rezeptbibliothek.app.data.mapper.toDomain
import com.rezeptbibliothek.app.domain.ShoppingListManager
import com.rezeptbibliothek.app.domain.model.ShoppingItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Implementation of [ShoppingListManager] that manages the shopping list
 * with ingredient merging, portion scaling, and purchased-item ordering.
 *
 * Merge logic: ingredients sharing the same name AND same unit are combined
 * by summing their amounts. Ingredients with the same name but different units
 * remain as separate entries.
 */
class ShoppingListManagerImpl @Inject constructor(
    private val database: AppDatabase,
    private val shoppingItemDao: ShoppingItemDao,
    private val recipeDao: RecipeDao,
    private val ingredientDao: IngredientDao
) : ShoppingListManager {

    /**
     * Observes the shopping list. Items are ordered: unpurchased first, then purchased.
     * Within each group, items are ordered alphabetically by ingredient name.
     */
    override fun observeShoppingList(): Flow<List<ShoppingItem>> {
        return shoppingItemDao.getAll().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    /**
     * Adds all ingredients from a recipe to the shopping list, scaling amounts
     * based on the requested portion count relative to the recipe's original servings.
     *
     * Runs in a single database transaction to prevent race conditions where
     * concurrent calls could insert duplicate entries for the same ingredient.
     *
     * For each ingredient:
     * 1. Calculates scaled amount: ingredient.amount * portionCount / recipe.servings
     * 2. Checks if an existing shopping item has the same name AND same unit
     * 3. If match found: sums the amounts (existing + scaled)
     * 4. If no match: inserts a new shopping item
     *
     * Ingredients with null amounts are treated as having amount 0.0.
     */
    override suspend fun addRecipeIngredients(recipeId: Long, portionCount: Int) {
        val recipe = recipeDao.getRecipeById(recipeId) ?: return
        val ingredients = ingredientDao.getByRecipeId(recipeId)

        val originalServings = recipe.servings.coerceAtLeast(1)

        database.withTransaction {
            for (ingredient in ingredients) {
                val originalAmount = ingredient.amount ?: 0.0
                val scaledAmount = originalAmount * portionCount / originalServings

                val existingItem = shoppingItemDao.getByNameAndUnit(
                    name = ingredient.name,
                    unit = ingredient.unit
                )

                if (existingItem != null) {
                    // Merge: sum amounts for same name + same unit
                    val newAmount = existingItem.amount + scaledAmount
                    shoppingItemDao.updateAmount(existingItem.id, newAmount)
                } else {
                    // Insert new entry
                    shoppingItemDao.insert(
                        ShoppingItemEntity(
                            ingredientName = ingredient.name,
                            amount = scaledAmount,
                            unit = ingredient.unit,
                            isPurchased = false,
                            sourceRecipeId = recipeId
                        )
                    )
                }
            }
        }
    }

    /**
     * Removes a single item from the shopping list by its ID.
     */
    override suspend fun removeItem(itemId: Long) {
        shoppingItemDao.delete(itemId)
    }

    /**
     * Marks a shopping item as purchased or unpurchased.
     * Purchased items are displayed after unpurchased items (ordering handled by DAO query).
     */
    override suspend fun markPurchased(itemId: Long, purchased: Boolean) {
        shoppingItemDao.markPurchased(itemId, purchased)
    }

    /**
     * Clears all items from the shopping list.
     */
    override suspend fun clearList() {
        shoppingItemDao.clearAll()
    }
}
