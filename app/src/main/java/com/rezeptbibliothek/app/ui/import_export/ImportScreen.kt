package com.rezeptbibliothek.app.ui.import_export

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.viewmodel.ImportViewModel

/**
 * Import screen composable managing the import flow:
 * source selection → processing → review → save.
 *
 * Source options:
 * - Text: paste recipe text directly
 * - URL: enter a URL to fetch recipe from
 * - PDF: pick a PDF file from device
 * - Clipboard: import from system clipboard
 * - JSON-Datei: pick a JSON file
 * - Markdown-Datei: pick a Markdown file
 *
 * States:
 * - Idle: source selection with buttons
 * - Processing: CircularProgressIndicator
 * - Preview: structured recipe review with save/cancel
 * - Error: error message with retry/back buttons
 *
 * Requirements: 2.1, 2.2, 2.3, 2.4, 2.8, 2.9, 2.10, 19.1, 19.5, 19.6
 *
 * @param onNavigateBack Callback to navigate back
 * @param viewModel The ImportViewModel (injected via Hilt)
 */
@Composable
fun ImportScreen(
    onNavigateBack: () -> Unit,
    viewModel: ImportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    when {
        uiState.isProcessing -> {
            ProcessingState()
        }
        uiState.error != null -> {
            ErrorState(
                errorMessage = uiState.error!!,
                onRetry = { viewModel.dismiss() },
                onBack = onNavigateBack
            )
        }
        uiState.previewRecipe != null -> {
            RecipePreviewState(
                recipe = uiState.previewRecipe!!,
                onSave = { viewModel.saveRecipe() },
                onCancel = { viewModel.dismiss() }
            )
        }
        else -> {
            SourceSelectionState(
                viewModel = viewModel,
                onNavigateBack = onNavigateBack
            )
        }
    }
}

/**
 * Processing state: shows a centered circular progress indicator.
 */
@Composable
private fun ProcessingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Import wird verarbeitet…",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Error state: shows error message with retry and back buttons.
 */
@Composable
private fun ErrorState(
    errorMessage: String,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Import fehlgeschlagen",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.height(24.dp))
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
}

/**
 * Preview state: shows the parsed recipe for user review before saving.
 */
@Composable
private fun RecipePreviewState(
    recipe: Recipe,
    onSave: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Rezept-Vorschau",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Title
        RecipePreviewField(label = "Titel", value = recipe.title)

        // Description
        recipe.description?.let {
            RecipePreviewField(label = "Beschreibung", value = it)
        }

        // Servings
        RecipePreviewField(label = "Portionen", value = recipe.servings.toString())

        // Ingredients
        if (recipe.ingredients.isNotEmpty()) {
            Text(
                text = "Zutaten",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
            )
            recipe.ingredients.forEach { ingredient ->
                val amountText = buildString {
                    ingredient.amount?.let { append("${formatAmount(it)} ") }
                    ingredient.unit?.let { append("$it ") }
                    append(ingredient.name)
                }
                Text(
                    text = "• $amountText",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
                )
            }
        }

        // Steps
        if (recipe.steps.isNotEmpty()) {
            Text(
                text = "Zubereitung",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
            )
            recipe.steps.forEachIndexed { index, step ->
                Text(
                    text = "${index + 1}. $step",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
                )
            }
        }

        // Prep / Cook time
        recipe.prepTimeMinutes?.let {
            RecipePreviewField(label = "Zubereitungszeit", value = "$it Min.")
        }
        recipe.cookTimeMinutes?.let {
            RecipePreviewField(label = "Kochzeit", value = "$it Min.")
        }

        // Difficulty
        recipe.difficulty?.let {
            RecipePreviewField(label = "Schwierigkeit", value = it.name.lowercase().replaceFirstChar { c -> c.uppercase() })
        }

        // Categories
        if (recipe.categories.isNotEmpty()) {
            RecipePreviewField(label = "Kategorien", value = recipe.categories.joinToString(", "))
        }

        // Tags
        if (recipe.tags.isNotEmpty()) {
            RecipePreviewField(label = "Tags", value = recipe.tags.joinToString(", "))
        }

        // Source
        recipe.source?.let {
            RecipePreviewField(label = "Quelle", value = it)
        }

        Spacer(modifier = Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(16.dp))

        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
        ) {
            OutlinedButton(onClick = onCancel) {
                Text("Abbrechen")
            }
            Button(onClick = onSave) {
                Text("Speichern")
            }
        }
    }
}

