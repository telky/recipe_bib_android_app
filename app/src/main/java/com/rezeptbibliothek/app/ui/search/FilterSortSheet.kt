package com.rezeptbibliothek.app.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.RecipeFilter
import com.rezeptbibliothek.app.domain.model.SortCriterion
import com.rezeptbibliothek.app.domain.model.SortDirection
import com.rezeptbibliothek.app.ui.components.EmptyState
import com.rezeptbibliothek.app.viewmodel.FilterViewModel

/**
 * Modal bottom sheet for filter and sort controls.
 *
 * Sections:
 * - Sort selector with criterion chips and direction toggle
 * - Filter sections: Difficulty, Favorites, Nutrition ranges, Time ranges
 * - Active filter count badge
 * - Reset button to clear all filters
 * - Empty state when no matches after filtering
 *
 * Category and tag filters require IDs; they are shown as toggleable chips
 * once the data is available from the ViewModel.
 *
 * @param viewModel The FilterViewModel managing filter/sort state
 * @param onDismiss Callback when the sheet is dismissed
 * @param categories Available categories as (id, name) pairs
 * @param tags Available tags as (id, name) pairs
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterSortSheet(
    viewModel: FilterViewModel,
    onDismiss: () -> Unit,
    categories: List<Pair<Long, String>> = emptyList(),
    tags: List<Pair<Long, String>> = emptyList(),
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
) {
    val activeFilters by viewModel.activeFilters.collectAsState()
    val filterCount by viewModel.filterCount.collectAsState()
    val currentSort by viewModel.currentSort.collectAsState()
    val sortDirection by viewModel.sortDirection.collectAsState()
    val filteredResults by viewModel.filteredResults.collectAsState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.testTag("filterSortSheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Header with filter count badge
            FilterSheetHeader(filterCount = filterCount)

            Spacer(modifier = Modifier.height(16.dp))

            // Sort section
            SortSection(
                currentSort = currentSort,
                sortDirection = sortDirection,
                onSortSelected = { viewModel.setSort(it) },
                onDirectionToggle = { viewModel.toggleSortDirection() }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // Difficulty filter
            DifficultyFilterSection(
                activeFilters = activeFilters,
                onFilterChange = { filter ->
                    // Remove existing difficulty filter and add new one
                    val existing = activeFilters.filterIsInstance<RecipeFilter.ByDifficulty>()
                    existing.forEach { viewModel.removeFilter(it) }
                    if (filter != null) {
                        viewModel.addFilter(filter)
                    }
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // Favorites filter
            FavoritesFilterSection(
                activeFilters = activeFilters,
                onToggle = { favoritesOnly ->
                    val existing = activeFilters.filterIsInstance<RecipeFilter.ByFavorites>()
                    existing.forEach { viewModel.removeFilter(it) }
                    if (favoritesOnly) {
                        viewModel.addFilter(RecipeFilter.ByFavorites(favoritesOnly = true))
                    }
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // Category filter
            if (categories.isNotEmpty()) {
                CategoryFilterSection(
                    categories = categories,
                    activeFilters = activeFilters,
                    onFilterChange = { selectedIds ->
                        val existing =
                            activeFilters.filterIsInstance<RecipeFilter.ByCategory>()
                        existing.forEach { viewModel.removeFilter(it) }
                        if (selectedIds.isNotEmpty()) {
                            viewModel.addFilter(RecipeFilter.ByCategory(selectedIds))
                        }
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            }

            // Tag filter
            if (tags.isNotEmpty()) {
                TagFilterSection(
                    tags = tags,
                    activeFilters = activeFilters,
                    onFilterChange = { selectedIds ->
                        val existing =
                            activeFilters.filterIsInstance<RecipeFilter.ByTags>()
                        existing.forEach { viewModel.removeFilter(it) }
                        if (selectedIds.isNotEmpty()) {
                            viewModel.addFilter(RecipeFilter.ByTags(selectedIds))
                        }
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            }

            // Nutrition range filters
            NutritionFilterSection(
                activeFilters = activeFilters,
                onCaloriesChange = { min, max ->
                    replaceFilter<RecipeFilter.ByCalories>(viewModel, activeFilters) {
                        if (min != null || max != null) RecipeFilter.ByCalories(min, max) else null
                    }
                },
                onProteinChange = { min, max ->
                    replaceFilter<RecipeFilter.ByProtein>(viewModel, activeFilters) {
                        if (min != null || max != null) RecipeFilter.ByProtein(min, max) else null
                    }
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // Time range filters
            TimeFilterSection(
                activeFilters = activeFilters,
                onCookTimeChange = { min, max ->
                    replaceFilter<RecipeFilter.ByCookingTime>(viewModel, activeFilters) {
                        if (min != null || max != null) RecipeFilter.ByCookingTime(min, max) else null
                    }
                },
                onPrepTimeChange = { min, max ->
                    replaceFilter<RecipeFilter.ByPrepTime>(viewModel, activeFilters) {
                        if (min != null || max != null) RecipeFilter.ByPrepTime(min, max) else null
                    }
                }
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            // Reset button
            OutlinedButton(
                onClick = { viewModel.clearFilters() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("resetFiltersButton"),
                enabled = filterCount > 0
            ) {
                Icon(
                    imageVector = Icons.Filled.FilterListOff,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Filter zurücksetzen")
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Empty state for no matches
            if (filterCount > 0 && filteredResults.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.FilterList,
                    title = "Keine Treffer",
                    subtitle = "Passe deine Filter an oder setze sie zurück.",
                    modifier = Modifier.height(200.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Header row showing "Filter & Sortierung" with active filter count badge.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheetHeader(filterCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Filter & Sortierung",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )

        if (filterCount > 0) {
            BadgedBox(
                badge = {
                    Badge {
                        Text(text = filterCount.toString())
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Filled.FilterList,
                    contentDescription = "$filterCount aktive Filter"
                )
            }
        }
    }
}

/**
 * Sort criterion chips with direction toggle button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SortSection(
    currentSort: SortCriterion,
    sortDirection: SortDirection,
    onSortSelected: (SortCriterion) -> Unit,
    onDirectionToggle: () -> Unit
) {
    Text(
        text = "Sortierung",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium
    )

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SortCriterion.entries.forEach { criterion ->
                FilterChip(
                    selected = criterion == currentSort,
                    onClick = { onSortSelected(criterion) },
                    label = { Text(text = criterion.displayName()) }
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Direction toggle
        IconButton(
            onClick = onDirectionToggle,
            modifier = Modifier.testTag("sortDirectionToggle")
        ) {
            Icon(
                imageVector = when (sortDirection) {
                    SortDirection.ASCENDING -> Icons.Filled.ArrowUpward
                    SortDirection.DESCENDING -> Icons.Filled.ArrowDownward
                },
                contentDescription = when (sortDirection) {
                    SortDirection.ASCENDING -> "Aufsteigend"
                    SortDirection.DESCENDING -> "Absteigend"
                }
            )
        }
    }
}

/**
 * Difficulty filter section with chips for each difficulty level.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DifficultyFilterSection(
    activeFilters: Set<RecipeFilter>,
    onFilterChange: (RecipeFilter.ByDifficulty?) -> Unit
) {
    val selectedDifficulties = activeFilters
        .filterIsInstance<RecipeFilter.ByDifficulty>()
        .flatMap { it.levels }
        .toSet()

    Text(
        text = "Schwierigkeit",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium
    )

    Spacer(modifier = Modifier.height(8.dp))

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Difficulty.entries.forEach { difficulty ->
            FilterChip(
                selected = difficulty in selectedDifficulties,
                onClick = {
                    val newSelection = if (difficulty in selectedDifficulties) {
                        selectedDifficulties - difficulty
                    } else {
                        selectedDifficulties + difficulty
                    }
                    onFilterChange(
                        if (newSelection.isNotEmpty()) {
                            RecipeFilter.ByDifficulty(newSelection)
                        } else {
                            null
                        }
                    )
                },
                label = { Text(text = difficulty.displayName()) }
            )
        }
    }
}

/**
 * Favorites-only toggle section.
 */
