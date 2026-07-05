package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.NoteEntity
import com.rezeptbibliothek.app.domain.model.Note
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class NoteMapperTest {

    @Test
    fun `toDomain converts epoch millis to Instant`() {
        val epochMillis = 1705312200000L
        val entity = NoteEntity(
            id = 1L,
            recipeId = 10L,
            content = "Schmeckt gut!",
            createdAt = epochMillis
        )

        val note = entity.toDomain()

        assertEquals(1L, note.id)
        assertEquals("Schmeckt gut!", note.content)
        assertEquals(Instant.ofEpochMilli(epochMillis), note.createdAt)
    }

    @Test
    fun `toEntity converts Instant to epoch millis`() {
        val instant = Instant.parse("2024-01-15T10:30:00Z")
        val note = Note(
            id = 3L,
            content = "Nächstes Mal mehr Salz",
            createdAt = instant
        )

        val entity = note.toEntity(recipeId = 7L)

        assertEquals(3L, entity.id)
        assertEquals(7L, entity.recipeId)
        assertEquals("Nächstes Mal mehr Salz", entity.content)
        assertEquals(instant.toEpochMilli(), entity.createdAt)
    }

    @Test
    fun `round-trip preserves all fields`() {
        val instant = Instant.parse("2024-06-20T14:30:45.123Z")
        val originalNote = Note(id = 5L, content = "Test note", createdAt = instant)

        val entity = originalNote.toEntity(recipeId = 1L)
        val restoredNote = entity.toDomain()

        assertEquals(originalNote.id, restoredNote.id)
        assertEquals(originalNote.content, restoredNote.content)
        assertEquals(originalNote.createdAt, restoredNote.createdAt)
    }
}
