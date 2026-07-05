package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CategoryMapperTest {

    @Test
    fun `toName returns the category name`() {
        val entity = CategoryEntity(id = 1L, name = "Frühstück", isPredefined = true)
        assertEquals("Frühstück", entity.toName())
    }

    @Test
    fun `toName returns custom category name`() {
        val entity = CategoryEntity(id = 10L, name = "Meal Prep Sonntag", isPredefined = false)
        assertEquals("Meal Prep Sonntag", entity.toName())
    }
}
