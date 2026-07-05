package com.rezeptbibliothek.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity representing a recipe category (predefined or custom).
 * Unique index on name enforces case-insensitive uniqueness at the app level.
 */
@Entity(
    tableName = "category",
    indices = [Index(value = ["name"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isPredefined: Boolean
)
