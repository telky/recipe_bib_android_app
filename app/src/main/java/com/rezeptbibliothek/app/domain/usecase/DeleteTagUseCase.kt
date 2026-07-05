package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.TagRepository
import javax.inject.Inject

/**
 * Use case for deleting a tag.
 *
 * Business rules:
 * - Removes the tag and all its recipe associations (cascade via repository)
 */
class DeleteTagUseCase @Inject constructor(
    private val tagRepository: TagRepository
) {
    /**
     * Deletes the tag with the given ID and removes all recipe-tag associations.
     *
     * @param tagId The ID of the tag to delete
     */
    suspend operator fun invoke(tagId: Long) {
        tagRepository.delete(tagId)
    }
}
