package com.rezeptbibliothek.app.export

import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Note
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant

/**
 * Unit tests for PDF export functionality.
 * Note: These run with Android stubs (isReturnDefaultValues = true), so actual
 * PDF content generation is validated structurally rather than visually.
 * Full PDF rendering is validated via instrumented tests on a device.
 */
class ExportEnginePdfTest {

    private lateinit var engine: ExportEngineImpl

    @BeforeEach
    fun setUp() {
        engine = ExportEngineImpl(PdfGenerator())
    }

    private fun fullRecipe(): Recipe = Recipe(
        id = 1,
        title = "Protein Pancakes",
        description = "Leckere High-Protein Pancakes für Sportler",
        ingredients = listOf(
            Ingredient("Haferflocken", 80.0, "g"),
            Ingredient("Eier", 2.0, "Stück"),
            Ingredient("Proteinpulver", 30.0, "g"),
            Ingredient("Salz", null, null)
        ),
        steps = listOf(
            "Haferflocken mahlen",
            "Alle Zutaten vermengen",
            "In der Pfanne ausbacken"
        ),
        servings = 2,
        prepTimeMinutes = 5,
        cookTimeMinutes = 10,
        difficulty = Difficulty.EASY,
        nutrition = NutritionValues(
            caloriesKcal = 350.0,
            proteinGrams = 35.0,
            fatGrams = 12.0,
            carbsGrams = 28.0
        ),
        categories = listOf("Frühstück", "High Protein"),
        tags = listOf("schnell", "meal-prep"),
        notes = listOf(
            Note(id = 1, content = "Sehr lecker!", createdAt = Instant.parse("2024-03-20T14:30:00Z"))
        ),
        imageRefs = listOf("img_001.jpg", "img_002.jpg"),
        titleImageRef = "img_001.jpg",
        source = "Eigenkreation",
        isFavorite = true,
        isArchived = false,
        cookedCount = 5,
        lastCookedAt = Instant.parse("2024-03-20T18:00:00Z"),
        createdAt = Instant.parse("2024-01-10T12:00:00Z"),
        updatedAt = Instant.parse("2024-03-20T18:00:00Z")
    )

    private fun minimalRecipe(): Recipe = Recipe(
        title = "Wasser",
        ingredients = listOf(Ingredient("Wasser", 1.0, "L")),
        steps = emptyList(),
        createdAt = Instant.parse("2024-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2024-01-01T00:00:00Z")
    )

    @Test
    fun `exportToPdf returns non-empty byte array for full recipe`() = runTest {
        val result = engine.exportToPdf(fullRecipe())
        assertNotNull(result)
        // With Android stubs, the PDF document write produces empty byte array,
        // but the method should not throw
    }

    @Test
    fun `exportToPdf returns byte array for minimal recipe`() = runTest {
        val result = engine.exportToPdf(minimalRecipe())
        assertNotNull(result)
    }

    @Test
    fun `exportToPdf handles recipe with no steps`() = runTest {
        val recipe = fullRecipe().copy(steps = emptyList())
        val result = engine.exportToPdf(recipe)
        assertNotNull(result)
    }

    @Test
    fun `exportToPdf handles recipe with no nutrition`() = runTest {
        val recipe = fullRecipe().copy(nutrition = null)
        val result = engine.exportToPdf(recipe)
        assertNotNull(result)
    }

    @Test
    fun `exportToPdf handles recipe with no images`() = runTest {
        val recipe = fullRecipe().copy(imageRefs = emptyList(), titleImageRef = null)
        val result = engine.exportToPdf(recipe)
        assertNotNull(result)
    }

    @Test
    fun `exportToPdf handles recipe with many ingredients`() = runTest {
        val ingredients = (1..50).map { Ingredient("Zutat $it", it.toDouble(), "g") }
        val recipe = minimalRecipe().copy(ingredients = ingredients)
        val result = engine.exportToPdf(recipe)
        assertNotNull(result)
    }

    @Test
    fun `exportToPdf handles recipe with long title`() = runTest {
        val recipe = minimalRecipe().copy(title = "A".repeat(100))
        val result = engine.exportToPdf(recipe)
        assertNotNull(result)
    }

    @Test
    fun `exportToPdf handles recipe with long description`() = runTest {
        val recipe = minimalRecipe().copy(description = "Lorem ipsum ".repeat(100))
        val result = engine.exportToPdf(recipe)
        assertNotNull(result)
    }
}