/**
 * A labeled field for the recipe preview display.
 */
@Composable
private fun RecipePreviewField(
    label: String,
    value: String
) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * Source selection state: shows import source buttons and handles dialogs for text/URL input.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceSelectionState(
    viewModel: ImportViewModel,
    onNavigateBack: () -> Unit
) {
    var showTextDialog by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }

    // File picker for JSON files
    val jsonFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { /* Read content from URI and pass to viewModel.importFromJson() */ }
    }

    // File picker for Markdown files
    val markdownFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { /* Read content from URI and pass to viewModel.importFromMarkdown() */ }
    }

    // File picker for PDF files
    val pdfFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { viewModel.importFromPdf(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Rezept importieren",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "Wähle eine Importquelle:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ImportSourceButton(
                icon = Icons.AutoMirrored.Filled.Article,
                label = "Text",
                onClick = { showTextDialog = true }
            )
            ImportSourceButton(
                icon = Icons.Filled.Link,
                label = "URL",
                onClick = { showUrlDialog = true }
            )
            ImportSourceButton(
                icon = Icons.Filled.PictureAsPdf,
                label = "PDF",
                onClick = { pdfFilePicker.launch("application/pdf") }
            )
            ImportSourceButton(
                icon = Icons.Filled.ContentPaste,
                label = "Zwischenablage",
                onClick = { viewModel.importFromClipboard() }
            )
            ImportSourceButton(
                icon = Icons.Filled.Code,
                label = "JSON-Datei",
                onClick = { jsonFilePicker.launch("application/json") }
            )
            ImportSourceButton(
                icon = Icons.Filled.Description,
                label = "Markdown-Datei",
                onClick = { markdownFilePicker.launch("text/markdown") }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedButton(
            onClick = onNavigateBack,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text("Zurück")
        }
    }

    // Text input dialog
    if (showTextDialog) {
        TextInputDialog(
            title = "Rezepttext eingeben",
            placeholder = "Rezepttext hier einfügen…",
            onConfirm = { text ->
                showTextDialog = false
                viewModel.importFromText(text)
            },
            onDismiss = { showTextDialog = false }
        )
    }

    // URL input dialog
    if (showUrlDialog) {
        UrlInputDialog(
            onConfirm = { url ->
                showUrlDialog = false
                viewModel.importFromUrl(url)
            },
            onDismiss = { showUrlDialog = false }
        )
    }
}

/**
 * A button representing an import source option.
 */
@Composable
private fun ImportSourceButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.height(48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = label)
    }
}

/**
 * Dialog for entering recipe text content for import.
 */
@Composable
private fun TextInputDialog(
    title: String,
    placeholder: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                placeholder = { Text(text = placeholder) },
                maxLines = 15
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text) },
                enabled = text.isNotBlank()
            ) {
                Text("Importieren")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

/**
 * Dialog for entering a URL to import a recipe from.
 */
@Composable
private fun UrlInputDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "URL eingeben") },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(text = "https://...") },
                singleLine = true
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(url) },
                enabled = url.isNotBlank()
            ) {
                Text("Importieren")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

/**
 * Formats a Double amount for display, removing unnecessary trailing zeros.
 */
private fun formatAmount(amount: Double): String {
    return if (amount == amount.toLong().toDouble()) {
        amount.toLong().toString()
    } else {
        amount.toString()
    }
}
