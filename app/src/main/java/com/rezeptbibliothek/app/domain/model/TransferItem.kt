package com.rezeptbibliothek.app.domain.model

/**
 * Data class representing an item to be transferred to an external shopping app.
 */
data class TransferItem(
    val name: String,
    val amount: Double,
    val unit: String?
)
