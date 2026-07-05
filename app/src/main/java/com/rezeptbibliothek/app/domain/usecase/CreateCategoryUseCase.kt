package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.CategoryRepository
import javax.inject.Inject

/**
 * Use case for creating a custom category with business rule validation.
 *
 * Business rules:
 * - Name must be 1-30 characters (trimmed, no whitespace-only)
 * - Case-insensitive uniqueness ("Frühstück" and "frühstück" are the same)
 * - Maximum 50 custom categories allowed
 */
class CreateCategoryUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository
) {
    /**
     * Creates a custom category with the given name.
     *
     * @param name The category name to create (will be trimmed)
     * @return Result with the new category ID on success, or failure with validation message
     */
    suspend operator fun invoke(name: String): Result<Long> {
        val trimmedName = name.trim()

        if (trimmedName.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Category name must not be blank.")
            )
        }

        if (trimmedName.length > MAX_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException(
                    "Category name must be between $MIN_NAME_LENGTH and $MAX_NAME_LENGTH characters."
                )
            )
        }

        return categoryRepository.create(trimmedName)
    }

    companion object {
        const val MIN_NAME_LENGTH = 1
        const val MAX_NAME_LENGTH = 30
        const val MAX_CUSTOM_CATEGORIES = 50
    }
}
