package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.IngredientEntity
import com.rezeptbibliothek.app.domain.model.Ingredient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class IngredientMapperTest {

    @Test
    fun `toDomain maps all fields`() {
        val entity = IngredientEntity(
            id = 1L,
            recipeId = 10L,
            name = "Mehl",
            amount = 500.0,
            unit = "g",
            sortOrder = 0
        )

        val ingredient = entity.toDomain()

        assertEquals("Mehl", ingredient.name)
        assertEquals(500.0, ingredient.amount)
        assertEquals("g", ingredient.unit)
    }

    @Test
    fun `toDomain handles null amount and unit`() {
        val entity = IngredientEntity(
            id = 1L,
            recipeId = 10L,
            name = "Salz",
            amount = null,
            unit = null,
            sortOrder = 0
        )

        val ingredient = entity.toDomain()

        assertEquals("Salz", ingredient.name)
        assertNull(ingredient.amount)
        assertNull(ingredient.unit)
    }

    @Test
    fun `toEntity maps all fields with recipeId and sortOrder`() {
        val ingredient = Ingredient(
            name = "Zucker",
            amount = 200.0,
            unit = "g"
        )

        val entity = ingredient.toEntity(recipeId = 5L, sortOrder = 2)

        assertEquals(0L, entity.id) // auto-generate
        assertEquals(5L, entity.recipeId)
        assertEquals("Zucker", entity.name)
        assertEquals(200.0, entity.amount)
        assertEquals("g", entity.unit)
        assertEquals(2, entity.sortOrder)
    }

    @Test
    fun `toEntity maps null amount and unit`() {
        val ingredient = Ingredient(
            name = "Prise Salz",
            amount = null,
            unit = null
        )

        val entity = ingredient.toEntity(recipeId = 1L, sortOrder = 0)

        assertNull(entity.amount)
        assertNull(entity.unit)
    }
}
