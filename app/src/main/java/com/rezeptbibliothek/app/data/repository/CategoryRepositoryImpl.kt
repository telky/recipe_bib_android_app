package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.data.local.dao.CategoryDao
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.data.mapper.toName
import com.rezeptbibliothek.app.domain.CategoryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Implementation of [CategoryRepository] backed by Room.
 * Enforces business rules for category creation and deletion.
 */
class CategoryRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao,
    private val recipeDao: RecipeDao
) : CategoryRepository {

    companion object {
        private const val MAX_CUSTOM_CATEGORIES = 50
        private const val MIN_NAME_LENGTH = 1
        private const val MAX_NAME_LENGTH = 30
    }

    override fun observeAll(): Flow<List<CategoryEntity>> {
        return categoryDao.getAll()
    }

    override suspend fun create(name: String): Result<Long> {
        val trimmedName = name.trim()

        // Validate name length
        if (trimmedName.length < MIN_NAME_LENGTH || trimmedName.length > MAX_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException(
                    "Category name must be between $MIN_NAME_LENGTH and $MAX_NAME_LENGTH characters."
                )
            )
        }

        // Check case-insensitive uniqueness
        val existing = categoryDao.getByName(trimmedName)
        if (existing != null) {
            return Result.failure(
                IllegalArgumentException("A category with this name already exists.")
            )
        }

        // Check max custom categories limit
        val customCount = categoryDao.getCustomCount()
        if (customCount >= MAX_CUSTOM_CATEGORIES) {
            return Result.failure(
                IllegalStateException("Maximum of $MAX_CUSTOM_CATEGORIES custom categories reached.")
            )
        }

        // Create the category
        val entity = CategoryEntity(
            name = trimmedName,
            isPredefined = false
        )
        val id = categoryDao.insert(entity)
        return Result.success(id)
    }

    override suspend fun delete(categoryId: Long): Result<Unit> {
        val category = categoryDao.getById(categoryId)
            ?: return Result.failure(
                NoSuchElementException("Category not found.")
            )

        // Prevent deletion of predefined categories
        if (category.isPredefined) {
            return Result.failure(
                IllegalStateException("Predefined categories cannot be deleted.")
            )
        }

        // Cascade: remove category associations from all recipes
        recipeDao.deleteRecipesForCategory(categoryId)

        // Delete the category itself
        categoryDao.delete(categoryId)

        return Result.success(Unit)
    }

    override suspend fun getCategoriesForRecipe(recipeId: Long): List<String> {
        return categoryDao.getCategoriesForRecipe(recipeId).map { it.toName() }
    }

    override suspend fun getPredefined(): List<String> {
        return categoryDao.getPredefined().map { it.toName() }
    }
}
