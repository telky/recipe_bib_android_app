package com.rezeptbibliothek.app.import_engine

import com.rezeptbibliothek.app.domain.RecognitionEngine
import com.rezeptbibliothek.app.domain.model.ImportResult
import com.rezeptbibliothek.app.domain.model.RecognitionResult
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/**
 * Unit tests for ImportEngineImpl JSON and Markdown import functionality.
 * Validates Requirements 19.1, 19.2, 19.5, 19.6, 23.1, 23.2, 23.5, 23.8.
 */
@DisplayName("ImportEngine JSON and Markdown Import")
class ImportEngineJsonMarkdownTest {

    private lateinit var importEngine: ImportEngineImpl

    @BeforeEach
    fun setup() {
        val fakeRecognition = object : RecognitionEngine {
            override suspend fun recognize(rawContent: String): RecognitionResult {
                return RecognitionResult.Error("Not used in these tests")
            }
        }
        importEngine = createTestImportEngine(fakeRecognition)
    }

    @Nested
    @DisplayName("importFromJson")
    inner class ImportFromJson {

        @Test
        @DisplayName("successfully imports valid minimal JSON")
        fun importsValidMinimalJson() = runTest {
            val json = """
            {
                "title": "Protein Shake",
                "ingredients": [
                    {"name": "Proteinpulver", "amount": 30.0, "unit": "g"},
                    {"name": "Milch", "amount": 300.0, "unit": "ml"}
                ],
                "steps": ["Mixen"],
                "servings": 1,
                "createdAt": "2024-01-15T10:30:00Z",
                "updatedAt": "2024-01-15T10:30:00Z"
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals("Protein Shake", recipe.title)
            assertEquals(2, recipe.ingredients.size)
            assertEquals("Proteinpulver", recipe.ingredients[0].name)
            assertEquals(30.0, recipe.ingredients[0].amount)
            assertEquals("g", recipe.ingredients[0].unit)
            assertEquals(1, recipe.servings)
            assertEquals(1, recipe.steps.size)
        }

        @Test
        @DisplayName("successfully imports JSON with all fields")
        fun importsJsonWithAllFields() = runTest {
            val json = """
            {
                "title": "Fitness Bowl",
                "description": "High protein bowl für nach dem Training",
                "ingredients": [
                    {"name": "Quinoa", "amount": 150.0, "unit": "g"},
                    {"name": "Hähnchenbrust", "amount": 200.0, "unit": "g"}
                ],
                "steps": ["Quinoa kochen", "Hähnchen anbraten", "Zusammen servieren"],
                "servings": 2,
                "prepTimeMinutes": 10,
                "cookTimeMinutes": 25,
                "difficulty": "medium",
                "nutrition": {
                    "caloriesKcal": 450.0,
                    "proteinGrams": 42.0,
                    "fatGrams": 12.0,
                    "carbsGrams": 38.0
                },
                "categories": ["High Protein", "Mittagessen"],
                "tags": ["Fitness", "schnell"],
                "notes": [
                    {"content": "Sehr lecker mit Avocado", "createdAt": "2024-03-10T08:00:00Z"}
                ],
                "imageRefs": ["img_001.jpg"],
                "titleImageRef": "img_001.jpg",
                "source": "eigenkreation",
                "isFavorite": true,
                "cookedCount": 5,
                "lastCookedAt": "2024-06-01T18:00:00Z",
                "createdAt": "2024-01-15T10:30:00Z",
                "updatedAt": "2024-06-01T18:00:00Z"
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals("Fitness Bowl", recipe.title)
            assertEquals("High protein bowl für nach dem Training", recipe.description)
            assertEquals(2, recipe.ingredients.size)
            assertEquals(3, recipe.steps.size)
            assertEquals(2, recipe.servings)
            assertEquals(10, recipe.prepTimeMinutes)
            assertEquals(25, recipe.cookTimeMinutes)
            assertEquals(com.rezeptbibliothek.app.domain.model.Difficulty.MEDIUM, recipe.difficulty)
            assertNotNull(recipe.nutrition)
            assertEquals(450.0, recipe.nutrition!!.caloriesKcal)
            assertEquals(42.0, recipe.nutrition!!.proteinGrams)
            assertEquals(12.0, recipe.nutrition!!.fatGrams)
            assertEquals(38.0, recipe.nutrition!!.carbsGrams)
            assertEquals(listOf("High Protein", "Mittagessen"), recipe.categories)
            assertEquals(listOf("Fitness", "schnell"), recipe.tags)
            assertEquals(1, recipe.notes.size)
            assertEquals("Sehr lecker mit Avocado", recipe.notes[0].content)
            assertEquals("img_001.jpg", recipe.titleImageRef)
            assertEquals("eigenkreation", recipe.source)
            assertEquals(true, recipe.isFavorite)
            assertEquals(5, recipe.cookedCount)
        }

        @Test
        @DisplayName("rejects empty content")
        fun rejectsEmptyContent() = runTest {
            val result = importEngine.importFromJson("")
            assertTrue(result is ImportResult.Error)
        }

        @Test
        @DisplayName("rejects whitespace-only content")
        fun rejectsWhitespaceOnly() = runTest {
            val result = importEngine.importFromJson("   \n  ")
            assertTrue(result is ImportResult.Error)
        }

        @Test
        @DisplayName("rejects invalid JSON syntax")
        fun rejectsInvalidJsonSyntax() = runTest {
            val result = importEngine.importFromJson("{not valid json")
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("Ungültiges JSON"))
        }

        @Test
        @DisplayName("rejects JSON array instead of object")
        fun rejectsJsonArray() = runTest {
            val result = importEngine.importFromJson("[1, 2, 3]")
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("JSON-Objekt"))
        }

