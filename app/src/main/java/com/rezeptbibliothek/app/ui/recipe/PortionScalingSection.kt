package com.rezeptbibliothek.app.ui.recipe

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Portion scaling UI with +/- controls and input validation.
 * Displays current and original portion counts side by side.
 * Valid range: 1-99.
 *
 * Requirements: 10.2, 10.3, 10.4, 10.5
 */
@Composable
fun PortionScalingSection(
    currentPortions: Int,
    originalPortions: Int,
    onPortionChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                // Minus button
                IconButton(
                    onClick = {
                        val newValue = currentPortions - 1
                        if (newValue >= 1) {
                            errorMessage = null
                            onPortionChange(newValue)
                        } else {
                            errorMessage = "Mindestens 1 Portion"
                        }
                    },
                    enabled = currentPortions > 1,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics {
                            contentDescription = "Portion verringern"
                        }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = null
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Portion display
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$currentPortions",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (currentPortions == 1) "Portion" else "Portionen",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Plus button
                IconButton(
                    onClick = {
                        val newValue = currentPortions + 1
                        if (newValue <= 99) {
                            errorMessage = null
                            onPortionChange(newValue)
                        } else {
                            errorMessage = "Maximal 99 Portionen"
                        }
                    },
                    enabled = currentPortions < 99,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics {
                            contentDescription = "Portion erhöhen"
                        }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null
                    )
                }
            }

            // Show original portions info if different from current
            if (currentPortions != originalPortions) {
                Text(
                    text = "Original: $originalPortions ${if (originalPortions == 1) "Portion" else "Portionen"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }

            // Error message
            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }
        }
    }
}
