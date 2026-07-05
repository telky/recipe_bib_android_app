package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.ShoppingItemEntity
import com.rezeptbibliothek.app.domain.model.ShoppingItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ShoppingItemMapperTest {

    @Test
    fun `toDomain maps all fields`() {
        val entity = ShoppingItemEntity(
            id = 1L,
            ingredientName = "Milch",
            amount = 1.0,
            unit = "l",
            isPurchased = false,
            sourceRecipeId = 5L
        )

        val item = entity.toDomain()

        assertEquals(1L, item.id)
        assertEquals("Milch", item.ingredientName)
        assertEquals(1.0, item.amount)
        assertEquals("l", item.unit)
        assertEquals(false, item.isPurchased)
        assertEquals(5L, item.sourceRecipeId)
    }

    @Test
    fun `toDomain handles null unit and sourceRecipeId`() {
        val entity = ShoppingItemEntity(
            id = 2L,
            ingredientName = "Eier",
            amount = 6.0,
            unit = null,
            isPurchased = true,
            sourceRecipeId = null
        )

        val item = entity.toDomain()

        assertNull(item.unit)
        assertNull(item.sourceRecipeId)
        assertEquals(true, item.isPurchased)
    }

    @Test
    fun `toEntity maps all fields`() {
        val item = ShoppingItem(
            id = 3L,
            ingredientName = "Butter",
            amount = 250.0,
            unit = "g",
            isPurchased = false,
            sourceRecipeId = 10L
        )

        val entity = item.toEntity()

        assertEquals(3L, entity.id)
        assertEquals("Butter", entity.ingredientName)
        assertEquals(250.0, entity.amount)
        assertEquals("g", entity.unit)
        assertEquals(false, entity.isPurchased)
        assertEquals(10L, entity.sourceRecipeId)
    }

    @Test
    fun `round-trip preserves all fields`() {
        val original = ShoppingItem(
            id = 7L,
            ingredientName = "Olivenöl",
            amount = 0.5,
            unit = "l",
            isPurchased = true,
            sourceRecipeId = 2L
        )

        val restored = original.toEntity().toDomain()

        assertEquals(original, restored)
    }
}
