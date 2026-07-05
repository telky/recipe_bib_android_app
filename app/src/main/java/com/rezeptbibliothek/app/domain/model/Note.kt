package com.rezeptbibliothek.app.domain.model

import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * A personal note attached to a recipe.
 */
@Serializable
data class Note(
    val id: Long = 0,
    val content: String,
    @Serializable(with = InstantSerializer::class)
    val createdAt: Instant
)
