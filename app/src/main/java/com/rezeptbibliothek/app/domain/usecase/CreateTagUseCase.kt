package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.TagRepository
import javax.inject.Inject

/**
 * Use case for creating a tag with business rule validation.
 *
 * Business rules:
 * - Name must be 1-50 characters (trimmed, no whitespace-only)
 * - Case-insensitive uniqueness via normalizedName (trimmed + lowercase)
 * - If a tag with the same normalizedName already exists, return the existing tag's ID (no duplicate)
 */
class CreateTagUseCase @Inject constructor(
    private val tagRepository: TagRepository
) {
    /**
     * Creates a tag or returns the existing tag ID if a case-insensitive match exists.
     *
     * @param name The tag name to create (will be trimmed)
     * @return Result with the tag ID on success, or failure with validation message
     */
    suspend operator fun invoke(name: String): Result<Long> {
        val trimmedName = name.trim()

        if (trimmedName.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Tag name must not be blank or whitespace-only.")
            )
        }

        if (trimmedName.length > MAX_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException(
                    "Tag name must not exceed $MAX_NAME_LENGTH characters."
                )
            )
        }

        // getOrCreate handles case-insensitive uniqueness:
        // If a tag with matching normalizedName exists, returns existing tag ID
        val tagId = tagRepository.getOrCreate(trimmedName)
        return Result.success(tagId)
    }

    companion object {
        const val MAX_NAME_LENGTH = 50
    }
}
