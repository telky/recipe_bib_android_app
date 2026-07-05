package com.rezeptbibliothek.app.export

import com.rezeptbibliothek.app.domain.ExportEngine
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.ExportFormat
import com.rezeptbibliothek.app.domain.model.ExportResult
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of [ExportEngine] supporting JSON, Markdown, PDF, and plain text export,
 * including batch export of up to 50 recipes.
 */
@Singleton
class ExportEngineImpl @Inject constructor(
    private val pdfGenerator: PdfGenerator
) : ExportEngine {

    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        .withZone(ZoneId.systemDefault())

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    // region JSON Export

    override suspend fun exportToJson(recipe: Recipe): String {
        return json.encodeToString(recipe)
    }

    // endregion

    // region Markdown Export

    override suspend fun exportToMarkdown(recipe: Recipe): String {
        return buildString {
            // Title
            appendLine("# ${recipe.title}")

            // Description
            if (!recipe.description.isNullOrBlank()) {
                appendLine()
                appendLine(recipe.description)
            }

            // Ingredients
            if (recipe.ingredients.isNotEmpty()) {
                appendLine()
                appendLine("## Zutaten (${recipe.servings} Portionen)")
                appendLine()
                recipe.ingredients.forEach { ingredient ->
                    appendLine("- ${formatIngredient(ingredient)}")
                }
            }

            // Steps
            if (recipe.steps.isNotEmpty()) {
                appendLine()
                appendLine("## Zubereitung")
                appendLine()
                recipe.steps.forEachIndexed { index, step ->
                    appendLine("${index + 1}. $step")
                }
            }

            // Nutrition
            recipe.nutrition?.let { nutrition ->
                if (hasAnyNutritionValue(nutrition)) {
                    appendLine()
                    appendLine("## Nährwerte (pro Portion)")
                    appendLine()
                    nutrition.caloriesKcal?.let { appendLine("- Kalorien: ${formatAmount(it)} kcal") }
                    nutrition.proteinGrams?.let { appendLine("- Protein: ${formatAmount(it)} g") }
                    nutrition.fatGrams?.let { appendLine("- Fett: ${formatAmount(it)} g") }
                    nutrition.carbsGrams?.let { appendLine("- Kohlenhydrate: ${formatAmount(it)} g") }
                }
            }

            // Information
            if (recipe.prepTimeMinutes != null || recipe.cookTimeMinutes != null || recipe.difficulty != null) {
                appendLine()
                appendLine("## Informationen")
                appendLine()
                recipe.prepTimeMinutes?.let { appendLine("- Zubereitungszeit: $it Min.") }
                recipe.cookTimeMinutes?.let { appendLine("- Kochzeit: $it Min.") }
                recipe.difficulty?.let { appendLine("- Schwierigkeit: ${formatDifficulty(it)}") }
            }

            // Categories
            if (recipe.categories.isNotEmpty()) {
                appendLine()
                appendLine("## Kategorien")
                appendLine()
                appendLine(recipe.categories.joinToString(", "))
            }

            // Tags
            if (recipe.tags.isNotEmpty()) {
                appendLine()
                appendLine("## Tags")
                appendLine()
                appendLine(recipe.tags.joinToString(", "))
            }

            // Notes
            if (recipe.notes.isNotEmpty()) {
                appendLine()
                appendLine("## Notizen")
                recipe.notes.forEach { note ->
                    val dateStr = dateFormatter.format(note.createdAt)
                    appendLine()
                    appendLine("### $dateStr")
                    appendLine(note.content)
                }
            }
        }.trimEnd() + "\n"
    }

    // endregion

    // region Plain Text Export

    override suspend fun exportToText(recipe: Recipe): String {
        return buildString {
            // Title with underline
            appendLine(recipe.title)
            appendLine("=".repeat(recipe.title.length))

            // Description
            if (!recipe.description.isNullOrBlank()) {
                appendLine()
                appendLine(recipe.description)
            }

            // Ingredients
            if (recipe.ingredients.isNotEmpty()) {
                appendLine()
                appendLine("Zutaten (${recipe.servings} Portionen):")
                recipe.ingredients.forEach { ingredient ->
                    appendLine("  - ${formatIngredient(ingredient)}")
                }
            }

            // Steps
            if (recipe.steps.isNotEmpty()) {
                appendLine()
                appendLine("Zubereitung:")
                recipe.steps.forEachIndexed { index, step ->
                    appendLine("  ${index + 1}. $step")
                }
            }

            // Nutrition
            recipe.nutrition?.let { nutrition ->
                if (hasAnyNutritionValue(nutrition)) {
                    appendLine()
                    appendLine("Nährwerte (pro Portion):")
                    nutrition.caloriesKcal?.let { appendLine("  Kalorien: ${formatAmount(it)} kcal") }
                    nutrition.proteinGrams?.let { appendLine("  Protein: ${formatAmount(it)} g") }
                    nutrition.fatGrams?.let { appendLine("  Fett: ${formatAmount(it)} g") }
                    nutrition.carbsGrams?.let { appendLine("  Kohlenhydrate: ${formatAmount(it)} g") }
                }
            }

            // Information
            if (recipe.prepTimeMinutes != null || recipe.cookTimeMinutes != null || recipe.difficulty != null) {
                appendLine()
                appendLine("Informationen:")
                recipe.prepTimeMinutes?.let { appendLine("  Zubereitungszeit: $it Min.") }
                recipe.cookTimeMinutes?.let { appendLine("  Kochzeit: $it Min.") }
                recipe.difficulty?.let { appendLine("  Schwierigkeit: ${formatDifficulty(it)}") }
            }

            // Categories
            if (recipe.categories.isNotEmpty()) {
                appendLine()
                appendLine("Kategorien: ${recipe.categories.joinToString(", ")}")
            }

            // Tags
            if (recipe.tags.isNotEmpty()) {
                appendLine()
                appendLine("Tags: ${recipe.tags.joinToString(", ")}")
            }

            // Notes
            if (recipe.notes.isNotEmpty()) {
                appendLine()
                appendLine("Notizen:")
                recipe.notes.forEach { note ->
                    val dateStr = dateFormatter.format(note.createdAt)
                    appendLine("  [$dateStr] ${note.content}")
                }
            }
        }.trimEnd() + "\n"
    }

    // endregion

    // region PDF Export

    override suspend fun exportToPdf(recipe: Recipe): ByteArray {
        return pdfGenerator.generate(recipe)
    }

    // endregion

    // region Batch Export

    override suspend fun batchExport(recipes: List<Recipe>, format: ExportFormat): ExportResult {
        if (recipes.isEmpty()) {
            return ExportResult.Error("Export-Liste ist leer")
        }
        if (recipes.size > MAX_BATCH_SIZE) {
            return ExportResult.Error("Maximal $MAX_BATCH_SIZE Rezepte können gleichzeitig exportiert werden")
        }

        return try {
            when (format) {
                ExportFormat.JSON -> batchExportJson(recipes)
                ExportFormat.PDF -> batchExportPdf(recipes)
                ExportFormat.MARKDOWN -> batchExportMarkdown(recipes)
                ExportFormat.TEXT -> batchExportText(recipes)
            }
        } catch (e: Exception) {
            ExportResult.Error("Export fehlgeschlagen: ${e.message ?: "Unbekannter Fehler"}")
        }
    }

    private suspend fun batchExportJson(recipes: List<Recipe>): ExportResult {
        val jsonArray = json.encodeToString(recipes)
        return ExportResult.Success(jsonArray.toByteArray(Charsets.UTF_8))
    }

    private suspend fun batchExportPdf(recipes: List<Recipe>): ExportResult {
        // Generate a combined multi-page PDF with page breaks between recipes
        val combinedPdf = pdfGenerator.generateBatch(recipes)
        return ExportResult.Success(combinedPdf)
    }

    private suspend fun batchExportMarkdown(recipes: List<Recipe>): ExportResult {
        val parts = mutableListOf<String>()
        for (recipe in recipes) {
            try {
                parts.add(exportToMarkdown(recipe))
            } catch (e: Exception) {
                // Skip failed recipe, continue with others
            }
        }
        if (parts.isEmpty()) {
            return ExportResult.Error("Kein Rezept konnte als Markdown exportiert werden")
        }
        val combined = parts.joinToString("---\n\n")
        return ExportResult.Success(combined.toByteArray(Charsets.UTF_8))
    }

    private suspend fun batchExportText(recipes: List<Recipe>): ExportResult {
        val parts = mutableListOf<String>()
        for (recipe in recipes) {
            try {
                parts.add(exportToText(recipe))
            } catch (e: Exception) {
                // Skip failed recipe, continue with others
            }
        }
        if (parts.isEmpty()) {
            return ExportResult.Error("Kein Rezept konnte als Text exportiert werden")
        }
        val combined = parts.joinToString("\n\n")
        return ExportResult.Success(combined.toByteArray(Charsets.UTF_8))
    }

    companion object {
        const val MAX_BATCH_SIZE = 50
    }

    // endregion

    // region Formatting Utilities

    private fun formatIngredient(ingredient: Ingredient): String {
        return buildString {
            if (ingredient.amount != null) {
                append(formatAmount(ingredient.amount))
                if (ingredient.unit != null) {
                    append(" ${ingredient.unit}")
                }
                append(" ")
            }
            append(ingredient.name)
        }
    }

    /**
     * Formats a numeric amount with up to 2 decimal places, stripping trailing zeros.
     * Examples: 100.0 → "100", 1.5 → "1.5", 0.25 → "0.25", 1.50 → "1.5"
     */
    internal fun formatAmount(value: Double): String {
        return if (value == value.toLong().toDouble()) {
            value.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    private fun formatDifficulty(difficulty: Difficulty): String {
        return when (difficulty) {
            Difficulty.EASY -> "Einfach"
            Difficulty.MEDIUM -> "Mittel"
            Difficulty.HARD -> "Schwer"
        }
    }

    private fun hasAnyNutritionValue(nutrition: NutritionValues): Boolean {
        return nutrition.caloriesKcal != null ||
            nutrition.proteinGrams != null ||
            nutrition.fatGrams != null ||
            nutrition.carbsGrams != null
    }

    // endregion
}
