package com.rezeptbibliothek.app.domain

import com.rezeptbibliothek.app.domain.model.TransferItem
import com.rezeptbibliothek.app.domain.model.TransferResult

/**
 * Interface for transferring shopping list items to external apps (e.g., Bring!).
 * Modular design allows adding additional shopping list integrations
 * without modifying existing transfer functionality.
 */
interface ShoppingListTransfer {
    suspend fun transfer(items: List<TransferItem>): TransferResult
    fun isAvailable(): Boolean
}
