package com.rezeptbibliothek.app.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * A small badge/chip composable displaying a single nutrition value.
 * Example: "35g Protein", "450 kcal"
 *
 * @param value The numeric nutrition value
 * @param unit The unit of the value (e.g., "g", "kcal")
 * @param label The label for the nutrition type (e.g., "Protein", "Kalorien")
 * @param modifier Optional modifier
 */
@Composable
fun NutritionBadge(
    value: Double,
    unit: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val symbols = DecimalFormatSymbols(Locale.GERMAN)
    val formatter = DecimalFormat("#.#", symbols)
    val formattedValue = formatter.format(value)

    AssistChip(
        onClick = {},
        label = {
            Text(
                text = "$formattedValue$unit $label",
                style = MaterialTheme.typography.labelMedium
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            labelColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        modifier = modifier.padding(2.dp)
    )
}
