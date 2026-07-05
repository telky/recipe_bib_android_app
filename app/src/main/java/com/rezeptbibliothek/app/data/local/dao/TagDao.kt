package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rezeptbibliothek.app.data.local.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tag: TagEntity): Long

    @Query("SELECT * FROM tag ORDER BY name ASC")
    fun getAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tag WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun getByNormalizedName(normalizedName: String): TagEntity?

    @Query("SELECT * FROM tag WHERE LOWER(name) LIKE '%' || LOWER(:query) || '%' ORDER BY name ASC LIMIT 10")
    suspend fun searchByName(query: String): List<TagEntity>

    @Query("DELETE FROM tag WHERE id = :tagId")
    suspend fun delete(tagId: Long)

    @Query("""
        SELECT t.* FROM tag t
        INNER JOIN recipe_tag rt ON t.id = rt.tagId
        WHERE rt.recipeId = :recipeId
        ORDER BY t.name ASC
    """)
    suspend fun getTagsForRecipe(recipeId: Long): List<TagEntity>
}
