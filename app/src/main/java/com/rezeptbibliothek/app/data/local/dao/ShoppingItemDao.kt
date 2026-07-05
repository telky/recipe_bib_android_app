package com.rezeptbibliothek.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rezeptbibliothek.app.data.local.entity.ShoppingItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShoppingItemDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ShoppingItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ShoppingItemEntity>)

    @Query("SELECT * FROM shopping_item ORDER BY isPurchased ASC, ingredientName ASC")
    fun getAll(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_item WHERE LOWER(ingredientName) = LOWER(:name) AND (unit = :unit OR (unit IS NULL AND :unit IS NULL)) LIMIT 1")
    suspend fun getByNameAndUnit(name: String, unit: String?): ShoppingItemEntity?

    @Query("UPDATE shopping_item SET amount = :newAmount WHERE id = :itemId")
    suspend fun updateAmount(itemId: Long, newAmount: Double)

    @Query("DELETE FROM shopping_item WHERE id = :itemId")
    suspend fun delete(itemId: Long)

    @Query("DELETE FROM shopping_item")
    suspend fun clearAll()

    @Query("UPDATE shopping_item SET isPurchased = :purchased WHERE id = :itemId")
    suspend fun markPurchased(itemId: Long, purchased: Boolean)
}
