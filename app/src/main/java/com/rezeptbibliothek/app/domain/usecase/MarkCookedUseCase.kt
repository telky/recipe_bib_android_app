package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.RecipeRepository
import java.time.Instant
import javax.inject.Inject

/**
 * Use case for marking a recipe as cooked.
 * Each call records a separate cooking event with the current timestamp,
 * incrementing the cooked counter (requirement 15.3: multiple markings on same day are separate).
 */
class MarkCookedUseCase @Inject constructor(
    private val repository: RecipeRepository
) {
    suspend operator fun invoke(recipeId: Long): Result<Unit> {
        repository.markCooked(recipeId, Instant.now())
        return Result.success(Unit)
    }
}