@Composable
private fun FavoritesFilterSection(
    activeFilters: Set<RecipeFilter>,
    onToggle: (Boolean) -> Unit
) {
    val isFavoritesActive = activeFilters
        .filterIsInstance<RecipeFilter.ByFavorites>()
        .any { it.favoritesOnly }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Nur Favoriten",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = isFavoritesActive,
            onClick = { onToggle(!isFavoritesActive) },
            label = {
                Text(text = if (isFavoritesActive) "Aktiv" else "Aus")
            }
        )
    }
}

/**
 * Category filter section with selectable chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryFilterSection(
    categories: List<Pair<Long, String>>,
    activeFilters: Set<RecipeFilter>,
    onFilterChange: (Set<Long>) -> Unit
) {
    val selectedIds = activeFilters
        .filterIsInstance<RecipeFilter.ByCategory>()
        .flatMap { it.categoryIds }
        .toSet()

    Text(
        text = "Kategorien",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium
    )

    Spacer(modifier = Modifier.height(8.dp))

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        categories.forEach { (id, name) ->
            FilterChip(
                selected = id in selectedIds,
                onClick = {
                    val newSelection = if (id in selectedIds) {
                        selectedIds - id
                    } else {
                        selectedIds + id
                    }
                    onFilterChange(newSelection)
                },
                label = { Text(text = name) }
            )
        }
    }
}

/**
 * Tag filter section with selectable chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagFilterSection(
    tags: List<Pair<Long, String>>,
    activeFilters: Set<RecipeFilter>,
    onFilterChange: (Set<Long>) -> Unit
) {
    val selectedIds = activeFilters
        .filterIsInstance<RecipeFilter.ByTags>()
        .flatMap { it.tagIds }
        .toSet()

    Text(
        text = "Tags",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium
    )

    Spacer(modifier = Modifier.height(8.dp))

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        tags.forEach { (id, name) ->
            FilterChip(
                selected = id in selectedIds,
                onClick = {
                    val newSelection = if (id in selectedIds) {
                        selectedIds - id
                    } else {
                        selectedIds + id
                    }
                    onFilterChange(newSelection)
                },
                label = { Text(text = name) }
            )
        }
    }
}

/**
 * Nutrition range filter section with sliders for calories and protein.
 */
