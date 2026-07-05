package com.rezeptbibliothek.app.domain.model

/**
 * Sealed class representing the result of transferring shopping list items
 * to an external app (e.g., Bring!).
 */
sealed class TransferResult {
    data object Success : TransferResult()
    data object Unavailable : TransferResult()
    data class Error(val message: String) : TransferResult()
}
