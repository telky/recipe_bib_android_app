package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rezeptbibliothek.app.data.local.entity.CookingRecordEntity

@Dao
interface CookingRecordDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: CookingRecordEntity)

    @Query("SELECT * FROM cooking_record WHERE recipeId = :recipeId ORDER BY cookedAt DESC")
    suspend fun getByRecipeId(recipeId: Long): List<CookingRecordEntity>

    @Query("DELETE FROM cooking_record WHERE recipeId = :recipeId")
    suspend fun deleteByRecipeId(recipeId: Long)
}
