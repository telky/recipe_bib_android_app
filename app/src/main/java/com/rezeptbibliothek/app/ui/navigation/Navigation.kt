package com.rezeptbibliothek.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.rezeptbibliothek.app.ui.home.HomeScreen
import com.rezeptbibliothek.app.ui.recipe.RecipeDetailScreen
import com.rezeptbibliothek.app.ui.search.SearchScreen
import com.rezeptbibliothek.app.viewmodel.RecipeViewModel

/**
 * Main navigation host for Meine Rezeptbibliothek.
 * Sets up all routes and wraps content in a Scaffold with bottom navigation.
 * Bottom navigation is positioned in the lower third for one-handed use.
 *
 * Connects ViewModels to UI screens via Compose Navigation (Requirement 20.1, 20.2).
 */
@Composable
fun RezeptbibliothekNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // Show bottom bar only on top-level destinations
    val showBottomBar = currentDestination?.let { dest ->
        dest.hasRoute(HomeRoute::class) ||
            dest.hasRoute(SearchRoute::class) ||
            dest.hasRoute(ShoppingListRoute::class) ||
            dest.hasRoute(SettingsRoute::class)
    } ?: true

    Scaffold(
        modifier = modifier,
        bottomBar = {
            if (showBottomBar) {
                BottomNavBar(navController = navController)
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.padding(innerPadding)
        ) {
            // Top-level destinations (shown in bottom nav)
            composable<HomeRoute> {
                HomeScreen(
                    onRecipeClick = { recipeId ->
                        navController.navigate(RecipeDetailRoute(recipeId))
                    },
                    onSearchClick = {
                        navController.navigate(SearchRoute)
                    },
                    onCategoryClick = { /* Navigate to filtered search by category */ }
                )
            }

            composable<SearchRoute> {
                SearchScreen(
                    onRecipeClick = { recipeId ->
                        navController.navigate(RecipeDetailRoute(recipeId))
                    }
                )
            }

            composable<ShoppingListRoute> {
                // ShoppingListScreen not yet implemented (task 21.1)
                // Wired via ViewModel for when the screen is created
                PlaceholderScreen(title = "Einkaufsliste")
            }

            composable<SettingsRoute> {
                // SettingsScreen not yet implemented
                PlaceholderScreen(title = "Einstellungen")
            }

            // Detail destinations (no bottom nav)
            composable<RecipeDetailRoute> { backStackEntry ->
                val recipeViewModel: RecipeViewModel = hiltViewModel()
                RecipeDetailScreen(
                    viewModel = recipeViewModel,
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToEdit = { recipeId ->
                        navController.navigate(RecipeEditRoute(recipeId))
                    }
                )
            }

            composable<RecipeEditRoute> { backStackEntry ->
                val route = backStackEntry.toRoute<RecipeEditRoute>()
                val title = if (route.recipeId != null) {
                    "Rezept bearbeiten #${route.recipeId}"
                } else {
                    "Neues Rezept"
                }
                // RecipeEditScreen requires data from ViewModel — placeholder until full wiring
                PlaceholderScreen(title = title)
            }

            composable<ImportRoute> {
                // ImportScreen not yet implemented (task 20.1)
                PlaceholderScreen(title = "Import")
            }

            composable<ExportRoute> {
                // ExportScreen not yet implemented (task 20.2)
                PlaceholderScreen(title = "Export")
            }
        }
    }
}

/**
 * Temporary placeholder screen displayed until actual screen composables are implemented.
 * Used for screens that haven't been built yet (ShoppingList, Settings, Import, Export, RecipeEdit).
 */
@Composable
private fun PlaceholderScreen(title: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(text = title)
    }
}
