package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.data.local.entity.TagEntity
import com.rezeptbibliothek.app.domain.TagRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Use case for observing all tags.
 *
 * Provides a reactive stream of tags for UI consumption.
 */
class GetTagsUseCase @Inject constructor(
    private val tagRepository: TagRepository
) {
    /**
     * Observes all tags ordered by name.
     *
     * @return Flow emitting the current list of all tags whenever it changes
     */
    operator fun invoke(): Flow<List<TagEntity>> {
        return tagRepository.observeAll()
    }

    /**
     * Returns the tag names associated with a specific recipe.
     */
    suspend fun getForRecipe(recipeId: Long): List<String> {
        return tagRepository.getTagsForRecipe(recipeId)
    }
}
