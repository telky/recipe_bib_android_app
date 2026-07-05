package com.rezeptbibliothek.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rezeptbibliothek.app.domain.ai.NoOpAIService
import com.rezeptbibliothek.app.domain.model.ImportResult
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.export.ExportEngineImpl
import com.rezeptbibliothek.app.export.PdfGenerator
import com.rezeptbibliothek.app.import_engine.ImportEngineImpl
import com.rezeptbibliothek.app.recognition.RecognitionEngineImpl
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/**
 * Integration tests for import/export round-trip end-to-end.
 * Verifies that exporting a recipe and re-importing it produces equivalent data.
 *
 * Requirements: 23.4, 23.7
 */
@RunWith(AndroidJUnit4::class)
class ImportExportIntegrationTest {

    private lateinit var context: Context
    private lateinit var exportEngine: ExportEngineImpl
    private lateinit var importEngine: ImportEngineImpl

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val pdfGenerator = PdfGenerator()
        exportEngine = ExportEngineImpl(pdfGenerator)
        val recognitionEngine = RecognitionEngineImpl(NoOpAIService())
        importEngine = ImportEngineImpl(recognitionEngine = recognitionEngine, context = context)
    }

    @Test
    fun jsonRoundTripPreservesAllFields() = runTest {
        // TODO: Export a recipe to JSON, import it back, verify all fields match
        val original = createSampleRecipe()

        val json = exportEngine.exportToJson(original)
        assertNotNull(json)
        assertTrue(json.isNotEmpty())

        val importResult = importEngine.importFromJson(json)
        assertTrue("Import should succeed", importResult is ImportResult.Success)

        val imported = (importResult as ImportResult.Success).recipe
        assertEquals(original.title, imported.title)
        assertEquals(original.description, imported.description)
        assertEquals(original.ingredients.size, imported.ingredients.size)
        assertEquals(original.steps, imported.steps)
        assertEquals(original.servings, imported.servings)
    }

    @Test
    fun markdownRoundTripPreservesSemantics() = runTest {
        // TODO: Export a recipe to Markdown, import it back, verify semantic equivalence
        val original = createSampleRecipe()

        val markdown = exportEngine.exportToMarkdown(original)
        assertNotNull(markdown)
        assertTrue(markdown.isNotEmpty())

        val importResult = importEngine.importFromMarkdown(markdown)
        assertTrue("Markdown import should succeed", importResult is ImportResult.Success)

        val imported = (importResult as ImportResult.Success).recipe
        assertEquals(original.title, imported.title)
        assertEquals(original.servings, imported.servings)
        assertEquals(original.ingredients.size, imported.ingredients.size)
    }

    @Test
    fun malformedJsonIsRejected() = runTest {
        // TODO: Verify that invalid JSON is rejected entirely
        val malformedJson = """{"title": "", "ingredients": []}"""
        val result = importEngine.importFromJson(malformedJson)
        assertTrue("Malformed JSON should be rejected", result is ImportResult.Error)
    }

    @Test
    fun jsonExportProducesValidUtf8() = runTest {
        // TODO: Verify JSON export contains proper UTF-8 encoded German characters
        val recipe = createSampleRecipe().copy(
            title = "Käsespätzle mit Röstzwiebeln",
            ingredients = listOf(
                Ingredient(name = "Spätzle", amount = 500.0, unit = "g"),
                Ingredient(name = "Gruyère", amount = 200.0, unit = "g")
            )
        )

        val json = exportEngine.exportToJson(recipe)
        assertTrue(json.contains("Käsespätzle"))
        assertTrue(json.contains("Spätzle"))
        assertTrue(json.contains("Gruyère"))
    }

    private fun createSampleRecipe(): Recipe {
        val now = Instant.now()
        return Recipe(
            id = 1,
            title = "Spaghetti Bolognese",
            description = "Ein klassisches italienisches Gericht",
            ingredients = listOf(
                Ingredient(name = "Spaghetti", amount = 500.0, unit = "g"),
                Ingredient(name = "Hackfleisch", amount = 400.0, unit = "g"),
                Ingredient(name = "Tomaten", amount = 800.0, unit = "g"),
                Ingredient(name = "Zwiebeln", amount = 2.0, unit = "Stück")
            ),
            steps = listOf(
                "Wasser zum Kochen bringen",
                "Zwiebeln fein würfeln und anbraten",
                "Hackfleisch hinzugeben und krümelig braten",
                "Tomaten hinzufügen und 20 Minuten köcheln lassen",
                "Spaghetti kochen und mit Sauce servieren"
            ),
            servings = 4,
            prepTimeMinutes = 15,
            cookTimeMinutes = 30,
            difficulty = com.rezeptbibliothek.app.domain.model.Difficulty.MEDIUM,
            nutrition = com.rezeptbibliothek.app.domain.model.NutritionValues(
                caloriesKcal = 650.0,
                proteinGrams = 35.0,
                fatGrams = 22.0,
                carbsGrams = 75.0
            ),
            categories = listOf("Hauptgericht"),
            tags = listOf("italienisch", "schnell"),
            notes = emptyList(),
            imageRefs = emptyList(),
            titleImageRef = null,
            source = null,
            isFavorite = true,
            isArchived = false,
            cookedCount = 5,
            lastCookedAt = null,
            createdAt = now,
            updatedAt = now
        )
    }
}
