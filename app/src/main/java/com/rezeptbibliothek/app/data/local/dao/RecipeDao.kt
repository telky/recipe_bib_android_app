package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.rezeptbibliothek.app.data.local.entity.RecipeCategoryEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeTagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipe(entity: RecipeEntity): Long

    @Update
    suspend fun updateRecipe(entity: RecipeEntity)

    @Query("DELETE FROM recipe WHERE id = :recipeId")
    suspend fun deleteRecipe(recipeId: Long)

    @Query("SELECT * FROM recipe WHERE id = :recipeId")
    suspend fun getRecipeById(recipeId: Long): RecipeEntity?

    @Query("SELECT * FROM recipe WHERE isArchived = 0 ORDER BY createdAt DESC")
    fun observeAllRecipes(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipe WHERE isFavorite = 1 AND isArchived = 0 ORDER BY updatedAt DESC")
    fun observeFavoriteRecipes(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipe WHERE isArchived = 1 ORDER BY updatedAt DESC")
    fun observeArchivedRecipes(): Flow<List<RecipeEntity>>

    @Query("UPDATE recipe SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :recipeId")
    suspend fun setArchived(recipeId: Long, archived: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE recipe SET isFavorite = :favorite, updatedAt = :updatedAt WHERE id = :recipeId")
    suspend fun setFavorite(recipeId: Long, favorite: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE recipe SET titleImageRef = :titleImageRef, updatedAt = :updatedAt WHERE id = :recipeId")
    suspend fun updateTitleImageRef(recipeId: Long, titleImageRef: String?, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE recipe SET cookedCount = cookedCount + 1, updatedAt = :updatedAt WHERE id = :recipeId")
    suspend fun incrementCookedCount(recipeId: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE recipe SET lastCookedAt = :timestamp, updatedAt = :updatedAt WHERE id = :recipeId")
    suspend fun updateLastCookedAt(recipeId: Long, timestamp: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("""
        SELECT r.* FROM recipe r
        INNER JOIN recipe_category rc ON r.id = rc.recipeId
        WHERE rc.categoryId = :categoryId AND r.isArchived = 0
        ORDER BY r.createdAt DESC
    """)
    fun observeRecipesByCategory(categoryId: Long): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipe WHERE isArchived = 0 ORDER BY createdAt DESC LIMIT :limit")
    fun getRecentlyAdded(limit: Int): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipe WHERE isArchived = 0 AND lastCookedAt IS NOT NULL ORDER BY lastCookedAt DESC LIMIT :limit")
    fun getRecentlyCooked(limit: Int): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipe WHERE isArchived = 0 AND cookedCount > 0 ORDER BY cookedCount DESC LIMIT :limit")
    fun getMostCooked(limit: Int): Flow<List<RecipeEntity>>

    // Junction table operations for recipe_category

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecipeCategory(entity: RecipeCategoryEntity)

    @Query("DELETE FROM recipe_category WHERE recipeId = :recipeId")
    suspend fun deleteRecipeCategories(recipeId: Long)

    @Query("DELETE FROM recipe_category WHERE categoryId = :categoryId")
    suspend fun deleteRecipesForCategory(categoryId: Long)

    // Junction table operations for recipe_tag

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecipeTag(entity: RecipeTagEntity)

    @Query("DELETE FROM recipe_tag WHERE recipeId = :recipeId")
    suspend fun deleteRecipeTags(recipeId: Long)

    @Query("DELETE FROM recipe_tag WHERE tagId = :tagId")
    suspend fun deleteRecipesForTag(tagId: Long)

    // Transaction helpers

    @Transaction
    suspend fun insertRecipeWithCategories(recipe: RecipeEntity, categoryIds: List<Long>): Long {
        val recipeId = insertRecipe(recipe)
        categoryIds.forEach { categoryId ->
            insertRecipeCategory(RecipeCategoryEntity(recipeId = recipeId, categoryId = categoryId))
        }
        return recipeId
    }

    @Transaction
    suspend fun insertRecipeWithTags(recipe: RecipeEntity, tagIds: List<Long>): Long {
        val recipeId = insertRecipe(recipe)
        tagIds.forEach { tagId ->
            insertRecipeTag(RecipeTagEntity(recipeId = recipeId, tagId = tagId))
        }
        return recipeId
    }

    @Transaction
    suspend fun replaceRecipeCategories(recipeId: Long, categoryIds: List<Long>) {
        deleteRecipeCategories(recipeId)
        categoryIds.forEach { categoryId ->
            insertRecipeCategory(RecipeCategoryEntity(recipeId = recipeId, categoryId = categoryId))
        }
    }

    @Transaction
    suspend fun replaceRecipeTags(recipeId: Long, tagIds: List<Long>) {
        deleteRecipeTags(recipeId)
        tagIds.forEach { tagId ->
            insertRecipeTag(RecipeTagEntity(recipeId = recipeId, tagId = tagId))
        }
    }
}
