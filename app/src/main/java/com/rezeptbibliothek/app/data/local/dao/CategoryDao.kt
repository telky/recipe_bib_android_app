package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

/**
 * Projection class for batch-loading categories with their associated recipeId.
 */
data class RecipeCategoryWithName(
    val recipeId: Long,
    val id: Long,
    val name: String,
    val isPredefined: Boolean
)

@Dao
interface CategoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Query("SELECT * FROM category ORDER BY name ASC")
    fun getAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category WHERE id = :categoryId")
    suspend fun getById(categoryId: Long): CategoryEntity?

    @Query("SELECT * FROM category WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): CategoryEntity?

    @Query("SELECT * FROM category WHERE isPredefined = 1 ORDER BY name ASC")
    suspend fun getPredefined(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM category WHERE isPredefined = 0")
    suspend fun getCustomCount(): Int

    @Query("DELETE FROM category WHERE id = :categoryId")
    suspend fun delete(categoryId: Long)

    @Query("""
        SELECT c.* FROM category c
        INNER JOIN recipe_category rc ON c.id = rc.categoryId
        WHERE rc.recipeId = :recipeId
        ORDER BY c.name ASC
    """)
    suspend fun getCategoriesForRecipe(recipeId: Long): List<CategoryEntity>

    /**
     * Batch-loads categories for multiple recipes at once to avoid N+1 queries.
     * Returns a flat list; caller must group by recipeId.
     */
    @Query("""
        SELECT rc.recipeId, c.* FROM category c
        INNER JOIN recipe_category rc ON c.id = rc.categoryId
        WHERE rc.recipeId IN (:recipeIds)
        ORDER BY c.name ASC
    """)
    suspend fun getCategoriesForRecipes(recipeIds: List<Long>): List<RecipeCategoryWithName>
}
