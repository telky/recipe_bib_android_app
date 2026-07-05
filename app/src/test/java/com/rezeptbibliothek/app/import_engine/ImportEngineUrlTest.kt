package com.rezeptbibliothek.app.import_engine

import com.rezeptbibliothek.app.domain.ai.NoOpAIService
import com.rezeptbibliothek.app.domain.RecognitionEngine
import com.rezeptbibliothek.app.domain.model.ImportResult
import com.rezeptbibliothek.app.domain.model.Ingredient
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
import java.io.IOException
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import java.time.Instant

/**
 * Unit tests for ImportEngineImpl URL import logic.
 *
 * Uses [TestableUrlImportEngine] which replicates the URL validation,
 * error handling, and result building logic from [ImportEngineImpl.importFromUrl]
 * without requiring an Android Context or actual network connections.
 *
 * The test verifies:
 * - URL format validation (Requirements 2.2, 2.9)
 * - Timeout and connection error handling (Requirement 2.9)
 * - Recognition result validation (Requirement 2.8)
 * - Recipe building from successful recognition
 */
@DisplayName("ImportEngine URL Import")
class ImportEngineUrlTest {

    private lateinit var engine: TestableUrlImportEngine

    @BeforeEach
    fun setup() {
        engine = TestableUrlImportEngine(RecognitionEngineImpl(NoOpAIService()))
    }

