package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.NoteEntity
import com.rezeptbibliothek.app.domain.model.Note
import java.time.Instant

/**
 * Extension functions for bidirectional mapping between NoteEntity and domain Note.
 */

/**
 * Maps a [NoteEntity] to the domain [Note] model.
 * Converts the epoch millis timestamp to an [Instant].
 */
fun NoteEntity.toDomain(): Note = Note(
    id = id,
    content = content,
    createdAt = Instant.ofEpochMilli(createdAt)
)

/**
 * Maps a domain [Note] to a [NoteEntity] for database storage.
 * Converts the [Instant] timestamp to epoch millis.
 *
 * @param recipeId The ID of the recipe this note belongs to.
 */
fun Note.toEntity(recipeId: Long): NoteEntity = NoteEntity(
    id = id,
    recipeId = recipeId,
    content = content,
    createdAt = createdAt.toEpochMilli()
)
