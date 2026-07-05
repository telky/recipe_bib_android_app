package com.rezeptbibliothek.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room entity representing a recipe in the local database.
 * Stores all scalar recipe data; related data (ingredients, steps, etc.)
 * is stored in separate entities with foreign keys.
 */
@Entity(tableName = "recipe")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String?,
    val servings: Int,
    val prepTimeMinutes: Int?,
    val cookTimeMinutes: Int?,
    val difficulty: String?,
    val caloriesKcal: Double?,
    val proteinGrams: Double?,
    val fatGrams: Double?,
    val carbsGrams: Double?,
    val titleImageRef: String?,
    val source: String?,
    val isFavorite: Boolean,
    val isArchived: Boolean,
    val cookedCount: Int,
    val lastCookedAt: Long?,  // epoch millis
    val createdAt: Long,      // epoch millis
    val updatedAt: Long       // epoch millis
)
