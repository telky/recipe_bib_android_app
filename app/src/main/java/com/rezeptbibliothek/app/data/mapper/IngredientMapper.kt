package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.IngredientEntity
import com.rezeptbibliothek.app.domain.model.Ingredient

/**
 * Extension functions for bidirectional mapping between IngredientEntity and domain Ingredient.
 */

/**
 * Maps an [IngredientEntity] to the domain [Ingredient] model.
 */
fun IngredientEntity.toDomain(): Ingredient = Ingredient(
    name = name,
    amount = amount,
    unit = unit
)

/**
 * Maps a domain [Ingredient] to an [IngredientEntity] for database storage.
 *
 * @param recipeId The ID of the recipe this ingredient belongs to.
 * @param sortOrder The display order of this ingredient within its recipe.
 */
fun Ingredient.toEntity(recipeId: Long, sortOrder: Int): IngredientEntity = IngredientEntity(
    id = 0,
    recipeId = recipeId,
    name = name,
    amount = amount,
    unit = unit,
    sortOrder = sortOrder
)
