package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO for dynamic filter queries. Uses @RawQuery to support runtime-built SQL
 * that combines multiple filter criteria with AND logic.
 */
@Dao
interface FilterDao {

    @RawQuery(observedEntities = [RecipeEntity::class])
    fun filter(query: SupportSQLiteQuery): Flow<List<RecipeEntity>>
}