    @Nested
    @DisplayName("URL Validation")
    inner class UrlValidation {
        @Test
        @DisplayName("rejects empty URL")
        fun rejectsEmptyUrl() = runTest {
            val result = engine.importFromUrl("")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_INVALID_URL,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("rejects malformed URL")
        fun rejectsMalformedUrl() = runTest {
            val result = engine.importFromUrl("not a url at all")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_INVALID_URL,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("rejects URL with ftp protocol")
        fun rejectsFtpProtocol() = runTest {
            val result = engine.importFromUrl("ftp://example.com/recipe.txt")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_INVALID_URL,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("rejects URL with file protocol")
        fun rejectsFileProtocol() = runTest {
            val result = engine.importFromUrl("file:///etc/passwd")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_INVALID_URL,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("accepts valid https URL")
        fun acceptsHttpsUrl() = runTest {
            engine.mockFetchResult =
                "Protein Bowl\n\nZutaten:\n200 g Hähnchen\n\nZubereitung:\nGrillen"
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Success)
        }

        @Test
        @DisplayName("accepts valid http URL")
        fun acceptsHttpUrl() = runTest {
            engine.mockFetchResult =
                "Protein Bowl\n\nZutaten:\n200 g Hähnchen\n\nZubereitung:\nGrillen"
            val result = engine.importFromUrl("http://example.com/recipe")
            assertTrue(result is ImportResult.Success)
        }

        @Test
        @DisplayName("accepts URL with path and query parameters")
        fun acceptsUrlWithPathAndQuery() = runTest {
            engine.mockFetchResult =
                "Salat Rezept\n\nZutaten:\n100 g Salat\n\nZubereitung:\nWaschen"
            val result = engine.importFromUrl("https://example.com/recipes/123?lang=de")
            assertTrue(result is ImportResult.Success)
        }
    }

    @Nested
    @DisplayName("Error Handling")
    inner class ErrorHandling {
        @Test
        @DisplayName("returns timeout error on SocketTimeoutException")
        fun returnsTimeoutOnSocketTimeout() = runTest {
            engine.mockFetchException = SocketTimeoutException("Connection timed out")
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_TIMEOUT,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("returns connection error on IOException")
        fun returnsConnectionErrorOnIOException() = runTest {
            engine.mockFetchException = IOException("Connection refused")
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_CONNECTION_FAILED,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("returns connection error on generic IOException")
        fun returnsConnectionErrorOnGenericIOException() = runTest {
            engine.mockFetchException = IOException("Network unreachable")
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_CONNECTION_FAILED,
                (result as ImportResult.Error).message
            )
        }
    }

    @Nested
    @DisplayName("Recognition Result Validation")
    inner class RecognitionResultValidation {
        @Test
        @DisplayName("returns error when recognition finds no title")
        fun returnsErrorWhenNoTitle() = runTest {
            engine.mockFetchResult = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = null,
                ingredients = listOf(Ingredient("Mehl", 200.0, "g")),
                steps = listOf("Mischen")
            )
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_INSUFFICIENT_DATA,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("returns error when recognition finds blank title")
        fun returnsErrorWhenBlankTitle() = runTest {
            engine.mockFetchResult = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "  ",
                ingredients = listOf(Ingredient("Mehl", 200.0, "g")),
                steps = listOf("Mischen")
            )
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_INSUFFICIENT_DATA,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("returns error when no ingredients and no steps")
        fun returnsErrorWhenNoIngredientsOrSteps() = runTest {
            engine.mockFetchResult = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "My Recipe",
                ingredients = emptyList(),
                steps = emptyList()
            )
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                ImportEngineImpl.ERROR_INSUFFICIENT_DATA,
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("succeeds with title and ingredients but no steps")
        fun succeedsWithTitleAndIngredients() = runTest {
            engine.mockFetchResult = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "My Recipe",
                ingredients = listOf(Ingredient("Mehl", 200.0, "g")),
                steps = emptyList()
            )
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals("My Recipe", recipe.title)
            assertEquals(1, recipe.ingredients.size)
        }

        @Test
        @DisplayName("succeeds with title and steps but no ingredients")
        fun succeedsWithTitleAndSteps() = runTest {
            engine.mockFetchResult = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "My Recipe",
                ingredients = emptyList(),
                steps = listOf("Step 1", "Step 2")
            )
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals("My Recipe", recipe.title)
            assertEquals(2, recipe.steps.size)
        }

        @Test
        @DisplayName("propagates recognition engine error message")
        fun propagatesRecognitionError() = runTest {
            engine.mockFetchResult = "some content"
            engine.mockRecognitionResult =
                RecognitionResult.Error("Inhalt zu kurz: Mindestens 3 erkennbare Wörter erforderlich.")
            val result = engine.importFromUrl("https://example.com/recipe")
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
        @DisplayName("sets source field from URL")
        fun setsSourceFromUrl() = runTest {
            engine.mockFetchResult =
                "Protein Bowl\n\nZutaten:\n200 g Hähnchen\n\nZubereitung:\nGrillen"
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals("https://example.com/recipe", recipe.source)
        }

        @Test
        @DisplayName("sets default servings to 1 when null")
        fun setsDefaultServings() = runTest {
            engine.mockFetchResult = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "My Recipe",
                ingredients = listOf(Ingredient("Mehl", 200.0, "g")),
                steps = listOf("Mischen"),
                servings = null
            )
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals(1, recipe.servings)
        }

        @Test
        @DisplayName("preserves all recognition fields in recipe")
        fun preservesAllFields() = runTest {
            engine.mockFetchResult = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "Protein Pancakes",
                description = "Leckere Pfannkuchen",
                ingredients = listOf(
                    Ingredient("Haferflocken", 200.0, "g"),
                    Ingredient("Eier", 3.0, "Stück")
                ),
                steps = listOf("Mixen", "Braten"),
                servings = 2,
                prepTimeMinutes = 10,
                cookTimeMinutes = 15,
                suggestedCategories = listOf("High Protein"),
                suggestedTags = listOf("schnell")
            )
            val result = engine.importFromUrl("https://example.com/recipe")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals("Protein Pancakes", recipe.title)
            assertEquals("Leckere Pfannkuchen", recipe.description)
            assertEquals(2, recipe.ingredients.size)
            assertEquals(2, recipe.steps.size)
            assertEquals(2, recipe.servings)
            assertEquals(10, recipe.prepTimeMinutes)
            assertEquals(15, recipe.cookTimeMinutes)
            assertEquals(listOf("High Protein"), recipe.categories)
            assertEquals(listOf("schnell"), recipe.tags)
        }

        @Test
        @DisplayName("recipe has valid timestamps")
        fun recipeHasValidTimestamps() = runTest {
            val before = Instant.now()
            engine.mockFetchResult = "some content"
            engine.mockRecognitionResult = RecognitionResult.Success(
                title = "Test",
                ingredients = listOf(Ingredient("Salz", 1.0, "Prise")),
                steps = emptyList()
            )
            val result = engine.importFromUrl("https://example.com/recipe")
            val after = Instant.now()
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertTrue(!recipe.createdAt.isBefore(before))
            assertTrue(!recipe.createdAt.isAfter(after))
            assertTrue(!recipe.updatedAt.isBefore(before))
            assertTrue(!recipe.updatedAt.isAfter(after))
        }
    }

    @Nested
    @DisplayName("Constants")
    inner class Constants {
        @Test
        @DisplayName("timeout is 30 seconds")
        fun timeoutIs30Seconds() {
            assertEquals(30_000, ImportEngineImpl.TIMEOUT_MS)
        }

        @Test
        @DisplayName("max size is 20 MB")
        fun maxSizeIs20Mb() {
            assertEquals(20L * 1024 * 1024, ImportEngineImpl.MAX_SIZE_BYTES)
        }
    }

    @Nested
    @DisplayName("Full Pipeline Integration")
    inner class FullPipeline {
        @Test
        @DisplayName("full import with real RecognitionEngine")
        fun fullImportWithRealRecognition() = runTest {
            engine.mockFetchResult = """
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

            val result = engine.importFromUrl("https://recipe-site.de/protein-pancakes")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals("Protein-Pfannkuchen", recipe.title)
            assertTrue(recipe.ingredients.isNotEmpty())
            assertTrue(recipe.steps.isNotEmpty())
            assertEquals(2, recipe.servings)
            assertEquals(15, recipe.prepTimeMinutes)
            assertEquals("https://recipe-site.de/protein-pancakes", recipe.source)
            assertNotNull(recipe.createdAt)
            assertNotNull(recipe.updatedAt)
        }

        @Test
        @DisplayName("import fails when fetched content has too few words")
        fun importFailsWhenContentTooShort() = runTest {
            engine.mockFetchResult = "ab"
            engine.mockRecognitionResult = null // Use real RecognitionEngine
            val result = engine.importFromUrl("https://example.com/bad-page")
            assertTrue(result is ImportResult.Error)
        }
    }
}

/**
 * Testable wrapper that replicates the URL import logic from [ImportEngineImpl]
 * without requiring an Android Context or network access.
 * The validation flow, error codes, and result building are identical.
 */
class TestableUrlImportEngine(
    private val recognitionEngine: RecognitionEngine
) {
    var mockFetchResult: String? = null
    var mockFetchException: Exception? = null
    var mockRecognitionResult: RecognitionResult? = null

    suspend fun importFromUrl(url: String): ImportResult {
        // 1. Validate URL format (same logic as ImportEngineImpl)
        val parsedUrl = try {
            URL(url)
        } catch (e: MalformedURLException) {
            return ImportResult.Error(ImportEngineImpl.ERROR_INVALID_URL)
        }

        if (parsedUrl.protocol != "http" && parsedUrl.protocol != "https") {
            return ImportResult.Error(ImportEngineImpl.ERROR_INVALID_URL)
        }

        // 2. Fetch content (mocked)
        val responseBody: String = try {
            fetchUrl()
        } catch (e: SocketTimeoutException) {
            return ImportResult.Error(ImportEngineImpl.ERROR_TIMEOUT)
        } catch (e: IOException) {
            return ImportResult.Error(ImportEngineImpl.ERROR_CONNECTION_FAILED)
        }

        // 3. Invoke RecognitionEngine
        val result = mockRecognitionResult ?: recognitionEngine.recognize(responseBody)

        // 4. Build and validate result (same logic as ImportEngineImpl.validateAndBuildRecipe)
        return buildImportResult(result, source = url)
    }

    private fun fetchUrl(): String {
        mockFetchException?.let { throw it }
        return mockFetchResult ?: throw IOException("No mock result set")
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
                val recipe = com.rezeptbibliothek.app.domain.model.Recipe(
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
