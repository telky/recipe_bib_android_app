package com.rezeptbibliothek.app.ui.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe route definitions for Compose Navigation.
 * Uses kotlinx.serialization annotations for type-safe argument passing (Navigation 2.8+).
 */

@Serializable
object HomeRoute

@Serializable
object SearchRoute

@Serializable
data class RecipeDetailRoute(val recipeId: Long)

@Serializable
data class RecipeEditRoute(val recipeId: Long? = null)

@Serializable
object ShoppingListRoute

@Serializable
object ImportRoute

@Serializable
object ExportRoute

@Serializable
object SettingsRoute