        @Test
        @DisplayName("rejects JSON without title")
        fun rejectsWithoutTitle() = runTest {
            val json = """
            {
                "ingredients": [{"name": "Mehl", "amount": 200.0, "unit": "g"}]
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("title"))
        }

        @Test
        @DisplayName("rejects JSON with empty title")
        fun rejectsEmptyTitle() = runTest {
            val json = """
            {
                "title": "",
                "ingredients": [{"name": "Mehl", "amount": 200.0, "unit": "g"}]
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("title"))
        }

        @Test
        @DisplayName("rejects JSON with title exceeding 100 chars")
        fun rejectsTitleTooLong() = runTest {
            val longTitle = "A".repeat(101)
            val json = """
            {
                "title": "$longTitle",
                "ingredients": [{"name": "Mehl", "amount": 200.0, "unit": "g"}]
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("100"))
        }

        @Test
        @DisplayName("rejects JSON without ingredients")
        fun rejectsWithoutIngredients() = runTest {
            val json = """{"title": "Test Recipe"}"""
            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("ingredients"))
        }

        @Test
        @DisplayName("rejects JSON with empty ingredients array")
        fun rejectsEmptyIngredients() = runTest {
            val json = """
            {
                "title": "Test Recipe",
                "ingredients": []
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("Zutat"))
        }

        @Test
        @DisplayName("rejects ingredient without name")
        fun rejectsIngredientWithoutName() = runTest {
            val json = """
            {
                "title": "Test",
                "ingredients": [{"amount": 200.0, "unit": "g"}]
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("name"))
        }

        @Test
        @DisplayName("rejects servings out of range")
        fun rejectsServingsOutOfRange() = runTest {
            val json = """
            {
                "title": "Test",
                "ingredients": [{"name": "Mehl"}],
                "servings": 1000
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("servings"))
        }

        @Test
        @DisplayName("rejects prepTimeMinutes out of range")
        fun rejectsPrepTimeOutOfRange() = runTest {
            val json = """
            {
                "title": "Test",
                "ingredients": [{"name": "Mehl"}],
                "prepTimeMinutes": 7000
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("prepTimeMinutes"))
        }

        @Test
        @DisplayName("handles null optional fields gracefully")
        fun handlesNullOptionalFields() = runTest {
            val json = """
            {
                "title": "Simple",
                "ingredients": [{"name": "Salz"}],
                "description": null,
                "nutrition": null,
                "difficulty": null,
                "prepTimeMinutes": null,
                "cookTimeMinutes": null
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertNull(recipe.description)
            assertNull(recipe.nutrition)
            assertNull(recipe.difficulty)
            assertNull(recipe.prepTimeMinutes)
            assertNull(recipe.cookTimeMinutes)
        }

        @Test
        @DisplayName("enforces 20 MB file size limit")
        fun enforcesFileSizeLimit() = runTest {
            // Create content just over 20 MB
            val largeContent = "x".repeat(20 * 1024 * 1024 + 1)
            val result = importEngine.importFromJson(largeContent)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("20 MB"))
        }

