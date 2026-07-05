package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.ShoppingItemEntity
import com.rezeptbibliothek.app.domain.model.ShoppingItem

/**
 * Extension functions for bidirectional mapping between ShoppingItemEntity and domain ShoppingItem.
 */

/**
 * Maps a [ShoppingItemEntity] to the domain [ShoppingItem] model.
 */
fun ShoppingItemEntity.toDomain(): ShoppingItem = ShoppingItem(
    id = id,
    ingredientName = ingredientName,
    amount = amount,
    unit = unit,
    isPurchased = isPurchased,
    sourceRecipeId = sourceRecipeId
)

/**
 * Maps a domain [ShoppingItem] to a [ShoppingItemEntity] for database storage.
 */
fun ShoppingItem.toEntity(): ShoppingItemEntity = ShoppingItemEntity(
    id = id,
    ingredientName = ingredientName,
    amount = amount,
    unit = unit,
    isPurchased = isPurchased,
    sourceRecipeId = sourceRecipeId
)
