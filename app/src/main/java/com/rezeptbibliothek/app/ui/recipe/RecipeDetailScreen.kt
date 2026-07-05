package com.rezeptbibliothek.app.ui.recipe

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.rezeptbibliothek.app.domain.model.Note
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.ui.components.IngredientRow
import com.rezeptbibliothek.app.ui.components.NutritionBadge
import com.rezeptbibliothek.app.viewmodel.RecipeViewModel
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Recipe detail screen displaying all recipe fields in order:
 * title, image, description, ingredients, portions, steps, nutrition,
 * categories, tags, notes, source.
 *
 * Hides null/empty fields without layout gaps.
 * Shows placeholder for missing images (Coil).
 * Enables screen wake lock (max 2 hours).
 * Shows last cooked date and cooked count.
 *
 * Requirements: 9.1, 9.2, 9.3, 9.4, 15.4
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailScreen(
    viewModel: RecipeViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToEdit: (Long) -> Unit
) {
    val recipe by viewModel.recipe.collectAsState()
    val scaledIngredients by viewModel.scaledIngredients.collectAsState()
    val currentPortions by viewModel.currentPortions.collectAsState()
    val isWakeLockActive by viewModel.isWakeLockActive.collectAsState()
    val error by viewModel.error.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    // Manage wake lock via KeepScreenOn flag on the view (Requirement 9.3)
    val view = LocalView.current
    DisposableEffect(isWakeLockActive) {
        view.keepScreenOn = isWakeLockActive
        onDispose {
            view.keepScreenOn = false
        }
    }

    // Activate wake lock when entering the screen
    LaunchedEffect(Unit) {
        viewModel.setWakeLock(true)
    }

    // Show errors as snackbar
    LaunchedEffect(error) {
        error?.let {
            snackbarHostState.showSnackbar(it)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(recipe?.title ?: "Rezept") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Zurück"
                        )
                    }
                },
                actions = {
                    recipe?.let { r ->
                        IconButton(
                            onClick = { viewModel.toggleFavorite() },
                            modifier = Modifier.semantics {
                                contentDescription = if (r.isFavorite) {
                                    "Aus Favoriten entfernen"
                                } else {
                                    "Zu Favoriten hinzufügen"
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (r.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null,
                                tint = if (r.isFavorite) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onNavigateToEdit(r.id) }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Rezept bearbeiten"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        val currentRecipe = recipe
        if (currentRecipe == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text("Rezept wird geladen...")
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
        ) {
            // Image section
            RecipeImageSection(imageRef = currentRecipe.titleImageRef)

            // Description
            if (!currentRecipe.description.isNullOrBlank()) {
                SectionContent {
                    Text(
                        text = currentRecipe.description,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // Ingredients with portion scaling
            if (scaledIngredients.isNotEmpty()) {
                SectionHeader(title = "Zutaten")
                PortionScalingSection(
                    currentPortions = currentPortions,
                    originalPortions = currentRecipe.servings,
                    onPortionChange = { viewModel.setPortions(it) }
                )
                scaledIngredients.forEach { ingredient ->
                    IngredientRow(
                        name = ingredient.name,
                        amount = ingredient.amount,
                        unit = ingredient.unit
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Steps
            if (currentRecipe.steps.isNotEmpty()) {
                SectionHeader(title = "Zubereitung")
                currentRecipe.steps.forEachIndexed { index, step ->
                    StepRow(stepNumber = index + 1, content = step)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Nutrition
            val nutrition = currentRecipe.nutrition
            if (nutrition != null && hasAnyNutritionValue(nutrition)) {
                SectionHeader(title = "Nährwerte (pro Portion)")
                NutritionSection(nutrition = nutrition)
            }

            // Categories
            if (currentRecipe.categories.isNotEmpty()) {
                SectionHeader(title = "Kategorien")
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currentRecipe.categories.forEach { category ->
                        AssistChip(
                            onClick = {},
                            label = { Text(category) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Tags
            if (currentRecipe.tags.isNotEmpty()) {
                SectionHeader(title = "Tags")
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    currentRecipe.tags.forEach { tag ->
                        AssistChip(
                            onClick = {},
                            label = { Text("#$tag") }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Notes
            if (currentRecipe.notes.isNotEmpty()) {
                SectionHeader(title = "Notizen")
                currentRecipe.notes.forEach { note ->
                    NoteCard(note = note)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Source
            if (!currentRecipe.source.isNullOrBlank()) {
                SectionHeader(title = "Quelle")
                Text(
                    text = currentRecipe.source,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Cooking statistics (Requirement 15.4)
            CookingStatsSection(
                cookedCount = currentRecipe.cookedCount,
                lastCookedAt = currentRecipe.lastCookedAt,
                onMarkCooked = { viewModel.markCooked() }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RecipeImageSection(imageRef: String?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
            .clip(MaterialTheme.shapes.medium),
        contentAlignment = Alignment.Center
    ) {
        if (imageRef != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(imageRef)
                    .crossfade(true)
                    .build(),
                contentDescription = "Rezeptbild",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Restaurant,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Kein Bild vorhanden",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun SectionContent(content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        content()
    }
}

@Composable
private fun StepRow(stepNumber: Int, content: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "$stepNumber.",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(32.dp)
        )
        Text(
            text = content,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NutritionSection(nutrition: NutritionValues) {
    FlowRow(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        nutrition.caloriesKcal?.let { NutritionBadge(value = it, unit = " kcal", label = "Kalorien") }
        nutrition.proteinGrams?.let { NutritionBadge(value = it, unit = "g", label = "Protein") }
        nutrition.fatGrams?.let { NutritionBadge(value = it, unit = "g", label = "Fett") }
        nutrition.carbsGrams?.let { NutritionBadge(value = it, unit = "g", label = "Kohlenhydrate") }
    }
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun NoteCard(note: Note) {
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.GERMAN)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = note.createdAt
                    .atZone(ZoneId.systemDefault())
                    .format(dateFormatter),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = note.content,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun CookingStatsSection(
    cookedCount: Int,
    lastCookedAt: java.time.Instant?,
    onMarkCooked: () -> Unit
) {
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMAN)
    }

    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Gekocht: $cookedCount mal",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                if (lastCookedAt != null) {
                    Text(
                        text = "Zuletzt: ${lastCookedAt.atZone(ZoneId.systemDefault()).format(dateFormatter)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            androidx.compose.material3.FilledTonalButton(onClick = onMarkCooked) {
                Text("Als gekocht markieren")
            }
        }
    }
}

private fun hasAnyNutritionValue(nutrition: NutritionValues): Boolean {
    return nutrition.caloriesKcal != null ||
            nutrition.proteinGrams != null ||
            nutrition.fatGrams != null ||
            nutrition.carbsGrams != null
}
