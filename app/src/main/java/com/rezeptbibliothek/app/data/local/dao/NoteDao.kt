package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.rezeptbibliothek.app.data.local.entity.NoteEntity

@Dao
interface NoteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Query("DELETE FROM note WHERE id = :noteId")
    suspend fun delete(noteId: Long)

    @Query("SELECT * FROM note WHERE recipeId = :recipeId ORDER BY createdAt DESC")
    suspend fun getByRecipeId(recipeId: Long): List<NoteEntity>

    @Query("SELECT COUNT(*) FROM note WHERE recipeId = :recipeId")
    suspend fun getCountByRecipeId(recipeId: Long): Int

    @Query("SELECT * FROM note WHERE id = :noteId")
    suspend fun getById(noteId: Long): NoteEntity?
}
