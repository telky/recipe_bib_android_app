package com.rezeptbibliothek.app.integration

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import com.rezeptbibliothek.app.domain.ShoppingListTransfer
import com.rezeptbibliothek.app.domain.model.TransferItem
import com.rezeptbibliothek.app.domain.model.TransferResult

/**
 * Bring! app integration for shopping list transfer.
 *
 * Uses Android intent-based transfer to send items to the Bring! shopping app.
 * Checks app availability via package manager before attempting transfer.
 * Amounts are expected to already be scaled by the caller (portion ratio applied).
 *
 * Requirements: 14.1, 14.2, 14.3, 14.5, 14.6
 */
class BringTransferImpl(private val context: Context) : ShoppingListTransfer {

    companion object {
        private const val BRING_PACKAGE = "ch.publisheria.bring"
        private const val BRING_ADD_ITEMS_ACTION = "ch.publisheria.bring.ADD_ITEMS"
    }

    /**
     * Checks whether the Bring! app is installed on the device.
     */
    override fun isAvailable(): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(BRING_PACKAGE)
        return intent != null
    }

    /**
     * Transfers shopping list items to the Bring! app via intent.
     *
     * Each item is formatted as "amount unit name" and sent to Bring!.
     * Returns [TransferResult.Unavailable] if the app is not installed,
     * [TransferResult.Error] if the transfer fails, or [TransferResult.Success] on success.
     */
    override suspend fun transfer(items: List<TransferItem>): TransferResult {
        if (!isAvailable()) {
            return TransferResult.Unavailable
        }

        if (items.isEmpty()) {
            return TransferResult.Success
        }

        val formattedItems = items.joinToString("\n") { item ->
            buildString {
                append(formatAmount(item.amount))
                if (item.unit != null) {
                    append(" ${item.unit}")
                }
                append(" ${item.name}")
            }
        }

        val intent = Intent().apply {
            action = BRING_ADD_ITEMS_ACTION
            putExtra("items", formattedItems)
            setPackage(BRING_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            TransferResult.Success
        } catch (e: ActivityNotFoundException) {
            TransferResult.Error("Bring! App konnte nicht geöffnet werden")
        } catch (e: SecurityException) {
            TransferResult.Error("Keine Berechtigung für Bring!-Transfer: ${e.message}")
        } catch (e: Exception) {
            TransferResult.Error(e.message ?: "Transfer zu Bring! fehlgeschlagen")
        }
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
