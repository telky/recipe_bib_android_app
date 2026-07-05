package com.rezeptbibliothek.app.domain.model

/**
 * Domain model representing an item on the shopping list.
 */
data class ShoppingItem(
    val id: Long = 0,
    val ingredientName: String,
    val amount: Double,
    val unit: String?,
    val isPurchased: Boolean = false,
    val sourceRecipeId: Long?
)
