package com.rezeptbibliothek.app.import_engine

import com.rezeptbibliothek.app.domain.RecognitionEngine
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.ImportResult
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.NutritionValues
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
 * Unit tests for [ImportEngineImpl].
 * Tests importFromText and validateAndBuildRecipe logic using a fake RecognitionEngine.
 *
 * Note: importFromClipboard and importFromShareIntent require Android instrumented
 * tests due to ClipboardManager and Intent dependencies.
 */
@DisplayName("ImportEngineImpl")
class ImportEngineImplTest {

    private lateinit var fakeRecognitionEngine: FakeRecognitionEngine
    private lateinit var importEngine: ImportEngineImpl

    @BeforeEach
    fun setup() {
        fakeRecognitionEngine = FakeRecognitionEngine()
        // Create ImportEngineImpl for testing importFromText.
        // importFromText does not access context, so we use a test helper.
        importEngine = createTestImportEngine(fakeRecognitionEngine)
    }

    @Nested
    @DisplayName("importFromText")
    inner class ImportFromText {

        @Test
        @DisplayName("returns error for empty content")
        fun returnsErrorForEmptyContent() = runTest {
            val result = importEngine.importFromText("")
            assertTrue(result is ImportResult.Error)
            val error = result as ImportResult.Error
            assertTrue(error.message.contains("Kein Text"))
        }

        @Test
        @DisplayName("returns error for whitespace-only content")
        fun returnsErrorForWhitespaceOnly() = runTest {
            val result = importEngine.importFromText("   \n\t  ")
            assertTrue(result is ImportResult.Error)
        }

        @Test
        @DisplayName("returns error when recognition engine fails")
        fun returnsErrorWhenRecognitionFails() = runTest {
            fakeRecognitionEngine.nextResult =
                RecognitionResult.Error("Inhalt zu kurz: Mindestens 3 erkennbare Wörter erforderlich.")

            val result = importEngine.importFromText("some content")
            assertTrue(result is ImportResult.Error)
            assertEquals(
                "Inhalt zu kurz: Mindestens 3 erkennbare Wörter erforderlich.",
                (result as ImportResult.Error).message
            )
        }

        @Test
        @DisplayName("returns error when recognition succeeds but title is null")
        fun returnsErrorWhenTitleIsNull() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = null,
                ingredients = listOf(Ingredient(name = "Mehl", amount = 200.0, unit = "g"))
            )

