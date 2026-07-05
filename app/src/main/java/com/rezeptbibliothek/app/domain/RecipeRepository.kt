package com.rezeptbibliothek.app.domain

import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * Repository interface for recipe CRUD and state management operations.
 */
interface RecipeRepository {
    suspend fun insert(recipe: Recipe): Long
    suspend fun update(recipe: Recipe)
    suspend fun delete(recipeId: Long)
    suspend fun getById(recipeId: Long): Recipe?
    fun observeAll(): Flow<List<RecipeSummary>>
    fun observeByCategory(categoryId: Long): Flow<List<RecipeSummary>>
    fun observeFavorites(): Flow<List<RecipeSummary>>
    fun observeArchived(): Flow<List<RecipeSummary>>
    suspend fun duplicate(recipeId: Long): Long
    suspend fun setArchived(recipeId: Long, archived: Boolean)
    suspend fun setFavorite(recipeId: Long, favorite: Boolean)
    suspend fun markCooked(recipeId: Long, timestamp: Instant)
}