@Composable
private fun NutritionFilterSection(
    activeFilters: Set<RecipeFilter>,
    onCaloriesChange: (Int?, Int?) -> Unit,
    onProteinChange: (Float?, Float?) -> Unit
) {
    Text(
        text = "Nährwerte",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium
    )

    Spacer(modifier = Modifier.height(8.dp))

    // Calories range (0–2000 kcal)
    val currentCalories = activeFilters.filterIsInstance<RecipeFilter.ByCalories>().firstOrNull()
    var caloriesRange by remember(currentCalories) {
        mutableStateOf(
            (currentCalories?.min?.toFloat() ?: 0f)..(currentCalories?.max?.toFloat() ?: 2000f)
        )
    }

    Text(
        text = "Kalorien: ${caloriesRange.start.toInt()} – ${caloriesRange.endInclusive.toInt()} kcal",
        style = MaterialTheme.typography.bodySmall
    )
    RangeSlider(
        value = caloriesRange,
        onValueChange = { caloriesRange = it },
        onValueChangeFinished = {
            val min = if (caloriesRange.start.toInt() == 0) null else caloriesRange.start.toInt()
            val max = if (caloriesRange.endInclusive.toInt() == 2000) null else caloriesRange.endInclusive.toInt()
            onCaloriesChange(min, max)
        },
        valueRange = 0f..2000f,
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(8.dp))

    // Protein range (0–200 g)
    val currentProtein = activeFilters.filterIsInstance<RecipeFilter.ByProtein>().firstOrNull()
    var proteinRange by remember(currentProtein) {
        mutableStateOf(
            (currentProtein?.min ?: 0f)..(currentProtein?.max ?: 200f)
        )
    }

    Text(
        text = "Protein: ${proteinRange.start.toInt()} – ${proteinRange.endInclusive.toInt()} g",
        style = MaterialTheme.typography.bodySmall
    )
    RangeSlider(
        value = proteinRange,
        onValueChange = { proteinRange = it },
        onValueChangeFinished = {
            val min = if (proteinRange.start == 0f) null else proteinRange.start
            val max = if (proteinRange.endInclusive == 200f) null else proteinRange.endInclusive
            onProteinChange(min, max)
        },
        valueRange = 0f..200f,
        modifier = Modifier.fillMaxWidth()
    )
}

