package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.data.local.dao.NoteDao
import javax.inject.Inject

/**
 * Use case for editing an existing note's content.
 * Validates content (non-blank, max 5000 chars) and persists the update.
 */
class EditNoteUseCase @Inject constructor(
    private val noteDao: NoteDao
) {
    suspend operator fun invoke(noteId: Long, content: String): Result<Unit> {
        val trimmedContent = content.trim()

        if (trimmedContent.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Note content is required")
            )
        }

        if (content.length > 5000) {
            return Result.failure(
                IllegalArgumentException("Note must not exceed 5000 characters")
            )
        }

        val existingNote = noteDao.getById(noteId)
            ?: return Result.failure(
                IllegalArgumentException("Note not found")
            )

        val updatedNote = existingNote.copy(content = content)
        noteDao.update(updatedNote)
        return Result.success(Unit)
    }
}
