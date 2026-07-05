package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.TagEntity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class TagMapperTest {

    @Test
    fun `toName returns the tag name`() {
        val entity = TagEntity(id = 1L, name = "Fitness", normalizedName = "fitness")
        assertEquals("Fitness", entity.toName())
    }

    @Test
    fun `toName preserves original casing`() {
        val entity = TagEntity(id = 2L, name = "High Protein", normalizedName = "high protein")
        assertEquals("High Protein", entity.toName())
    }
}