/**
 * Time range filter section with sliders for cooking time and prep time.
 */
@Composable
private fun TimeFilterSection(
    activeFilters: Set<RecipeFilter>,
    onCookTimeChange: (Int?, Int?) -> Unit,
    onPrepTimeChange: (Int?, Int?) -> Unit
) {
    Text(
        text = "Zeitangaben",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium
    )

    Spacer(modifier = Modifier.height(8.dp))

    // Cook time range (0–300 min)
    val currentCookTime = activeFilters.filterIsInstance<RecipeFilter.ByCookingTime>().firstOrNull()
    var cookTimeRange by remember(currentCookTime) {
        mutableStateOf(
            (currentCookTime?.min?.toFloat() ?: 0f)..(currentCookTime?.max?.toFloat() ?: 300f)
        )
    }

    Text(
        text = "Kochzeit: ${cookTimeRange.start.toInt()} – ${cookTimeRange.endInclusive.toInt()} Min.",
        style = MaterialTheme.typography.bodySmall
    )
    RangeSlider(
        value = cookTimeRange,
        onValueChange = { cookTimeRange = it },
        onValueChangeFinished = {
            val min = if (cookTimeRange.start.toInt() == 0) null else cookTimeRange.start.toInt()
            val max = if (cookTimeRange.endInclusive.toInt() == 300) null else cookTimeRange.endInclusive.toInt()
            onCookTimeChange(min, max)
        },
        valueRange = 0f..300f,
        modifier = Modifier.fillMaxWidth()
    )

    Spacer(modifier = Modifier.height(8.dp))

    // Prep time range (0–300 min)
    val currentPrepTime = activeFilters.filterIsInstance<RecipeFilter.ByPrepTime>().firstOrNull()
    var prepTimeRange by remember(currentPrepTime) {
        mutableStateOf(
            (currentPrepTime?.min?.toFloat() ?: 0f)..(currentPrepTime?.max?.toFloat() ?: 300f)
        )
    }

    Text(
        text = "Vorbereitungszeit: ${prepTimeRange.start.toInt()} – ${prepTimeRange.endInclusive.toInt()} Min.",
        style = MaterialTheme.typography.bodySmall
    )
    RangeSlider(
        value = prepTimeRange,
        onValueChange = { prepTimeRange = it },
        onValueChangeFinished = {
            val min = if (prepTimeRange.start.toInt() == 0) null else prepTimeRange.start.toInt()
            val max = if (prepTimeRange.endInclusive.toInt() == 300) null else prepTimeRange.endInclusive.toInt()
            onPrepTimeChange(min, max)
        },
        valueRange = 0f..300f,
        modifier = Modifier.fillMaxWidth()
    )
}

// --- Extension functions for display names ---

/**
 * Returns the German display name for a [SortCriterion].
 */
private fun SortCriterion.displayName(): String = when (this) {
    SortCriterion.TITLE -> "Titel"
    SortCriterion.NEWEST_ADDED -> "Neueste"
    SortCriterion.OLDEST_ADDED -> "Älteste"
    SortCriterion.COOKING_TIME -> "Kochzeit"
    SortCriterion.PROTEIN -> "Protein"
    SortCriterion.CALORIES -> "Kalorien"
    SortCriterion.RATING -> "Bewertung"
    SortCriterion.FREQUENCY_COOKED -> "Häufigkeit"
}

/**
 * Returns the German display name for a [Difficulty].
 */
private fun Difficulty.displayName(): String = when (this) {
    Difficulty.EASY -> "Einfach"
    Difficulty.MEDIUM -> "Mittel"
    Difficulty.HARD -> "Schwer"
}

/**
 * Helper to replace a filter type in the active filter set.
 */
private inline fun <reified T : RecipeFilter> replaceFilter(
    viewModel: FilterViewModel,
    activeFilters: Set<RecipeFilter>,
    newFilter: () -> T?
) {
    val existing = activeFilters.filterIsInstance<T>()
    existing.forEach { viewModel.removeFilter(it) }
    newFilter()?.let { viewModel.addFilter(it) }
}
