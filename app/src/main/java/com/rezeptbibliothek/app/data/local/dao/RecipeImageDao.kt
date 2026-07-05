package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.rezeptbibliothek.app.data.local.entity.RecipeImageEntity

@Dao
interface RecipeImageDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(image: RecipeImageEntity): Long

    @Query("SELECT * FROM recipe_image WHERE recipeId = :recipeId ORDER BY sortOrder ASC")
    suspend fun getByRecipeId(recipeId: Long): List<RecipeImageEntity>

    @Query("SELECT * FROM recipe_image WHERE id = :imageId")
    suspend fun getById(imageId: Long): RecipeImageEntity?

    @Query("SELECT COUNT(*) FROM recipe_image WHERE recipeId = :recipeId")
    suspend fun countByRecipeId(recipeId: Long): Int

    @Query("DELETE FROM recipe_image WHERE id = :imageId")
    suspend fun delete(imageId: Long)

    @Query("DELETE FROM recipe_image WHERE recipeId = :recipeId")
    suspend fun deleteByRecipeId(recipeId: Long)

    @Transaction
    suspend fun setTitleImage(recipeId: Long, imageId: Long) {
        clearTitleImage(recipeId)
        markAsTitleImage(imageId)
    }

    @Query("UPDATE recipe_image SET isTitleImage = 0 WHERE recipeId = :recipeId")
    suspend fun clearTitleImage(recipeId: Long)

    @Query("UPDATE recipe_image SET isTitleImage = 1 WHERE id = :imageId")
    suspend fun markAsTitleImage(imageId: Long)
}
