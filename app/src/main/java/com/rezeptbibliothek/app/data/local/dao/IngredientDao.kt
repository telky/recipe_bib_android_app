package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rezeptbibliothek.app.data.local.entity.IngredientEntity

@Dao
interface IngredientDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(ingredients: List<IngredientEntity>)

    @Query("SELECT * FROM ingredient WHERE recipeId = :recipeId ORDER BY sortOrder ASC")
    suspend fun getByRecipeId(recipeId: Long): List<IngredientEntity>

    @Query("DELETE FROM ingredient WHERE recipeId = :recipeId")
    suspend fun deleteByRecipeId(recipeId: Long)
}
