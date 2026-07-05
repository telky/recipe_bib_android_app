package com.rezeptbibliothek.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rezeptbibliothek.app.ui.components.EmptyState
import com.rezeptbibliothek.app.ui.components.RecipeCard
import com.rezeptbibliothek.app.viewmodel.SearchViewModel

/**
 * Search screen with a live search field and results list.
 *
 * Behavior:
 * - Displays a search TextField at the top with a search icon
 * - Results appear in a LazyColumn when query ≥ 2 characters
 * - Shows EmptyState when query ≥ 2 characters but no results found
 * - Shows nothing (only the field) when query < 2 characters
 * - Debounced at 300ms via [SearchViewModel]
 * - Results ordered by relevance (title > ingredients > description)
 *
 * @param onRecipeClick Callback when a recipe result is tapped
 * @param viewModel The SearchViewModel (Hilt-injected)
 */
@Composable
fun SearchScreen(
    onRecipeClick: (Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val query by viewModel.query.collectAsState()
    val results by viewModel.searchResults.collectAsState()
    val isEmpty by viewModel.isEmpty.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 16.dp)
    ) {
        // Search field
        SearchInputField(
            query = query,
            onQueryChange = { viewModel.setQuery(it) },
            onClear = { viewModel.setQuery("") },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        // Results or empty state
        when {
            isEmpty -> {
                EmptyState(
                    icon = Icons.Filled.SearchOff,
                    title = "Keine Ergebnisse",
                    subtitle = "Versuche einen anderen Suchbegriff."
                )
            }
            results.isNotEmpty() -> {
                LazyColumn(
                    contentPadding = PaddingValues(
                        horizontal = 16.dp,
                        vertical = 12.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("searchResultsList")
                ) {
                    items(results, key = { it.id }) { recipe ->
                        RecipeCard(
                            title = recipe.title,
                            imageRef = recipe.titleImageRef,
                            categories = recipe.categories,
                            isFavorite = recipe.isFavorite,
                            onFavoriteClick = { /* Handled in detail view */ },
                            onClick = { onRecipeClick(recipe.id) }
                        )
                    }
                }
            }
            // query < 2 chars: show nothing below the field
        }
    }
}

/**
 * Search text input field with a search leading icon and clear trailing icon.
 *
 * @param query Current query text
 * @param onQueryChange Callback when the query text changes
 * @param onClear Callback when the clear button is tapped
 * @param modifier Optional modifier
 */
@Composable
private fun SearchInputField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.testTag("searchInputField"),
        placeholder = { Text(text = "Rezepte suchen...") },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "Suche"
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Filled.Clear,
                        contentDescription = "Suche leeren"
                    )
                }
            }
        },
        singleLine = true
    )
}
