package com.rezeptbibliothek.app.integration

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import com.rezeptbibliothek.app.domain.ShoppingListTransfer
import com.rezeptbibliothek.app.domain.model.TransferItem
import com.rezeptbibliothek.app.domain.model.TransferResult

/**
 * Fallback transfer implementation using Android's share sheet.
 *
 * When the Bring! app is not installed, this transfers the shopping list
 * items as a formatted plain text via ACTION_SEND, allowing the user to
 * share to any compatible app (messaging, notes, email, etc.).
 *
 * Requirements: 14.4, 14.5
 */
class ShareFallbackTransfer(private val context: Context) : ShoppingListTransfer {

    /**
     * The share fallback is always available since it uses Android's built-in share system.
     */
    override fun isAvailable(): Boolean = true

    /**
     * Transfers shopping list items via Android share sheet.
     *
     * Formats the list as a readable text with one ingredient per line
     * ("amount unit name") and opens the system chooser dialog.
     */
    override suspend fun transfer(items: List<TransferItem>): TransferResult {
        if (items.isEmpty()) {
            return TransferResult.Success
        }

        val text = buildShoppingListText(items)

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Einkaufsliste")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val chooserIntent = Intent.createChooser(shareIntent, "Einkaufsliste teilen").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(chooserIntent)
            TransferResult.Success
        } catch (e: ActivityNotFoundException) {
            TransferResult.Error("Keine App zum Teilen gefunden")
        } catch (e: Exception) {
            TransferResult.Error(e.message ?: "Teilen fehlgeschlagen")
        }
    }

    /**
     * Builds a human-readable shopping list text from the transfer items.
     */
    private fun buildShoppingListText(items: List<TransferItem>): String {
        return buildString {
            appendLine("Einkaufsliste:")
            appendLine()
            items.forEach { item ->
                append("• ")
                append(formatAmount(item.amount))
                if (item.unit != null) {
                    append(" ${item.unit}")
                }
                append(" ${item.name}")
                appendLine()
            }
        }.trimEnd()
    }

    /**
     * Formats a numeric amount for display, removing unnecessary trailing zeros.
     */
    private fun formatAmount(amount: Double): String {
        return if (amount == amount.toLong().toDouble()) {
            amount.toLong().toString()
        } else {
            String.format("%.2f", amount).trimEnd('0').trimEnd('.')
        }
    }
}
