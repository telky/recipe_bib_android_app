package com.rezeptbibliothek.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezeptbibliothek.app.domain.CategoryRepository
import com.rezeptbibliothek.app.domain.RecipeRepository
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import javax.inject.Inject

/**
 * UI state representing the home screen content.
 */
data class HomeUiState(
    val categories: List<String> = emptyList(),
    val favorites: List<RecipeSummary> = emptyList(),
    val recentlyAdded: List<RecipeSummary> = emptyList(),
    val recentlyCooked: List<RecipeSummary> = emptyList(),
    val recommended: List<RecipeSummary> = emptyList(),
    val isEmpty: Boolean = true
)

/**
 * ViewModel for the home screen.
 *
 * Exposes a [HomeUiState] via [StateFlow] containing the categories, favorites,
 * recently added, recently cooked, and recommended recipe sections.
 * The recommended section selects up to 5 random recipes from the categories
 * the user has cooked most frequently.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val recipeRepository: RecipeRepository,
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        observeHomeData()
    }

    private fun observeHomeData() {
        // Combine all flows contributing to the home screen state
        combine(
            categoryRepository.observeAll().map { entities ->
                entities.map { it.name }
            },
            recipeRepository.observeFavorites().map { it.take(10) },
            recipeRepository.observeAll().map { it.take(10) },
            recipeRepository.observeAll().map { recipes ->
                recipes
                    .filter { it.lastCookedAt != null }
                    .sortedByDescending { it.lastCookedAt }
                    .take(10)
            },
            recipeRepository.observeAll()
        ) { categories, favorites, recentlyAdded, recentlyCooked, allRecipes ->
            val recommended = computeRecommended(allRecipes)
            val isEmpty = categories.isEmpty() &&
                favorites.isEmpty() &&
                recentlyAdded.isEmpty() &&
                recentlyCooked.isEmpty() &&
                recommended.isEmpty()

            HomeUiState(
                categories = categories,
                favorites = favorites,
                recentlyAdded = recentlyAdded,
                recentlyCooked = recentlyCooked,
                recommended = recommended,
                isEmpty = isEmpty
            )
        }
            .onEach { state -> _uiState.value = state }
            .launchIn(viewModelScope)
    }

    /**
     * Computes up to 5 recommended recipes by:
     * 1. Finding the categories with the highest total cooked count
     * 2. Randomly selecting up to 5 recipes from those categories
     */
    private fun computeRecommended(allRecipes: List<RecipeSummary>): List<RecipeSummary> {
        if (allRecipes.isEmpty()) return emptyList()

        // Count total cooked across recipes per category
        val categoryCookedCounts = mutableMapOf<String, Int>()
        allRecipes.forEach { recipe ->
            recipe.categories.forEach { category ->
                categoryCookedCounts[category] =
                    (categoryCookedCounts[category] ?: 0) + recipe.cookedCount
            }
        }

        if (categoryCookedCounts.isEmpty() || categoryCookedCounts.values.all { it == 0 }) {
            return emptyList()
        }

        // Get the top categories by cooked count
        val topCategories = categoryCookedCounts.entries
            .filter { it.value > 0 }
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key }
            .toSet()

        // Collect recipes belonging to the top-cooked categories
        val candidateRecipes = allRecipes
            .filter { recipe -> recipe.categories.any { it in topCategories } }
            .distinctBy { it.id }

        // Randomly select up to 5
        return candidateRecipes.shuffled().take(5)
    }
}
