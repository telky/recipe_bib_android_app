package com.rezeptbibliothek.app.domain.model

import java.time.Instant

/**
 * Lightweight recipe model for list views. Contains only the fields needed for display
 * in recipe lists, search results, and filter results.
 */
data class RecipeSummary(
    val id: Long,
    val title: String,
    val titleImageRef: String? = null,
    val isFavorite: Boolean = false,
    val categories: List<String> = emptyList(),
    val difficulty: Difficulty? = null,
    val cookTimeMinutes: Int? = null,
    val prepTimeMinutes: Int? = null,
    val proteinGrams: Double? = null,
    val caloriesKcal: Double? = null,
    val cookedCount: Int = 0,
    val lastCookedAt: Instant? = null,
    val createdAt: Instant,
    val isArchived: Boolean = false
)
