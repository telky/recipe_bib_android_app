package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rezeptbibliothek.app.data.local.entity.StepEntity

@Dao
interface StepDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(steps: List<StepEntity>)

    @Query("SELECT * FROM step WHERE recipeId = :recipeId ORDER BY sortOrder ASC")
    suspend fun getByRecipeId(recipeId: Long): List<StepEntity>

    @Query("DELETE FROM step WHERE recipeId = :recipeId")
    suspend fun deleteByRecipeId(recipeId: Long)
}
