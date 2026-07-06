package com.rezeptbibliothek.app.import_engine

import com.rezeptbibliothek.app.domain.ai.NoOpAIService
import com.rezeptbibliothek.app.domain.RecognitionEngine
import com.rezeptbibliothek.app.domain.model.ImportResult
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecognitionResult
import com.rezeptbibliothek.app.recognition.RecognitionEngineImpl
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Instant

/**
 * Unit tests for ImportEngineImpl PDF import logic.
 *
 * Uses [TestablePdfImportEngine] which replicates the PDF validation,
 * text extraction result handling, and recipe building logic from
 * [ImportEngineImpl.importFromPdf] without requiring an Android Context
 * or actual PDF file access.
 *
 * The test verifies:
 * - File size validation (Requirement 19.4)
 * - PDF read error handling (Requirement 19.5)
 * - Empty PDF handling (Requirement 2.3)
 * - Recognition result validation (Requirement 2.8)
 * - Recipe building from successful recognition
 */
@DisplayName("ImportEngine PDF Import")
class ImportEnginePdfTest {

    private lateinit var engine: TestablePdfImportEngine

    @BeforeEach
    fun setup() {
        engine = TestablePdfImportEngine(RecognitionEngineImpl(NoOpAIService()))
    }

    @Nested
    @DisplayName("File Size Validation")
    inner class FileSizeValidation {
        @Test
        @DisplayName("rejects files exceeding 20 MB")
        fun rejectsOversizedFile() = runTest {
            engine.mockFileSize = 21L * 1024 * 1024 // 21 MB
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("20 MB"))
        }

        @Test
        @DisplayName("accepts files at exactly 20 MB")
        fun acceptsFileAtExactLimit() = runTest {
            engine.mockFileSize = 20L * 1024 * 1024 // Exactly 20 MB
            engine.mockExtractedText =
                "Protein Bowl\n\nZutaten:\n200 g Hähnchen\n\nZubereitung:\nGrillen"
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Success)
        }

        @Test
        @DisplayName("accepts files under 20 MB")
        fun acceptsFilesUnderLimit() = runTest {
            engine.mockFileSize = 1024 * 1024 // 1 MB
            engine.mockExtractedText =
                "Protein Bowl\n\nZutaten:\n200 g Hähnchen\n\nZubereitung:\nGrillen"
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Success)
        }
    }

    @Nested
    @DisplayName("Error Handling")
    inner class ErrorHandling {
        @Test
        @DisplayName("returns error on SecurityException")
        fun returnsErrorOnSecurityException() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractException = SecurityException("Permission denied")
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("PDF"))
        }

        @Test
        @DisplayName("returns error on IOException")
        fun returnsErrorOnIOException() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractException = java.io.IOException("File not found")
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("PDF"))
        }

        @Test
        @DisplayName("returns error when extracted text is empty")
        fun returnsErrorOnEmptyText() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = ""
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("Text"))
        }

        @Test
        @DisplayName("returns error when extracted text is blank")
        fun returnsErrorOnBlankText() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = "   \n  \t  "
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("Text"))
        }
    }

    @Nested
    @DisplayName("Recognition Result Validation")
    inner class RecognitionResultValidation {
        @Test
        @DisplayName("returns error when recognition finds no title")
        fun returnsErrorWhenNoTitle() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = null,
                ingredients = listOf(Ingredient("Mehl", 200.0, "g")),
                steps = listOf("Mischen")
            )
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_INSUFFICIENT_DATA,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("returns error when no ingredients and no steps")
        fun returnsErrorWhenNoIngredientsOrSteps() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "My Recipe",
                ingredients = emptyList(),
                steps = emptyList()
            )
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_INSUFFICIENT_DATA,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("succeeds with title and ingredients")
        fun succeedsWithTitleAndIngredients() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "PDF Recipe",
                ingredients = listOf(Ingredient("Mehl", 200.0, "g")),
                steps = emptyList()
            )
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Success)
            assertEquals("PDF Recipe", (result as ImportResult.Success).recipe.title)
        }

        @Test
        @DisplayName("succeeds with title and steps")
        fun succeedsWithTitleAndSteps() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "PDF Recipe",
                ingredients = emptyList(),
                steps = listOf("Step 1")
            )
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals("PDF Recipe", recipe.title)
            assertEquals(1, recipe.steps.size)
        }

        @Test
        @DisplayName("propagates recognition engine error")
        fun propagatesRecognitionError() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = "some content"
            engine.mockRecognitionResult =
                RecognitionResult.Error("Inhalt zu kurz: Mindestens 3 erkennbare Wörter erforderlich.")
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Error)
            assertEquals(
                "Inhalt zu kurz: Mindestens 3 erkennbare Wörter erforderlich.",
                (result as ImportResult.Error).message
            )
        }
    }

    @Nested
    @DisplayName("Recipe Construction")
    inner class RecipeConstruction {
        @Test
        @DisplayName("sets source from URI string")
        fun setsSourceFromUri() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "PDF Recipe",
                ingredients = listOf(Ingredient("Mehl", 200.0, "g")),
                steps = listOf("Mischen")
            )
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Success)
            assertEquals(
                "content://com.test/document/recipe.pdf",
                (result as ImportResult.Success).recipe.source
            )
        }

        @Test
        @DisplayName("preserves all recognition fields")
        fun preservesAllFields() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "Fitness Kuchen",
                description = "Ein leckerer Kuchen",
                ingredients = listOf(
                    Ingredient("Mehl", 200.0, "g"),
                    Ingredient("Zucker", 100.0, "g")
                ),
                steps = listOf("Mischen", "Backen"),
                servings = 4,
                prepTimeMinutes = 15,
                cookTimeMinutes = 45,
                suggestedCategories = listOf("Dessert"),
                suggestedTags = listOf("Backen")
            )
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals("Fitness Kuchen", recipe.title)
            assertEquals("Ein leckerer Kuchen", recipe.description)
            assertEquals(2, recipe.ingredients.size)
            assertEquals(2, recipe.steps.size)
            assertEquals(4, recipe.servings)
            assertEquals(15, recipe.prepTimeMinutes)
            assertEquals(45, recipe.cookTimeMinutes)
            assertEquals(listOf("Dessert"), recipe.categories)
            assertEquals(listOf("Backen"), recipe.tags)
        }

        @Test
        @DisplayName("recipe has valid timestamps")
        fun recipeHasValidTimestamps() = runTest {
            val before = Instant.now()
            engine.mockFileSize = 1024
            engine.mockExtractedText = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "Test",
                ingredients = listOf(Ingredient("Salz", 1.0, "Prise")),
                steps = emptyList()
            )
            val result = engine.importFromPdf()
            val after = Instant.now()
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertTrue(!recipe.createdAt.isBefore(before))
            assertTrue(!recipe.createdAt.isAfter(after))
        }
    }

    @Nested
    @DisplayName("Full Pipeline Integration")
    inner class FullPipeline {
        @Test
        @DisplayName("full import with real RecognitionEngine")
        fun fullImportWithRealRecognition() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = """
                Protein-Pfannkuchen
                Einfache Fitness-Pfannkuchen
                für 2 Portionen
                Zubereitungszeit: 15 Min
                
                Zutaten:
                200 g Haferflocken
                3 Stück Eier
                250 ml Milch
                
                Zubereitung:
                Alle Zutaten mixen
                In der Pfanne braten
                Servieren
            """.trimIndent()
            engine.mockRecognitionResult = null // Use real RecognitionEngine

            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals("Protein-Pfannkuchen", recipe.title)
            assertTrue(recipe.ingredients.isNotEmpty())
            assertTrue(recipe.steps.isNotEmpty())
            assertEquals(2, recipe.servings)
            assertEquals(15, recipe.prepTimeMinutes)
            assertNotNull(recipe.createdAt)
        }

        @Test
        @DisplayName("import fails when extracted text has too few words")
        fun importFailsWhenContentTooShort() = runTest {
            engine.mockFileSize = 1024
            engine.mockExtractedText = "ab"
            engine.mockRecognitionResult = null // Use real RecognitionEngine
            val result = engine.importFromPdf()
            assertTrue(result is ImportResult.Error)
        }
    }
}

