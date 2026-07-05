package com.rezeptbibliothek.app.ui.recipe

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Note
import com.rezeptbibliothek.app.domain.model.Recipe
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * Form screen for creating and editing recipes.
 * Validates: title required (1-100 chars), at least 1 ingredient.
 * Supports category multi-select, tag input with autocomplete,
 * image picker (camera/gallery) with title image designation,
 * note management (add/edit/delete with validation).
 * Retains form data on validation failure.
 *
 * Requirements: 1.1, 1.2, 1.7, 4.2, 5.1, 5.4, 11.1, 11.5, 12.1, 12.4, 12.6
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeEditScreen(
    existingRecipe: Recipe?,
    allCategories: List<String>,
    onSave: (Recipe) -> Unit,
    onSearchTags: suspend (String) -> List<String>,
    onImagePicked: (Uri) -> Unit,
    onNavigateBack: () -> Unit
) {
    val isEditMode = existingRecipe != null
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Form state - retained on validation failure
    var title by remember { mutableStateOf(existingRecipe?.title ?: "") }
    var description by remember { mutableStateOf(existingRecipe?.description ?: "") }
    var source by remember { mutableStateOf(existingRecipe?.source ?: "") }
    var servings by remember { mutableStateOf(existingRecipe?.servings?.toString() ?: "1") }
    var prepTime by remember { mutableStateOf(existingRecipe?.prepTimeMinutes?.toString() ?: "") }
    var cookTime by remember { mutableStateOf(existingRecipe?.cookTimeMinutes?.toString() ?: "") }

    // Ingredients
    val ingredients = remember {
        mutableStateListOf<IngredientFormEntry>().apply {
            existingRecipe?.ingredients?.forEach { add(IngredientFormEntry(it.name, it.amount?.toString() ?: "", it.unit ?: "")) }
                ?: add(IngredientFormEntry("", "", ""))
        }
    }

    // Steps
    val steps = remember {
        mutableStateListOf<String>().apply {
            existingRecipe?.steps?.forEach { add(it) }
                ?: add("")
        }
    }

    // Categories
    val selectedCategories = remember {
        mutableStateListOf<String>().apply {
            existingRecipe?.categories?.forEach { add(it) }
        }
    }

    // Tags
    val tags = remember {
        mutableStateListOf<String>().apply {
            existingRecipe?.tags?.forEach { add(it) }
        }
    }
    var tagInput by remember { mutableStateOf("") }
    var tagSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }

    // Notes
    val notes = remember {
        mutableStateListOf<NoteFormEntry>().apply {
            existingRecipe?.notes?.forEach { add(NoteFormEntry(it.id, it.content, it.createdAt)) }
        }
    }

    // Images
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    // Validation errors
    var titleError by remember { mutableStateOf<String?>(null) }
    var ingredientError by remember { mutableStateOf<String?>(null) }

    // Image picker launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedImageUri = it
            onImagePicked(it)
        }
    }

    // Tag autocomplete
    LaunchedEffect(tagInput) {
        if (tagInput.length >= 1) {
            tagSuggestions = onSearchTags(tagInput)
        } else {
            tagSuggestions = emptyList()
        }
    }

    fun validateAndSave() {
        var hasError = false
        val trimmedTitle = title.trim()

        // Validate title
        if (trimmedTitle.isEmpty()) {
            titleError = "Titel ist erforderlich"
            hasError = true
        } else if (trimmedTitle.length > 100) {
            titleError = "Titel darf maximal 100 Zeichen lang sein"
            hasError = true
        } else {
            titleError = null
        }

        // Validate ingredients (at least 1 with a name)
        val validIngredients = ingredients.filter { it.name.isNotBlank() }
        if (validIngredients.isEmpty()) {
            ingredientError = "Mindestens eine Zutat ist erforderlich"
            hasError = true
        } else {
            ingredientError = null
        }

        if (hasError) {
            scope.launch {
                snackbarHostState.showSnackbar("Bitte Eingaben korrigieren")
            }
            return
        }

        val recipe = Recipe(
            id = existingRecipe?.id ?: 0,
            title = trimmedTitle,
            description = description.ifBlank { null },
            ingredients = validIngredients.map {
                Ingredient(
                    name = it.name.trim(),
                    amount = it.amount.toDoubleOrNull(),
                    unit = it.unit.ifBlank { null }
                )
            },
            steps = steps.filter { it.isNotBlank() },
            servings = servings.toIntOrNull() ?: 1,
            prepTimeMinutes = prepTime.toIntOrNull(),
            cookTimeMinutes = cookTime.toIntOrNull(),
            nutrition = existingRecipe?.nutrition,
            categories = selectedCategories.toList(),
            tags = tags.toList(),
            notes = notes.map { Note(id = it.id, content = it.content, createdAt = it.createdAt) },
            imageRefs = existingRecipe?.imageRefs ?: emptyList(),
            titleImageRef = existingRecipe?.titleImageRef,
            source = source.ifBlank { null },
            isFavorite = existingRecipe?.isFavorite ?: false,
            isArchived = existingRecipe?.isArchived ?: false,
            cookedCount = existingRecipe?.cookedCount ?: 0,
            lastCookedAt = existingRecipe?.lastCookedAt,
            createdAt = existingRecipe?.createdAt ?: Instant.now(),
            updatedAt = Instant.now()
        )
        onSave(recipe)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditMode) "Rezept bearbeiten" else "Neues Rezept") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Zurück"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { validateAndSave() }) {
                        Icon(
                            imageVector = Icons.Filled.Save,
                            contentDescription = "Speichern"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Title field
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; titleError = null },
                label = { Text("Titel *") },
                isError = titleError != null,
                supportingText = titleError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Description
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Beschreibung") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            // Image picker section
            EditSectionHeader(title = "Bilder")
            FilledTonalButton(
                onClick = { imagePickerLauncher.launch("image/*") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = Icons.Filled.Image, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Bild hinzufügen")
            }

            // Ingredients section
            EditSectionHeader(title = "Zutaten *")
            if (ingredientError != null) {
                Text(
                    text = ingredientError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            ingredients.forEachIndexed { index, entry ->
                IngredientEditRow(
                    entry = entry,
                    onUpdate = { updated -> ingredients[index] = updated },
                    onRemove = { if (ingredients.size > 1) ingredients.removeAt(index) }
                )
            }
            TextButton(
                onClick = { ingredients.add(IngredientFormEntry("", "", "")) }
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Zutat hinzufügen")
            }

            // Servings
            OutlinedTextField(
                value = servings,
                onValueChange = { servings = it },
                label = { Text("Portionen") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Steps section
            EditSectionHeader(title = "Zubereitung")
            steps.forEachIndexed { index, step ->
                StepEditRow(
                    stepNumber = index + 1,
                    content = step,
                    onUpdate = { steps[index] = it },
                    onRemove = { if (steps.size > 1) steps.removeAt(index) }
                )
            }
            TextButton(
                onClick = { steps.add("") }
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Schritt hinzufügen")
            }

            // Prep/Cook time
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = prepTime,
                    onValueChange = { prepTime = it },
                    label = { Text("Vorbereitungszeit (Min.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = cookTime,
                    onValueChange = { cookTime = it },
                    label = { Text("Kochzeit (Min.)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            // Categories multi-select
            EditSectionHeader(title = "Kategorien")
            CategoryMultiSelect(
                allCategories = allCategories,
                selectedCategories = selectedCategories,
                onToggle = { category ->
                    if (selectedCategories.contains(category)) {
                        selectedCategories.remove(category)
                    } else {
                        selectedCategories.add(category)
                    }
                }
            )

            // Tags with autocomplete
            EditSectionHeader(title = "Tags")
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tags.forEach { tag ->
                    InputChip(
                        selected = true,
                        onClick = { tags.remove(tag) },
                        label = { Text(tag) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Tag entfernen",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
            // Tag input with autocomplete dropdown
            Column {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text("Tag hinzufügen") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownMenu(
                    expanded = tagSuggestions.isNotEmpty() && tagInput.isNotBlank(),
                    onDismissRequest = { tagSuggestions = emptyList() }
                ) {
                    tagSuggestions.forEach { suggestion ->
                        DropdownMenuItem(
                            text = { Text(suggestion) },
                            onClick = {
                                if (!tags.contains(suggestion)) {
                                    tags.add(suggestion)
                                }
                                tagInput = ""
                                tagSuggestions = emptyList()
                            }
                        )
                    }
                }
            }

            // Notes section
            EditSectionHeader(title = "Notizen")
            notes.forEachIndexed { index, note ->
                NoteEditCard(
                    note = note,
                    onUpdate = { newContent -> notes[index] = note.copy(content = newContent) },
                    onRemove = { notes.removeAt(index) }
                )
            }
            TextButton(
                onClick = {
                    notes.add(NoteFormEntry(id = 0, content = "", createdAt = Instant.now()))
                }
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Notiz hinzufügen")
            }

            // Source
            OutlinedTextField(
                value = source,
                onValueChange = { source = it },
                label = { Text("Quelle") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Save button at bottom
            Spacer(modifier = Modifier.height(8.dp))
            FilledTonalButton(
                onClick = { validateAndSave() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = Icons.Filled.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Speichern")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

// --- Helper composables and data classes ---

@Composable
private fun EditSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun IngredientEditRow(
    entry: IngredientFormEntry,
    onUpdate: (IngredientFormEntry) -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = entry.amount,
            onValueChange = { onUpdate(entry.copy(amount = it)) },
            label = { Text("Menge") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.width(80.dp)
        )
        OutlinedTextField(
            value = entry.unit,
            onValueChange = { onUpdate(entry.copy(unit = it)) },
            label = { Text("Einheit") },
            singleLine = true,
            modifier = Modifier.width(80.dp)
        )
        OutlinedTextField(
            value = entry.name,
            onValueChange = { onUpdate(entry.copy(name = it)) },
            label = { Text("Zutat") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "Zutat entfernen",
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun StepEditRow(
    stepNumber: Int,
    content: String,
    onUpdate: (String) -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "$stepNumber.",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(28.dp)
        )
        OutlinedTextField(
            value = content,
            onValueChange = onUpdate,
            label = { Text("Schritt $stepNumber") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onRemove,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "Schritt entfernen",
                tint = MaterialTheme.colorScheme.error
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryMultiSelect(
    allCategories: List<String>,
    selectedCategories: List<String>,
    onToggle: (String) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        allCategories.forEach { category ->
            val isSelected = selectedCategories.contains(category)
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggle(category) }
                )
                Text(
                    text = category,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun NoteEditCard(
    note: NoteFormEntry,
    onUpdate: (String) -> Unit,
    onRemove: () -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var noteError by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            OutlinedTextField(
                value = note.content,
                onValueChange = { newContent ->
                    // Validate: max 5000 chars (Requirement 12.4, 12.6)
                    if (newContent.length <= 5000) {
                        noteError = null
                        onUpdate(newContent)
                    } else {
                        noteError = "Maximal 5000 Zeichen"
                    }
                },
                label = { Text("Notiz") },
                isError = noteError != null,
                supportingText = noteError?.let { { Text(it) } },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = { showDeleteDialog = true }) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Notiz löschen",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Notiz löschen") },
            text = { Text("Möchten Sie diese Notiz wirklich löschen?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onRemove()
                }) {
                    Text("Löschen")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Abbrechen")
                }
            }
        )
    }
}

/**
 * Form entry for an ingredient being edited.
 */
data class IngredientFormEntry(
    val name: String,
    val amount: String,
    val unit: String
)

/**
 * Form entry for a note being edited.
 */
data class NoteFormEntry(
    val id: Long,
    val content: String,
    val createdAt: Instant
)
