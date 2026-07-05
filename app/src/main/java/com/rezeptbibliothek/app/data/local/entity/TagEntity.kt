package com.rezeptbibliothek.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room entity representing a tag.
 * Uses normalizedName (lowercase) for case-insensitive uniqueness.
 */
@Entity(
    tableName = "tag",
    indices = [Index(value = ["normalizedName"], unique = true)]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val normalizedName: String  // lowercase for case-insensitive uniqueness
)
