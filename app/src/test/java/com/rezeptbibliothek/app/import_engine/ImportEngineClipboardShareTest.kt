package com.rezeptbibliothek.app.import_engine

import com.rezeptbibliothek.app.domain.RecognitionEngine
import com.rezeptbibliothek.app.domain.model.ImportResult
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.RecognitionResult
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/**
 * Unit tests for ImportEngineImpl's text import and validation behavior as exercised
 * by the clipboard and share intent import paths.
 *
 * The clipboard and share intent methods are thin wrappers that:
 * 1. Extract text from their source (ClipboardManager or Intent)
 * 2. Delegate to importFromText
 *
 * Since Android framework classes (Intent, ClipboardManager) are unavailable in JVM tests,
 * we test the validation and recognition delegation logic that all import paths share.
 * Instrumented tests cover the actual clipboard/intent integration.
 *
 * Requirements validated: 2.1, 2.4, 2.5, 2.7, 2.8, 2.10
 */
@DisplayName("ImportEngineImpl - Text/Clipboard/Share Import Validation")
class ImportEngineClipboardShareTest {

    private lateinit var fakeRecognitionEngine: FakeRecognitionEngine
    private lateinit var importEngine: ImportEngineImpl

    @BeforeEach
    fun setup() {
        fakeRecognitionEngine = FakeRecognitionEngine()
        importEngine = ImportEngineTestHelper.createForTesting(fakeRecognitionEngine)
    }

    @Nested
    @DisplayName("Requirement 2.1 - Text content import")
    inner class TextContentImport {

        @Test
        @DisplayName("invokes RecognitionEngine for structuring raw text")
        fun invokesRecognitionEngineForStructuring() = runTest {
            var recognizeCalled = false
            var receivedContent: String? = null

            val trackingEngine = object : RecognitionEngine {
                override suspend fun recognize(rawContent: String): RecognitionResult {
                    recognizeCalled = true
                    receivedContent = rawContent
                    return RecognitionResult.Success(
                        title = "Tracked Recipe",
                        ingredients = listOf(Ingredient(name = "Mehl", amount = 200.0, unit = "g"))
                    )
                }
            }

            val engine = ImportEngineTestHelper.createForTesting(trackingEngine)
            val inputText = "Mein Rezept\nZutaten\n200g Mehl"

            engine.importFromText(inputText)

            assertTrue(recognizeCalled, "RecognitionEngine.recognize should be called")
            assertEquals(inputText, receivedContent, "Raw text should be passed to recognition engine")
        }

        @Test
        @DisplayName("successful text import builds recipe from recognition result")
        fun successfulTextImportBuildsRecipe() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Protein Shake",
                description = "Post-workout recovery",
                ingredients = listOf(
                    Ingredient(name = "Proteinpulver", amount = 30.0, unit = "g"),
                    Ingredient(name = "Milch", amount = 300.0, unit = "ml")
                ),
                steps = listOf("Alle Zutaten in den Mixer geben", "30 Sekunden mixen"),
                servings = 1,
                prepTimeMinutes = 5
            )

            val result = importEngine.importFromText("Protein Shake recipe text")
            assertTrue(result is ImportResult.Success)

