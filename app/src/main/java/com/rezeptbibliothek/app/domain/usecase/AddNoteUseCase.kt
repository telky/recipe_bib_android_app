package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.data.local.dao.NoteDao
import com.rezeptbibliothek.app.data.local.entity.NoteEntity
import javax.inject.Inject

/**
 * Use case for adding a personal note to a recipe.
 * Validates content (non-blank, max 5000 chars) and enforces
 * a maximum of 50 notes per recipe.
 */
class AddNoteUseCase @Inject constructor(
    private val noteDao: NoteDao
) {
    suspend operator fun invoke(recipeId: Long, content: String): Result<Long> {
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

        val currentCount = noteDao.getCountByRecipeId(recipeId)
        if (currentCount >= 50) {
            return Result.failure(
                IllegalArgumentException("Maximum of 50 notes per recipe reached")
            )
        }

        val entity = NoteEntity(
            recipeId = recipeId,
            content = content,
            createdAt = System.currentTimeMillis()
        )
        val noteId = noteDao.insert(entity)
        return Result.success(noteId)
    }
}
