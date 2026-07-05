package com.rezeptbibliothek.app.domain.model

import kotlinx.serialization.Serializable

/**
 * Represents a single ingredient with name, optional amount, and optional unit.
 */
@Serializable
data class Ingredient(
    val name: String,
    val amount: Double? = null,
    val unit: String? = null
)
