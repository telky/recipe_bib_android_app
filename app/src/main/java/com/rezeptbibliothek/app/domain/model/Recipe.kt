package com.rezeptbibliothek.app.domain.model

import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * Core domain model representing a complete recipe with all associated data.
 */
@Serializable
data class Recipe(
    val id: Long = 0,
    val title: String,
    val description: String? = null,
    val ingredients: List<Ingredient>,
    val steps: List<String>,
    val servings: Int = 1,
    val prepTimeMinutes: Int? = null,
    val cookTimeMinutes: Int? = null,
    val difficulty: Difficulty? = null,
    val nutrition: NutritionValues? = null,
    val categories: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val notes: List<Note> = emptyList(),
    val imageRefs: List<String> = emptyList(),
    val titleImageRef: String? = null,
    val source: String? = null,
    val isFavorite: Boolean = false,
    val isArchived: Boolean = false,
    val cookedCount: Int = 0,
    @Serializable(with = InstantSerializer::class)
    val lastCookedAt: Instant? = null,
    @Serializable(with = InstantSerializer::class)
    val createdAt: Instant,
    @Serializable(with = InstantSerializer::class)
    val updatedAt: Instant
)
