package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.CategoryRepository
import javax.inject.Inject

/**
 * Use case for deleting a custom category.
 *
 * Business rules:
 * - Predefined categories cannot be deleted
 * - When a custom category is deleted, all recipe-category associations are cascade-removed
 */
class DeleteCategoryUseCase @Inject constructor(
    private val categoryRepository: CategoryRepository
) {
    /**
     * Deletes the category with the given ID.
     *
     * @param categoryId The ID of the category to delete
     * @return Result.success on successful deletion, or failure if predefined or not found
     */
    suspend operator fun invoke(categoryId: Long): Result<Unit> {
        return categoryRepository.delete(categoryId)
    }
}