        @Test
        @DisplayName("ignores unknown JSON keys")
        fun ignoresUnknownKeys() = runTest {
            val json = """
            {
                "title": "Test",
                "ingredients": [{"name": "Mehl", "amount": 200.0, "unit": "g"}],
                "unknownField": "should be ignored",
                "anotherUnknown": 42
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Success)
            assertEquals("Test", (result as ImportResult.Success).recipe.title)
        }

        @Test
        @DisplayName("sets id to 0 for imported recipe")
        fun setsIdToZero() = runTest {
            val json = """
            {
                "title": "Test",
                "ingredients": [{"name": "Mehl"}],
                "id": 999
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Success)
            assertEquals(0L, (result as ImportResult.Success).recipe.id)
        }

        @Test
        @DisplayName("sets isArchived to false for imported recipe")
        fun setsArchivedToFalse() = runTest {
            val json = """
            {
                "title": "Test",
                "ingredients": [{"name": "Mehl"}],
                "isArchived": true
            }
            """.trimIndent()

            val result = importEngine.importFromJson(json)
            assertTrue(result is ImportResult.Success)
            assertEquals(false, (result as ImportResult.Success).recipe.isArchived)
        }
    }

    @Nested
    @DisplayName("importFromMarkdown")
    inner class ImportFromMarkdown {

        @Test
        @DisplayName("successfully imports valid Markdown with all sections")
        fun importsFullMarkdown() = runTest {
            val markdown = """
                |# Protein Shake
                |
                |Ein leckerer Shake nach dem Training
                |
                |## Zutaten (2 Portionen)
                |
                |- 30 g Proteinpulver
                |- 300 ml Milch
                |- 1 Banane
                |
                |## Zubereitung
                |
                |1. Alle Zutaten in den Mixer geben
                |2. 30 Sekunden mixen
                |3. In ein Glas füllen
                |
                |## Nährwerte (pro Portion)
                |
                |- Kalorien: 250 kcal
                |- Protein: 35 g
                |- Fett: 5 g
                |- Kohlenhydrate: 20 g
                |
                |## Informationen
                |
                |- Zubereitungszeit: 5 Min.
                |- Kochzeit: 0 Min.
                |- Schwierigkeit: Einfach
                |
                |## Kategorien
                |
                |High Protein, Snack
                |
                |## Tags
                |
                |Fitness, schnell, Shake
                |
                |## Notizen
                |
                |### 15.03.2024
                |Besser mit gefrorener Banane
            """.trimMargin()

            val result = importEngine.importFromMarkdown(markdown)
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals("Protein Shake", recipe.title)
            assertEquals("Ein leckerer Shake nach dem Training", recipe.description)
            assertEquals(3, recipe.ingredients.size)
            assertEquals("Proteinpulver", recipe.ingredients[0].name)
            assertEquals(30.0, recipe.ingredients[0].amount)
            assertEquals("g", recipe.ingredients[0].unit)
            assertEquals("Milch", recipe.ingredients[1].name)
            assertEquals(300.0, recipe.ingredients[1].amount)
            assertEquals("ml", recipe.ingredients[1].unit)
            assertEquals("Banane", recipe.ingredients[2].name)
            assertEquals(1.0, recipe.ingredients[2].amount)
            assertEquals(2, recipe.servings)
            assertEquals(3, recipe.steps.size)
            assertEquals("Alle Zutaten in den Mixer geben", recipe.steps[0])
            assertEquals("30 Sekunden mixen", recipe.steps[1])
            assertNotNull(recipe.nutrition)
            assertEquals(250.0, recipe.nutrition!!.caloriesKcal)
            assertEquals(35.0, recipe.nutrition!!.proteinGrams)
            assertEquals(5.0, recipe.nutrition!!.fatGrams)
            assertEquals(20.0, recipe.nutrition!!.carbsGrams)
            assertEquals(5, recipe.prepTimeMinutes)
            assertEquals(0, recipe.cookTimeMinutes)
            assertEquals(com.rezeptbibliothek.app.domain.model.Difficulty.EASY, recipe.difficulty)
            assertEquals(listOf("High Protein", "Snack"), recipe.categories)
            assertEquals(listOf("Fitness", "schnell", "Shake"), recipe.tags)
            assertEquals(1, recipe.notes.size)
            assertEquals("Besser mit gefrorener Banane", recipe.notes[0].content)
        }

        @Test
        @DisplayName("imports minimal Markdown with title and ingredients")
        fun importsMinimalMarkdown() = runTest {
            val markdown = """
                |# Salat
                |
                |## Zutaten (1 Portion)
                |
                |- Salat
                |- Tomaten
            """.trimMargin()

            val result = importEngine.importFromMarkdown(markdown)
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals("Salat", recipe.title)
            assertEquals(2, recipe.ingredients.size)
            assertEquals("Salat", recipe.ingredients[0].name)
            assertNull(recipe.ingredients[0].amount)
            assertEquals(1, recipe.servings)
        }

        @Test
        @DisplayName("imports Markdown with title and steps only")
        fun importsTitleAndStepsOnly() = runTest {
            val markdown = """
                |# Meditation
                |
                |## Zubereitung
                |
                |1. Wasser aufkochen
                |2. Teebeutel einlegen
                |3. 5 Minuten ziehen lassen
            """.trimMargin()

            val result = importEngine.importFromMarkdown(markdown)
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals("Meditation", recipe.title)
            assertEquals(3, recipe.steps.size)
            assertTrue(recipe.ingredients.isEmpty())
        }

        @Test
        @DisplayName("rejects Markdown without title")
        fun rejectsWithoutTitle() = runTest {
            val markdown = """
                |## Zutaten (1 Portion)
                |
                |- Mehl
            """.trimMargin()

            val result = importEngine.importFromMarkdown(markdown)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("Titel"))
        }

        @Test
        @DisplayName("rejects Markdown with title but no ingredients or steps")
        fun rejectsTitleOnly() = runTest {
            val markdown = """
                |# Leeres Rezept
                |
                |Nur eine Beschreibung
            """.trimMargin()

            val result = importEngine.importFromMarkdown(markdown)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("Zutaten") ||
                (result as ImportResult.Error).message.contains("Zubereitungsschritte"))
        }

        @Test
        @DisplayName("rejects empty content")
        fun rejectsEmptyContent() = runTest {
            val result = importEngine.importFromMarkdown("")
            assertTrue(result is ImportResult.Error)
        }

        @Test
        @DisplayName("enforces 20 MB file size limit")
        fun enforcesFileSizeLimit() = runTest {
            val largeContent = "x".repeat(20 * 1024 * 1024 + 1)
            val result = importEngine.importFromMarkdown(largeContent)
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("20 MB"))
        }

        @Test
        @DisplayName("parses ingredients with amounts and units")
        fun parsesIngredientsWithAmountsAndUnits() = runTest {
            val markdown = """
                |# Test
                |
                |## Zutaten (4 Portionen)
                |
                |- 200 g Mehl
                |- 1.5 EL Olivenöl
                |- 500 ml Wasser
            """.trimMargin()

            val result = importEngine.importFromMarkdown(markdown)
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals(3, recipe.ingredients.size)
            assertEquals("Mehl", recipe.ingredients[0].name)
            assertEquals(200.0, recipe.ingredients[0].amount)
            assertEquals("g", recipe.ingredients[0].unit)
            assertEquals("Olivenöl", recipe.ingredients[1].name)
            assertEquals(1.5, recipe.ingredients[1].amount)
            assertEquals("EL", recipe.ingredients[1].unit)
            assertEquals("Wasser", recipe.ingredients[2].name)
            assertEquals(500.0, recipe.ingredients[2].amount)
            assertEquals("ml", recipe.ingredients[2].unit)
            assertEquals(4, recipe.servings)
        }

        @Test
        @DisplayName("parses difficulty levels in German")
        fun parsesDifficultyLevels() = runTest {
            val markdown = """
                |# Test
                |
                |## Zutaten (1 Portion)
                |
                |- Mehl
                |
                |## Informationen
                |
                |- Schwierigkeit: Schwer
            """.trimMargin()

            val result = importEngine.importFromMarkdown(markdown)
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals(com.rezeptbibliothek.app.domain.model.Difficulty.HARD, recipe.difficulty)
        }

        @Test
        @DisplayName("handles multiple notes")
        fun handlesMultipleNotes() = runTest {
            val markdown = """
                |# Test
                |
                |## Zutaten (1 Portion)
                |
                |- Mehl
                |
                |## Notizen
                |
                |### 01.01.2024
                |Erste Notiz
                |
                |### 15.02.2024
                |Zweite Notiz
            """.trimMargin()

            val result = importEngine.importFromMarkdown(markdown)
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals(2, recipe.notes.size)
            assertEquals("Erste Notiz", recipe.notes[0].content)
            assertEquals("Zweite Notiz", recipe.notes[1].content)
        }
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        private fun createTestImportEngine(recognitionEngine: RecognitionEngine): ImportEngineImpl {
            val nullContext = null as android.content.Context?
            return ImportEngineImpl(
                recognitionEngine = recognitionEngine,
                context = nullContext as android.content.Context
            )
        }
    }
}
