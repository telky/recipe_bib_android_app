package com.rezeptbibliothek.app.ui.import_export

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rezeptbibliothek.app.domain.model.ExportFormat
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.viewmodel.ExportViewModel

/**
 * Export screen composable managing the export flow:
 * format selection → generation → share/save.
 *
 * Features:
 * - Format selection via RadioButton group (JSON, PDF, Markdown, Text)
 * - "Exportieren" button to trigger export
 * - Progress indicator during export
 * - Share/Save options once export data is ready
 * - Error display with retry option
 *
 * Requirements: 18.1, 18.2, 18.3, 18.4, 18.5, 18.6
 *
 * @param recipes List of recipes to export (single or batch up to 50)
 * @param onNavigateBack Callback to navigate back
 * @param viewModel The ExportViewModel (injected via Hilt)
 */
@Composable
fun ExportScreen(
    recipes: List<Recipe>,
    onNavigateBack: () -> Unit,
    viewModel: ExportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // SAF file save launcher
    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(getMimeType(uiState.selectedFormat))
    ) { uri ->
        uri?.let {
            val data = viewModel.save(it)
            if (data != null) {
                context.contentResolver.openOutputStream(it)?.use { stream ->
                    stream.write(data)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Rezept exportieren",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = if (recipes.size == 1) "1 Rezept ausgewählt"
            else "${recipes.size} Rezepte ausgewählt (max. 50)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Format selection
        Text(
            text = "Exportformat",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        FormatSelectionGroup(
            selectedFormat = uiState.selectedFormat,
            onFormatSelected = { viewModel.setFormat(it) }
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Export button
        Button(
            onClick = {
                if (recipes.size == 1) {
                    viewModel.exportSingle(recipes.first())
                } else {
                    viewModel.exportBatch(recipes)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !uiState.isProcessing && recipes.isNotEmpty()
        ) {
            Text("Exportieren")
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Processing state
        if (uiState.isProcessing) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(modifier = Modifier.size(40.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Export wird erstellt…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Export data ready: show share/save options
        if (uiState.exportData != null && !uiState.isProcessing) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text(
                text = "Export bereit",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Share button
                Button(
                    onClick = {
                        shareExportData(context, uiState.exportData!!, uiState.selectedFormat)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Teilen")
                }

                // Save button
                OutlinedButton(
                    onClick = {
                        val fileName = buildExportFileName(uiState.selectedFormat, recipes)
                        saveFileLauncher.launch(fileName)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Speichern")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { viewModel.dismiss() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Fertig")
            }
        }

        // Error state
        if (uiState.error != null && !uiState.isProcessing) {
            Spacer(modifier = Modifier.height(16.dp))
            ExportErrorCard(
                errorMessage = uiState.error!!,
                onRetry = {
                    viewModel.dismiss()
                    if (recipes.size == 1) {
                        viewModel.exportSingle(recipes.first())
                    } else {
                        viewModel.exportBatch(recipes)
                    }
                },
                onBack = onNavigateBack
            )
        }

        // Back button (shown when idle or after error)
        if (uiState.exportData == null && !uiState.isProcessing && uiState.error == null) {
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedButton(
                onClick = onNavigateBack,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("Zurück")
            }
        }
    }
}

/**
 * RadioButton group for selecting the export format.
 */
@Composable
private fun FormatSelectionGroup(
    selectedFormat: ExportFormat,
    onFormatSelected: (ExportFormat) -> Unit
) {
    val formats = listOf(
        ExportFormat.JSON to "JSON",
        ExportFormat.PDF to "PDF",
        ExportFormat.MARKDOWN to "Markdown",
        ExportFormat.TEXT to "Klartext"
    )

    Column {
        formats.forEach { (format, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selectedFormat == format,
                    onClick = { onFormatSelected(format) }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

/**
 * Error card displayed when export fails.
 */
@Composable
private fun ExportErrorCard(
    errorMessage: String,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Export fehlgeschlagen",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = onBack) {
                    Text("Zurück")
                }
                Button(onClick = onRetry) {
                    Text("Erneut versuchen")
                }
            }
        }
    }
}

/**
 * Launches the system share sheet with export data.
 */
private fun shareExportData(context: Context, data: ByteArray, format: ExportFormat) {
    val mimeType = when (format) {
        ExportFormat.JSON -> "application/json"
        ExportFormat.PDF -> "application/pdf"
        ExportFormat.MARKDOWN -> "text/markdown"
        ExportFormat.TEXT -> "text/plain"
    }

    // For text-based formats, share directly as text
    if (format != ExportFormat.PDF) {
        val text = String(data, Charsets.UTF_8)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Rezept teilen"))
    } else {
        // For binary formats (PDF), share via content URI
        // The actual URI creation would be handled by a FileProvider in production
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_TEXT, "PDF-Export (${data.size} Bytes)")
        }
        context.startActivity(Intent.createChooser(intent, "Rezept teilen"))
    }
}

/**
 * Returns the MIME type string for the given export format.
 */
private fun getMimeType(format: ExportFormat): String {
    return when (format) {
        ExportFormat.JSON -> "application/json"
        ExportFormat.PDF -> "application/pdf"
        ExportFormat.MARKDOWN -> "text/markdown"
        ExportFormat.TEXT -> "text/plain"
    }
}

/**
 * Builds a suggested file name for the export based on format and recipe count.
 */
private fun buildExportFileName(format: ExportFormat, recipes: List<Recipe>): String {
    val baseName = if (recipes.size == 1) {
        recipes.first().title.take(30).replace(Regex("[^a-zA-Z0-9äöüÄÖÜß_\\-]"), "_")
    } else {
        "rezepte_export"
    }
    val extension = when (format) {
        ExportFormat.JSON -> "json"
        ExportFormat.PDF -> "pdf"
        ExportFormat.MARKDOWN -> "md"
        ExportFormat.TEXT -> "txt"
    }
    return "$baseName.$extension"
}
