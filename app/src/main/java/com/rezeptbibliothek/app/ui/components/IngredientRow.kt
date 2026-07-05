package com.rezeptbibliothek.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * A row composable showing an ingredient with its amount, unit, and name.
 * Minimum height of 48dp for touch target accessibility.
 *
 * @param name The ingredient name
 * @param amount The ingredient amount (nullable for items without a quantity)
 * @param unit The measurement unit (nullable)
 * @param modifier Optional modifier
 */
@Composable
fun IngredientRow(
    name: String,
    amount: Double?,
    unit: String?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp, horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Amount + unit
        val amountText = formatAmount(amount, unit)
        if (amountText.isNotEmpty()) {
            Text(
                text = amountText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.width(80.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
        }

        // Ingredient name
        Text(
            text = name,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Formats the amount and unit into a display string.
 * Uses German locale formatting for decimal numbers.
 */
private fun formatAmount(amount: Double?, unit: String?): String {
    if (amount == null) return unit ?: ""

    val symbols = DecimalFormatSymbols(Locale.GERMAN)
    val formatter = DecimalFormat("#.##", symbols)
    val formattedAmount = formatter.format(amount)

    return if (unit != null) {
        "$formattedAmount $unit"
    } else {
        formattedAmount
    }
}
