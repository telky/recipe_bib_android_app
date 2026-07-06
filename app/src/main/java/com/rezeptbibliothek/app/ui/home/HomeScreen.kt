package com.rezeptbibliothek.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import com.rezeptbibliothek.app.ui.components.EmptyState
import com.rezeptbibliothek.app.ui.components.RecipeCard
import com.rezeptbibliothek.app.viewmodel.HomeViewModel

/**
 * Home screen composable displaying recipe overview sections.
 *
 * Sections shown:
 * - Search field (clickable, navigates to search)
 * - Category chips (horizontal scroll)
 * - Favoriten (max 10, horizontal scroll)
 * - Kürzlich hinzugefügt (max 10, horizontal scroll)
 * - Kürzlich gekocht (max 10, horizontal scroll)
 * - Empfohlen (max 5, horizontal scroll)
 *
 * Empty sections are hidden. If all sections are empty, an [EmptyState] is shown.
 *
 * @param onRecipeClick Callback when a recipe card is tapped, provides the recipe ID
 * @param onSearchClick Callback when the search field is tapped
 * @param onCategoryClick Callback when a category chip is tapped, provides the category name
 * @param viewModel The HomeViewModel (injected via Hilt)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onRecipeClick: (Long) -> Unit,
    onSearchClick: () -> Unit,
    onCategoryClick: (String) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    if (uiState.isEmpty) {
        EmptyState(
            icon = Icons.AutoMirrored.Filled.MenuBook,
            title = "Keine Rezepte vorhanden",
            subtitle = "Füge dein erstes Rezept hinzu, um loszulegen."
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp)
    ) {
        // Search field (clickable, navigates to search screen)
        SearchField(
            onClick = onSearchClick,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Categories section
        if (uiState.categories.isNotEmpty()) {
            SectionHeader(
                title = "Kategorien",
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            CategoryChipRow(
                categories = uiState.categories,
                onCategoryClick = onCategoryClick
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Favorites section
        if (uiState.favorites.isNotEmpty()) {
            RecipeSection(
                title = "Favoriten",
                recipes = uiState.favorites,
                onRecipeClick = onRecipeClick
            )
        }

        // Recently added section
        if (uiState.recentlyAdded.isNotEmpty()) {
            RecipeSection(
                title = "Kürzlich hinzugefügt",
                recipes = uiState.recentlyAdded,
                onRecipeClick = onRecipeClick
            )
        }

        // Recently cooked section
        if (uiState.recentlyCooked.isNotEmpty()) {
            RecipeSection(
                title = "Kürzlich gekocht",
                recipes = uiState.recentlyCooked,
                onRecipeClick = onRecipeClick
            )
        }

        // Recommended section
        if (uiState.recommended.isNotEmpty()) {
            RecipeSection(
                title = "Empfohlen",
                recipes = uiState.recommended,
                onRecipeClick = onRecipeClick
            )
        }
    }
}

/**
 * Clickable search field that navigates to the search screen on tap.
 * This is a read-only text field styled as a search input.
 */
@Composable
private fun SearchField(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = "",
        onValueChange = {},
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        enabled = false,
        readOnly = true,
        placeholder = {
            Text(text = "Rezepte suchen...")
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "Suche"
            )
        },
        colors = OutlinedTextFieldDefaults.colors(
            disabledTextColor = MaterialTheme.colorScheme.onSurface,
            disabledBorderColor = MaterialTheme.colorScheme.outline,
            disabledPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        singleLine = true
    )
}

/**
 * Section header with a title styled as title medium.
 */
@Composable
private fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    )
}

/**
 * Horizontal scrollable row of category filter chips.
 */
@Composable
private fun CategoryChipRow(
    categories: List<String>,
    onCategoryClick: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(categories) { category ->
            FilterChip(
                selected = false,
                onClick = { onCategoryClick(category) },
                label = { Text(text = category) }
            )
        }
    }
}

/**
 * A labeled horizontal recipe section with a title and a scrollable row of recipe cards.
 */
@Composable
private fun RecipeSection(
    title: String,
    recipes: List<RecipeSummary>,
    onRecipeClick: (Long) -> Unit
) {
    SectionHeader(
        title = title,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
    Spacer(modifier = Modifier.height(8.dp))
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(recipes, key = { it.id }) { recipe ->
            RecipeCard(
                title = recipe.title,
                imageRef = recipe.titleImageRef,
                categories = recipe.categories,
                isFavorite = recipe.isFavorite,
                onFavoriteClick = { /* Handled in detail view */ },
                onClick = { onRecipeClick(recipe.id) },
                modifier = Modifier.width(220.dp)
            )
        }
    }
    Spacer(modifier = Modifier.height(16.dp))
}
