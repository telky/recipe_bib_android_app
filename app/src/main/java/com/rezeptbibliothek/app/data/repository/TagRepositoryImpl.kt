package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.TagDao
import com.rezeptbibliothek.app.data.local.entity.TagEntity
import com.rezeptbibliothek.app.data.mapper.toName
import com.rezeptbibliothek.app.domain.TagRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Implementation of [TagRepository] backed by Room.
 * Uses normalizedName (trimmed + lowercase) for case-insensitive uniqueness.
 */
class TagRepositoryImpl @Inject constructor(
    private val tagDao: TagDao,
    private val recipeDao: RecipeDao
) : TagRepository {

    companion object {
        private const val MIN_NAME_LENGTH = 1
        private const val MAX_NAME_LENGTH = 50
    }

    override fun observeAll(): Flow<List<TagEntity>> {
        return tagDao.getAll()
    }

    override suspend fun create(name: String): Result<Long> {
        val trimmedName = name.trim()

        // Validate not whitespace-only (after trim, must have content)
        if (trimmedName.length < MIN_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Tag name must not be empty or whitespace-only.")
            )
        }

        // Validate max length
        if (trimmedName.length > MAX_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Tag name must not exceed $MAX_NAME_LENGTH characters.")
            )
        }

        val normalizedName = trimmedName.lowercase()

        // Check case-insensitive uniqueness via normalizedName
        val existing = tagDao.getByNormalizedName(normalizedName)
        if (existing != null) {
            return Result.failure(
                IllegalArgumentException("A tag with this name already exists.")
            )
        }

        // Create the tag
        val entity = TagEntity(
            name = trimmedName,
            normalizedName = normalizedName
        )
        val id = tagDao.insert(entity)
        return Result.success(id)
    }

    override suspend fun delete(tagId: Long) {
        // Remove tag associations from all recipes first
        recipeDao.deleteRecipesForTag(tagId)
        // Delete the tag itself
        tagDao.delete(tagId)
    }

    override suspend fun searchByName(query: String): List<String> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return emptyList()
        return tagDao.searchByName(trimmedQuery).map { it.toName() }
    }

    override suspend fun getTagsForRecipe(recipeId: Long): List<String> {
        return tagDao.getTagsForRecipe(recipeId).map { it.toName() }
    }

    override suspend fun getOrCreate(name: String): Long {
        val trimmedName = name.trim()
        val normalizedName = trimmedName.lowercase()

        // Try to find existing tag by normalizedName
        val existing = tagDao.getByNormalizedName(normalizedName)
        if (existing != null) {
            return existing.id
        }

        // Create new tag
        val entity = TagEntity(
            name = trimmedName,
            normalizedName = normalizedName
        )
        return tagDao.insert(entity)
    }
}