            val recipe = (result as ImportResult.Success).recipe
            assertEquals("Protein Shake", recipe.title)
            assertEquals("Post-workout recovery", recipe.description)
            assertEquals(2, recipe.ingredients.size)
            assertEquals(2, recipe.steps.size)
            assertEquals(1, recipe.servings)
            assertEquals(5, recipe.prepTimeMinutes)
        }
    }

    @Nested
    @DisplayName("Requirement 2.7 - RecognitionEngine invocation")
    inner class RecognitionEngineInvocation {

        @Test
        @DisplayName("recognition engine structures all available fields")
        fun recognitionEngineStructuresAllFields() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Full Recipe",
                description = "Complete recipe with all fields",
                ingredients = listOf(Ingredient(name = "Quinoa", amount = 150.0, unit = "g")),
                steps = listOf("Quinoa kochen", "Gemüse anbraten"),
                servings = 2,
                prepTimeMinutes = 10,
                cookTimeMinutes = 20,
                suggestedCategories = listOf("High Protein"),
                suggestedTags = listOf("schnell", "Fitness")
            )

            val result = importEngine.importFromText("Full recipe content")
            assertTrue(result is ImportResult.Success)

            val recipe = (result as ImportResult.Success).recipe
            assertEquals(2, recipe.servings)
            assertEquals(10, recipe.prepTimeMinutes)
            assertEquals(20, recipe.cookTimeMinutes)
            assertEquals(listOf("High Protein"), recipe.categories)
            assertEquals(listOf("schnell", "Fitness"), recipe.tags)
        }

        @Test
        @DisplayName("recognition error is propagated as import error")
        fun recognitionErrorPropagated() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Error(
                "Inhalt zu kurz: Mindestens 3 erkennbare Wörter erforderlich."
            )

            val result = importEngine.importFromText("ab cd ef")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                "Inhalt zu kurz: Mindestens 3 erkennbare Wörter erforderlich.",
                (result as ImportResult.Error).message
            )
        }
    }

    @Nested
    @DisplayName("Requirement 2.8 - Invalid import rejection (no partial entries)")
    inner class InvalidImportRejection {

        @Test
        @DisplayName("rejects empty content without creating partial entries")
        fun rejectsEmptyContent() = runTest {
            val result = importEngine.importFromText("")
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("Kein Text"))
        }

        @Test
        @DisplayName("rejects whitespace-only content without creating partial entries")
        fun rejectsWhitespaceOnly() = runTest {
            val result = importEngine.importFromText("   \n\t  ")
            assertTrue(result is ImportResult.Error)
        }

        @Test
        @DisplayName("rejects when recognition produces no title")
        fun rejectsNoTitle() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = null,
                ingredients = listOf(Ingredient(name = "Mehl", amount = 200.0, unit = "g"))
            )

            val result = importEngine.importFromText("content with ingredients but no title")
            assertTrue(result is ImportResult.Error)
        }

        @Test
        @DisplayName("rejects when recognition produces blank title")
        fun rejectsBlankTitle() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "   ",
                ingredients = listOf(Ingredient(name = "Mehl"))
            )

            val result = importEngine.importFromText("content")
            assertTrue(result is ImportResult.Error)
        }

        @Test
        @DisplayName("rejects when title present but no ingredients and no steps")
        fun rejectsTitleWithoutIngredientsOrSteps() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Only Title",
                ingredients = emptyList(),
                steps = emptyList()
            )

            val result = importEngine.importFromText("Only Title with random text")
            assertTrue(result is ImportResult.Error)
            assertTrue(
                (result as ImportResult.Error).message.contains("Zutaten") ||
                    result.message.contains("Zubereitungsschritte") ||
                    result.message.contains("Daten")
            )
        }

        @Test
        @DisplayName("accepts title + ingredients only (valid minimum)")
        fun acceptsTitleAndIngredients() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Valid Recipe",
                ingredients = listOf(Ingredient(name = "Salz")),
                steps = emptyList()
            )

            val result = importEngine.importFromText("Valid Recipe\nSalz")
            assertTrue(result is ImportResult.Success)
        }

        @Test
        @DisplayName("accepts title + steps only (valid minimum)")
        fun acceptsTitleAndSteps() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Steps Recipe",
                ingredients = emptyList(),
                steps = listOf("Schritt 1")
            )

            val result = importEngine.importFromText("Steps Recipe\n1. Schritt 1")
            assertTrue(result is ImportResult.Success)
        }
    }

    @Nested
    @DisplayName("Requirement 2.10 - Recipe presented for review before saving")
    inner class RecipePresentedForReview {

        @Test
        @DisplayName("successful import returns recipe object without persisting")
        fun importReturnsRecipeWithoutPersisting() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Review Recipe",
                ingredients = listOf(Ingredient(name = "Butter", amount = 50.0, unit = "g")),
                steps = listOf("Butter schmelzen")
            )

            val result = importEngine.importFromText("Review Recipe text")
            assertTrue(result is ImportResult.Success)

            val recipe = (result as ImportResult.Success).recipe
            // id = 0 means not persisted yet
            assertEquals(0L, recipe.id)
            assertEquals("Review Recipe", recipe.title)
        }

        @Test
        @DisplayName("returned recipe has all fields for user review")
        fun returnedRecipeHasAllFieldsForReview() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Complete Review",
                description = "A detailed description",
                ingredients = listOf(
                    Ingredient(name = "Reis", amount = 200.0, unit = "g"),
                    Ingredient(name = "Sojasoße", amount = 2.0, unit = "EL")
                ),
                steps = listOf("Reis kochen", "Soße hinzufügen"),
                servings = 3,
                prepTimeMinutes = 5,
                cookTimeMinutes = 15,
                suggestedCategories = listOf("Mittagessen"),
                suggestedTags = listOf("schnell")
            )

            val result = importEngine.importFromText("Complete recipe content")
            assertTrue(result is ImportResult.Success)

            val recipe = (result as ImportResult.Success).recipe
            assertEquals("Complete Review", recipe.title)
            assertEquals("A detailed description", recipe.description)
            assertEquals(2, recipe.ingredients.size)
            assertEquals("Reis", recipe.ingredients[0].name)
            assertEquals(200.0, recipe.ingredients[0].amount)
            assertEquals("g", recipe.ingredients[0].unit)
            assertEquals(2, recipe.steps.size)
            assertEquals(3, recipe.servings)
            assertEquals(5, recipe.prepTimeMinutes)
            assertEquals(15, recipe.cookTimeMinutes)
            assertEquals(listOf("Mittagessen"), recipe.categories)
            assertEquals(listOf("schnell"), recipe.tags)
        }
    }

    @Nested
    @DisplayName("Requirement 2.4/2.5 - Clipboard and share intent paths")
    inner class ClipboardAndSharePaths {

        @Test
        @DisplayName("importFromClipboard returns error when context clipboard is null")
        fun clipboardReturnsErrorWhenNoData() = runTest {
            // With null context and isReturnDefaultValues=true, clipboard will not have data
            val result = importEngine.importFromClipboard()
            assertTrue(result is ImportResult.Error)
            // Error should indicate no clipboard data
            assertTrue(
                (result as ImportResult.Error).message.contains("Zwischenablage") ||
                    result.message.contains("Clipboard") ||
                    result.message.contains("Daten")
            )
        }

        @Test
        @DisplayName("importFromShareIntent returns error for empty intent")
        fun shareIntentReturnsErrorForEmptyIntent() = runTest {
            // With isReturnDefaultValues=true, Intent methods return null/defaults
            val intent = android.content.Intent()
            val result = importEngine.importFromShareIntent(intent)
            assertTrue(result is ImportResult.Error)
        }
    }

    @Nested
    @DisplayName("validateAndBuildRecipe - direct validation")
    inner class ValidateAndBuildRecipe {

        @Test
        @DisplayName("propagates recognition error unchanged")
        fun propagatesRecognitionError() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Error("Some error message")
            )
            assertTrue(result is ImportResult.Error)
            assertEquals("Some error message", (result as ImportResult.Error).message)
        }

        @Test
        @DisplayName("stores source URL when provided")
        fun storesSourceUrl() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Success(
                    title = "Web Recipe",
                    ingredients = listOf(Ingredient(name = "Zucker")),
                    steps = emptyList()
                ),
                source = "https://example.com/recipe"
            )
            assertTrue(result is ImportResult.Success)
            assertEquals("https://example.com/recipe", (result as ImportResult.Success).recipe.source)
        }

        @Test
        @DisplayName("sets null source when not provided")
        fun setsNullSourceWhenNotProvided() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Success(
                    title = "Local Recipe",
                    ingredients = listOf(Ingredient(name = "Mehl")),
                    steps = emptyList()
                )
            )
            assertTrue(result is ImportResult.Success)
            assertNull((result as ImportResult.Success).recipe.source)
        }

        @Test
        @DisplayName("trims title whitespace")
        fun trimsTitle() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Success(
                    title = "  Padded Title  ",
                    ingredients = listOf(Ingredient(name = "Salz")),
                    steps = emptyList()
                )
            )
            assertTrue(result is ImportResult.Success)
            assertEquals("Padded Title", (result as ImportResult.Success).recipe.title)
        }

        @Test
        @DisplayName("sets default values for new recipe")
        fun setsDefaultValues() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Success(
                    title = "Defaults Recipe",
                    ingredients = listOf(Ingredient(name = "Wasser")),
                    steps = emptyList(),
                    servings = null
                )
            )
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals(0L, recipe.id)
            assertEquals(1, recipe.servings)  // defaults to 1
            assertEquals(false, recipe.isFavorite)
            assertEquals(false, recipe.isArchived)
            assertEquals(0, recipe.cookedCount)
            assertNull(recipe.lastCookedAt)
            assertTrue(recipe.notes.isEmpty())
            assertTrue(recipe.imageRefs.isEmpty())
            assertNull(recipe.titleImageRef)
        }

        @Test
        @DisplayName("excludes blank description from recipe")
        fun excludesBlankDescription() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Success(
                    title = "No Desc Recipe",
                    description = "   ",
                    ingredients = listOf(Ingredient(name = "Öl")),
                    steps = emptyList()
                )
            )
            assertTrue(result is ImportResult.Success)
            assertNull((result as ImportResult.Success).recipe.description)
        }
    }

    /**
     * Fake RecognitionEngine that returns a configurable result.
     */
    private class FakeRecognitionEngine : RecognitionEngine {
        var nextResult: RecognitionResult = RecognitionResult.Error("No result configured")

        override suspend fun recognize(rawContent: String): RecognitionResult = nextResult
    }
}
