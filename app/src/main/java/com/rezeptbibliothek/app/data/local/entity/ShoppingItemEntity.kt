package com.rezeptbibliothek.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity representing an item on the shopping list.
 */
@Entity(tableName = "shopping_item")
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ingredientName: String,
    val amount: Double,
    val unit: String?,
    val isPurchased: Boolean = false,
    val sourceRecipeId: Long?
)
