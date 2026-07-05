package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.data.local.entity.IngredientEntity
import com.rezeptbibliothek.app.data.local.entity.NoteEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeImageEntity
import com.rezeptbibliothek.app.data.local.entity.StepEntity
import com.rezeptbibliothek.app.data.local.entity.TagEntity
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import java.time.Instant

/**
 * Extension functions for bidirectional mapping between RecipeEntity and domain models.
 */

/**
 * Maps a [RecipeEntity] to the domain [Recipe] model, combining all related entities.
 */
fun RecipeEntity.toDomain(
    ingredients: List<IngredientEntity>,
    steps: List<StepEntity>,
    categories: List<CategoryEntity>,
    tags: List<TagEntity>,
    notes: List<NoteEntity>,
    images: List<RecipeImageEntity>
): Recipe = Recipe(
    id = id,
    title = title,
    description = description,
    ingredients = ingredients.sortedBy { it.sortOrder }.map { it.toDomain() },
    steps = steps.sortedBy { it.sortOrder }.map { it.content },
    servings = servings,
    prepTimeMinutes = prepTimeMinutes,
    cookTimeMinutes = cookTimeMinutes,
    difficulty = difficulty?.toDifficulty(),
    nutrition = toNutritionValues(),
    categories = categories.map { it.toName() },
    tags = tags.map { it.toName() },
    notes = notes.map { it.toDomain() },
    imageRefs = images.sortedBy { it.sortOrder }.map { it.filePath },
    titleImageRef = titleImageRef,
    source = source,
    isFavorite = isFavorite,
    isArchived = isArchived,
    cookedCount = cookedCount,
    lastCookedAt = lastCookedAt?.let { Instant.ofEpochMilli(it) },
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt)
)

/**
 * Maps a domain [Recipe] to a [RecipeEntity] for database storage.
 */
fun Recipe.toEntity(): RecipeEntity = RecipeEntity(
    id = id,
    title = title,
    description = description,
    servings = servings,
    prepTimeMinutes = prepTimeMinutes,
    cookTimeMinutes = cookTimeMinutes,
    difficulty = difficulty?.toEntityString(),
    caloriesKcal = nutrition?.caloriesKcal,
    proteinGrams = nutrition?.proteinGrams,
    fatGrams = nutrition?.fatGrams,
    carbsGrams = nutrition?.carbsGrams,
    titleImageRef = titleImageRef,
    source = source,
    isFavorite = isFavorite,
    isArchived = isArchived,
    cookedCount = cookedCount,
    lastCookedAt = lastCookedAt?.toEpochMilli(),
    createdAt = createdAt.toEpochMilli(),
    updatedAt = updatedAt.toEpochMilli()
)

/**
 * Maps a [RecipeEntity] to a lightweight [RecipeSummary] for list views.
 */
fun RecipeEntity.toSummary(categories: List<CategoryEntity>): RecipeSummary = RecipeSummary(
    id = id,
    title = title,
    titleImageRef = titleImageRef,
    isFavorite = isFavorite,
    categories = categories.map { it.toName() },
    difficulty = difficulty?.toDifficulty(),
    cookTimeMinutes = cookTimeMinutes,
    prepTimeMinutes = prepTimeMinutes,
    proteinGrams = proteinGrams,
    caloriesKcal = caloriesKcal,
    cookedCount = cookedCount,
    lastCookedAt = lastCookedAt?.let { Instant.ofEpochMilli(it) },
    createdAt = Instant.ofEpochMilli(createdAt),
    isArchived = isArchived
)

/**
 * Converts the nutrition fields in a [RecipeEntity] to a [NutritionValues] domain model.
 * Returns null if all four nutrition fields are null.
 */
private fun RecipeEntity.toNutritionValues(): NutritionValues? {
    if (caloriesKcal == null && proteinGrams == null && fatGrams == null && carbsGrams == null) {
        return null
    }
    return NutritionValues(
        caloriesKcal = caloriesKcal,
        proteinGrams = proteinGrams,
        fatGrams = fatGrams,
        carbsGrams = carbsGrams
    )
}

/**
 * Converts a lowercase difficulty string to the [Difficulty] enum.
 * Returns null if the string doesn't match any known value.
 */
private fun String.toDifficulty(): Difficulty? = when (this.lowercase()) {
    "easy" -> Difficulty.EASY
    "medium" -> Difficulty.MEDIUM
    "hard" -> Difficulty.HARD
    else -> null
}

/**
 * Converts a [Difficulty] enum to its lowercase string representation for entity storage.
 */
private fun Difficulty.toEntityString(): String = when (this) {
    Difficulty.EASY -> "easy"
    Difficulty.MEDIUM -> "medium"
    Difficulty.HARD -> "hard"
}
