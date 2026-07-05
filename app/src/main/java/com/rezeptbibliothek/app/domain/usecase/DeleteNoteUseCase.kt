package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.data.local.dao.NoteDao
import javax.inject.Inject

/**
 * Use case for deleting a note from a recipe.
 */
class DeleteNoteUseCase @Inject constructor(
    private val noteDao: NoteDao
) {
    suspend operator fun invoke(noteId: Long): Result<Unit> {
        noteDao.delete(noteId)
        return Result.success(Unit)
    }
}