            val result = importEngine.importFromText("some recipe text")
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("Titel"))
        }

        @Test
        @DisplayName("returns error when recognition succeeds but title is blank")
        fun returnsErrorWhenTitleIsBlank() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "   ",
                ingredients = listOf(Ingredient(name = "Mehl", amount = 200.0, unit = "g"))
            )

            val result = importEngine.importFromText("some recipe text")
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("Titel"))
        }

        @Test
        @DisplayName("returns error when title exists but no ingredients and no steps")
        fun returnsErrorWhenNoIngredientsAndNoSteps() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Mein Rezept",
                ingredients = emptyList(),
                steps = emptyList()
            )

            val result = importEngine.importFromText("some recipe text")
            assertTrue(result is ImportResult.Error)
            val error = result as ImportResult.Error
            assertTrue(
                error.message.contains("Zutaten") || error.message.contains("Zubereitungsschritte")
            )
        }

        @Test
        @DisplayName("returns success with title and ingredients only")
        fun returnsSuccessWithTitleAndIngredients() = runTest {
            val ingredients = listOf(
                Ingredient(name = "Mehl", amount = 200.0, unit = "g"),
                Ingredient(name = "Zucker", amount = 100.0, unit = "g")
            )
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Einfacher Kuchen",
                description = "Ein leckerer Kuchen",
                ingredients = ingredients,
                steps = emptyList(),
                servings = 4
            )

            val result = importEngine.importFromText("recipe text")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals("Einfacher Kuchen", recipe.title)
            assertEquals("Ein leckerer Kuchen", recipe.description)
            assertEquals(2, recipe.ingredients.size)
            assertEquals("Mehl", recipe.ingredients[0].name)
            assertEquals(200.0, recipe.ingredients[0].amount)
            assertEquals("g", recipe.ingredients[0].unit)
            assertEquals(4, recipe.servings)
            assertTrue(recipe.steps.isEmpty())
        }

        @Test
        @DisplayName("returns success with title and steps only")
        fun returnsSuccessWithTitleAndStepsOnly() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Overnight Oats",
                ingredients = emptyList(),
                steps = listOf(
                    "Haferflocken in Schüssel geben",
                    "Milch dazu",
                    "Über Nacht stehen lassen"
                )
            )

            val result = importEngine.importFromText("recipe text")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals("Overnight Oats", recipe.title)
            assertEquals(3, recipe.steps.size)
            assertTrue(recipe.ingredients.isEmpty())
        }

        @Test
        @DisplayName("returns success with title, ingredients, and steps")
        fun returnsSuccessWithTitleIngredientsAndSteps() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Protein Shake",
                ingredients = listOf(Ingredient(name = "Proteinpulver", amount = 30.0, unit = "g")),
                steps = listOf("Alle Zutaten in Mixer geben", "30 Sekunden mixen")
            )

            val result = importEngine.importFromText("recipe text")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals("Protein Shake", recipe.title)
            assertEquals(1, recipe.ingredients.size)
            assertEquals(2, recipe.steps.size)
        }

        @Test
        @DisplayName("preserves all optional fields from recognition result")
        fun preservesAllOptionalFields() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Fitness Bowl",
                description = "High protein bowl",
                ingredients = listOf(Ingredient(name = "Quinoa", amount = 150.0, unit = "g")),
                steps = listOf("Quinoa kochen", "Gemüse anbraten"),
                servings = 2,
                prepTimeMinutes = 10,
                cookTimeMinutes = 20,
                difficulty = Difficulty.EASY,
                nutrition = NutritionValues(
                    caloriesKcal = 450.0,
                    proteinGrams = 35.0,
                    fatGrams = 15.0,
                    carbsGrams = 45.0
                ),
                suggestedCategories = listOf("High Protein", "Mittagessen"),
                suggestedTags = listOf("Fitness", "schnell")
            )

            val result = importEngine.importFromText("recipe text")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals("Fitness Bowl", recipe.title)
            assertEquals("High protein bowl", recipe.description)
            assertEquals(2, recipe.servings)
            assertEquals(10, recipe.prepTimeMinutes)
            assertEquals(20, recipe.cookTimeMinutes)
            assertEquals(Difficulty.EASY, recipe.difficulty)
            assertNotNull(recipe.nutrition)
            assertEquals(450.0, recipe.nutrition!!.caloriesKcal)
            assertEquals(35.0, recipe.nutrition!!.proteinGrams)
            assertEquals(15.0, recipe.nutrition!!.fatGrams)
            assertEquals(45.0, recipe.nutrition!!.carbsGrams)
            assertEquals(listOf("High Protein", "Mittagessen"), recipe.categories)
            assertEquals(listOf("Fitness", "schnell"), recipe.tags)
        }

        @Test
        @DisplayName("sets default servings to 1 when recognition returns null")
        fun setsDefaultServingsToOne() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Simple Recipe",
                ingredients = listOf(Ingredient(name = "Salt")),
                servings = null
            )

            val result = importEngine.importFromText("recipe text")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertEquals(1, recipe.servings)
        }

        @Test
        @DisplayName("sets createdAt and updatedAt timestamps")
        fun setsTimestamps() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Timed Recipe",
                ingredients = listOf(Ingredient(name = "Wasser"))
            )

            val beforeImport = java.time.Instant.now()
            val result = importEngine.importFromText("recipe text")
            val afterImport = java.time.Instant.now()

            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe
            assertTrue(!recipe.createdAt.isBefore(beforeImport))
            assertTrue(!recipe.createdAt.isAfter(afterImport))
            assertEquals(recipe.createdAt, recipe.updatedAt)
        }

        @Test
        @DisplayName("new recipe has correct default values")
        fun newRecipeHasDefaultValues() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Default Values Recipe",
                ingredients = listOf(Ingredient(name = "Butter", amount = 50.0, unit = "g"))
            )

            val result = importEngine.importFromText("recipe text")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals(false, recipe.isFavorite)
            assertEquals(false, recipe.isArchived)
            assertEquals(0, recipe.cookedCount)
            assertNull(recipe.lastCookedAt)
            assertEquals(0L, recipe.id)
            assertTrue(recipe.notes.isEmpty())
            assertTrue(recipe.imageRefs.isEmpty())
            assertNull(recipe.titleImageRef)
            assertNull(recipe.source)
        }

        @Test
        @DisplayName("handles null optional fields from recognition")
        fun handlesNullOptionalFields() = runTest {
            fakeRecognitionEngine.nextResult = RecognitionResult.Success(
                title = "Minimal Recipe",
                description = null,
                ingredients = listOf(Ingredient(name = "Wasser")),
                steps = emptyList(),
                servings = null,
                prepTimeMinutes = null,
                cookTimeMinutes = null,
                difficulty = null,
                nutrition = null,
                suggestedCategories = emptyList(),
                suggestedTags = emptyList()
            )

            val result = importEngine.importFromText("recipe text")
            assertTrue(result is ImportResult.Success)
            val recipe = (result as ImportResult.Success).recipe

            assertEquals("Minimal Recipe", recipe.title)
            assertNull(recipe.description)
            assertEquals(1, recipe.servings)
            assertNull(recipe.prepTimeMinutes)
            assertNull(recipe.cookTimeMinutes)
            assertNull(recipe.difficulty)
            assertNull(recipe.nutrition)
            assertTrue(recipe.categories.isEmpty())
            assertTrue(recipe.tags.isEmpty())
        }
    }

    @Nested
    @DisplayName("validateAndBuildRecipe")
    inner class ValidateAndBuildRecipe {

        @Test
        @DisplayName("rejects result with null title")
        fun rejectsNullTitle() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Success(
                    title = null,
                    ingredients = listOf(Ingredient(name = "Test"))
                )
            )
            assertTrue(result is ImportResult.Error)
        }

        @Test
        @DisplayName("rejects result with empty title")
        fun rejectsEmptyTitle() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Success(
                    title = "",
                    ingredients = listOf(Ingredient(name = "Test"))
                )
            )
            assertTrue(result is ImportResult.Error)
        }

        @Test
        @DisplayName("rejects result with no ingredients and no steps")
        fun rejectsNoIngredientsNoSteps() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Success(
                    title = "Title",
                    ingredients = emptyList(),
                    steps = emptyList()
                )
            )
            assertTrue(result is ImportResult.Error)
        }

        @Test
        @DisplayName("accepts result with title and ingredients")
        fun acceptsTitleAndIngredients() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Success(
                    title = "Good Recipe",
                    ingredients = listOf(Ingredient(name = "Salt"))
                )
            )
            assertTrue(result is ImportResult.Success)
            assertEquals("Good Recipe", (result as ImportResult.Success).recipe.title)
        }

        @Test
        @DisplayName("accepts result with title and steps")
        fun acceptsTitleAndSteps() {
            val result = importEngine.validateAndBuildRecipe(
                RecognitionResult.Success(
                    title = "Steps Recipe",
                    ingredients = emptyList(),
                    steps = listOf("Step 1")
                )
            )
            assertTrue(result is ImportResult.Success)
            assertEquals("Steps Recipe", (result as ImportResult.Success).recipe.title)
        }
    }

    @Nested
    @DisplayName("JSON and Markdown implementations")
    inner class JsonAndMarkdownImplementations {

        @Test
        @DisplayName("importFromJson rejects empty object missing required fields")
        fun importFromJsonRejectsEmptyObject() = runTest {
            val result = importEngine.importFromJson("{}")
            assertTrue(result is ImportResult.Error)
            assertTrue((result as ImportResult.Error).message.contains("title"))
        }

        @Test
        @DisplayName("importFromMarkdown parses title from heading")
        fun importFromMarkdownParsesTitle() = runTest {
            val result = importEngine.importFromMarkdown("# Title\n\n## Zutaten (1 Portion)\n\n- Mehl")
            assertTrue(result is ImportResult.Success)
            assertEquals("Title", (result as ImportResult.Success).recipe.title)
        }
    }

    /**
     * Fake RecognitionEngine that returns a configurable result.
     */
    private class FakeRecognitionEngine : RecognitionEngine {
        var nextResult: RecognitionResult = RecognitionResult.Error("No result configured")

        override suspend fun recognize(rawContent: String): RecognitionResult = nextResult
    }

    companion object {
        /**
         * Creates an ImportEngineImpl suitable for testing importFromText.
         * Uses a null context (suppressed) since importFromText never accesses it.
         * Requires android.testOptions.unitTests.isReturnDefaultValues = true.
         */
        @Suppress("UNCHECKED_CAST")
        private fun createTestImportEngine(recognitionEngine: RecognitionEngine): ImportEngineImpl {
            // The Android stub context won't be accessed by importFromText
            val nullContext = null as android.content.Context?
            return ImportEngineImpl(
                recognitionEngine = recognitionEngine,
                context = nullContext as android.content.Context
            )
        }
    }
}
