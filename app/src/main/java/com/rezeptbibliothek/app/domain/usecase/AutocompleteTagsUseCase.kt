package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.TagRepository
import javax.inject.Inject

/**
 * Use case for tag autocomplete.
 *
 * Business rules:
 * - Case-insensitive substring match on tag names
 * - Returns at most 10 results
 * - Empty or whitespace-only query returns empty list
 */
class AutocompleteTagsUseCase @Inject constructor(
    private val tagRepository: TagRepository
) {
    /**
     * Returns up to 10 tags whose names contain the given query as a case-insensitive substring.
     *
     * @param query The search query (will be trimmed)
     * @return List of matching tag names, at most 10
     */
    suspend operator fun invoke(query: String): List<String> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return emptyList()
        return tagRepository.searchByName(trimmedQuery)
    }
}