/**
 * Testable wrapper that replicates the PDF import logic from [ImportEngineImpl]
 * without requiring an Android Context or actual PDF file access.
 * The validation flow, error codes, and result building are identical.
 */
class TestablePdfImportEngine(
    private val recognitionEngine: RecognitionEngine
) {
    var mockFileSize: Long = 0L
    var mockExtractedText: String? = null
    var mockExtractException: Exception? = null
    var mockRecognitionResult: RecognitionResult? = null

    private val mockUri = "content://com.test/document/recipe.pdf"

    suspend fun importFromPdf(): ImportResult {
        // 1. Check file size
        if (mockFileSize > ImportEngineImpl.MAX_SIZE_BYTES) {
            return ImportResult.Error("Die Datei überschreitet die maximale Größe von 20 MB.")
        }

        // 2. Extract text from PDF (mocked)
        val extractedText: String = try {
            extractText()
        } catch (e: SecurityException) {
            return ImportResult.Error("PDF konnte nicht gelesen werden.")
        } catch (e: java.io.IOException) {
            return ImportResult.Error("PDF konnte nicht gelesen werden.")
        } catch (e: Exception) {
            return ImportResult.Error("PDF konnte nicht gelesen werden.")
        }

        if (extractedText.isBlank()) {
            return ImportResult.Error("PDF enthält keinen extrahierbaren Text.")
        }

        // 3. Invoke RecognitionEngine
        val result = mockRecognitionResult ?: recognitionEngine.recognize(extractedText)

        // 4. Build and validate result
        return buildImportResult(result, source = mockUri)
    }

    private fun extractText(): String {
        mockExtractException?.let { throw it }
        return mockExtractedText ?: throw java.io.IOException("No mock result set")
    }

    private fun buildImportResult(
        recognitionResult: RecognitionResult,
        source: String? = null
    ): ImportResult {
        return when (recognitionResult) {
            is RecognitionResult.Error -> ImportResult.Error(recognitionResult.message)
            is RecognitionResult.Success -> {
                val title = recognitionResult.title
                val hasIngredients = recognitionResult.ingredients.isNotEmpty()
                val hasSteps = recognitionResult.steps.isNotEmpty()

                if (title.isNullOrBlank() || (!hasIngredients && !hasSteps)) {
                    return ImportResult.Error(ImportEngineImpl.ERROR_INSUFFICIENT_DATA)
                }

                val now = Instant.now()
                val recipe = Recipe(
                    title = title,
                    description = recognitionResult.description,
                    ingredients = recognitionResult.ingredients,
                    steps = recognitionResult.steps,
                    servings = recognitionResult.servings ?: 1,
                    prepTimeMinutes = recognitionResult.prepTimeMinutes,
                    cookTimeMinutes = recognitionResult.cookTimeMinutes,
                    difficulty = recognitionResult.difficulty,
                    nutrition = recognitionResult.nutrition,
                    categories = recognitionResult.suggestedCategories,
                    tags = recognitionResult.suggestedTags,
                    source = source,
                    createdAt = now,
                    updatedAt = now
                )

                ImportResult.Success(recipe)
            }
        }
    }
}
