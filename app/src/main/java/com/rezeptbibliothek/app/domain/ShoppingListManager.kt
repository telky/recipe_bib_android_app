package com.rezeptbibliothek.app.domain

import com.rezeptbibliothek.app.domain.model.ShoppingItem
import kotlinx.coroutines.flow.Flow

/**
 * Interface for managing the shopping list.
 * Handles adding recipe ingredients (with portion scaling),
 * merging same-name/same-unit entries, marking purchased, and clearing.
 */
interface ShoppingListManager {
    fun observeShoppingList(): Flow<List<ShoppingItem>>
    suspend fun addRecipeIngredients(recipeId: Long, portionCount: Int)
    suspend fun removeItem(itemId: Long)
    suspend fun markPurchased(itemId: Long, purchased: Boolean)
    suspend fun clearList()
}
