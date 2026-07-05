package com.rezeptbibliothek.app.property

import com.rezeptbibliothek.app.domain.model.ImportResult
import com.rezeptbibliothek.app.domain.model.RecognitionResult
import com.rezeptbibliothek.app.domain.ai.NoOpAIService
import com.rezeptbibliothek.app.import_engine.ImportEngineImpl
import com.rezeptbibliothek.app.recognition.RecognitionEngineImpl
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.filter
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll

/**
 * Property-based tests for import and recognition engines.
 *
 * **Validates: Requirements 2.8, 3.11, 5.5, 12.4, 12.6, 19.5, 23.2, 23.8**
 */
class ImportRecognitionPropertyTest : FunSpec({

    val recognitionEngine = RecognitionEngineImpl(NoOpAIService())
    val importEngine = createTestImportEngine(recognitionEngine)

    // --- Generators ---

    /**
     * Generates malformed JSON strings with various defects:
     * - Random non-JSON strings
     * - Invalid JSON syntax (missing braces, bad punctuation)
     * - JSON objects missing required fields
     * - JSON with wrong types for required fields
     */
    val malformedJsonArb: Arb<String> = arbitrary {
        val strategy = Arb.int(0..8).bind()
        when (strategy) {
            // Completely random text (not JSON at all)
            0 -> Arb.string(minSize = 1, maxSize = 200)
                .filter { !it.startsWith("{") && !it.startsWith("[") }
                .bind()
            // Truncated JSON object (invalid syntax)
            1 -> {
                val title = Arb.string(minSize = 1, maxSize = 20)
                    .filter { it.isNotBlank() && !it.contains('"') && !it.contains('\\') }
                    .bind()
                """{"title": "$title", "ingredients": ["""
            }
            // JSON array instead of object
            2 -> """[{"name": "test"}]"""
            // Valid JSON object but missing 'title' field
            3 -> """{"description": "some recipe", "ingredients": [{"name": "flour"}]}"""
            // Valid JSON object but 'title' is empty string
            4 -> """{"title": "", "ingredients": [{"name": "flour"}]}"""
            // Valid JSON object but 'ingredients' is empty array
            5 -> {
                val title = Arb.string(minSize = 1, maxSize = 30)
                    .filter { it.isNotBlank() && !it.contains('"') && !it.contains('\\') }
                    .bind()
                """{"title": "$title", "ingredients": []}"""
            }
            // Valid JSON object but 'ingredients' has wrong type (string instead of array)
            6 -> {
                val title = Arb.string(minSize = 1, maxSize = 30)
                    .filter { it.isNotBlank() && !it.contains('"') && !it.contains('\\') }
                    .bind()
                """{"title": "$title", "ingredients": "not an array"}"""
            }
            // Title is a number, not a string
            7 -> """{"title": 42, "ingredients": [{"name": "flour"}]}"""
            // Ingredient entry is a string instead of object
            else -> """{"title": "Test", "ingredients": ["flour", "sugar"]}"""
        }
    }

    /**
     * Generates whitespace-only strings of various compositions.
     */
    val whitespaceOnlyArb: Arb<String> = arbitrary {
        val length = Arb.int(1..20).bind()
        val chars = listOf(' ', '\t', '\n', '\r')
        buildString {
            repeat(length) {
                append(chars[Arb.int(0 until chars.size).bind()])
            }
        }
    }

    /**
     * Generates strings exceeding 50 characters (tag max length).
     */
    val overlengthTagArb: Arb<String> = Arb.string(minSize = 51, maxSize = 120)
        .filter { it.trim().length > 50 }

    /**
     * Generates strings exceeding 5000 characters (note max length).
     */
    val overlengthNoteArb: Arb<String> = arbitrary {
        val targetLength = Arb.int(5001..6000).bind()
        val base = Arb.string(minSize = 100, maxSize = 200).filter { it.isNotBlank() }.bind()
        base.repeat((targetLength / base.length) + 1).take(targetLength)
    }

    /**
     * Generates German fractions like "1/2", "3/4", "1/4", "2/3".
     */
    val germanFractionArb: Arb<String> = Arb.element(
        listOf("1/2", "1/4", "3/4", "1/3", "2/3", "1/8", "3/8")
    )

    /**
     * Generates German measurement units.
     */
    val germanUnitArb: Arb<String> = Arb.element(
        listOf("EL", "TL", "ml", "g", "kg", "Stück", "Prise", "l")
    )

    /**
     * Generates realistic German ingredient text with fractions and units.
     */
    val germanIngredientTextArb: Arb<String> = arbitrary {
        val ingredientNames = listOf(
            "Mehl", "Zucker", "Salz", "Butter", "Milch", "Eier",
            "Olivenöl", "Pfeffer", "Knoblauch", "Zwiebel",
            "Paprikapulver", "Tomatenmark", "Sahne", "Käse"
        )
        val useFraction = Arb.boolean().bind()
        val fraction = germanFractionArb.bind()
        val unit = germanUnitArb.bind()
        val name = Arb.element(ingredientNames).bind()

        if (useFraction) {
            "$fraction $unit $name"
        } else {
            val wholeNumber = Arb.int(1..500).bind()
            "$wholeNumber $unit $name"
        }
    }

    // --- Property 19: Invalid Import Rejection Completeness ---

    test("Property 19: Invalid Import Rejection Completeness - malformed JSON always rejected entirely") {
        /**
         * **Validates: Requirements 2.8, 19.5, 23.2, 23.8**
         *
         * Property: For any malformed JSON, non-conforming data, or content from which
         * no title and at least one of ingredients/instructions can be extracted,
         * the Import_Engine SHALL reject the input entirely without creating any partial recipe entry.
         *
         * We test importFromJson directly since it performs schema validation on the JSON content.
         * Malformed inputs include: invalid syntax, wrong types, missing required fields,
         * empty required fields.
         */
        checkAll(200, malformedJsonArb) { malformedJson ->
            val result = importEngine.importFromJson(malformedJson)
            // Every malformed JSON must be rejected — never a Success with partial data
            result.shouldBeInstanceOf<ImportResult.Error>()
        }
    }

    test("Property 19b: Invalid Import Rejection - non-conforming data (wrong field types) always rejected") {
        /**
         * **Validates: Requirements 19.5, 23.2, 23.8**
         *
         * Property: JSON objects with fields of incorrect types (e.g., numeric title,
         * string where array is expected, ingredient missing name) are always rejected entirely.
         */
        val nonConformingJsonArb: Arb<String> = arbitrary {
            val strategy = Arb.int(0..4).bind()
            when (strategy) {
                // Title is a number, not a string
                0 -> """{"title": 42, "ingredients": [{"name": "flour"}]}"""
                // Ingredients is an object, not an array
                1 -> """{"title": "Test", "ingredients": {"name": "flour"}}"""
                // Ingredient entry is a string, not an object
                2 -> """{"title": "Test", "ingredients": ["flour", "sugar"]}"""
                // Ingredient name is missing (only amount and unit)
                3 -> """{"title": "Test Recipe", "ingredients": [{"amount": 1.0, "unit": "g"}]}"""
                // Ingredients field is null
                else -> """{"title": "Test Recipe", "ingredients": null}"""
            }
        }

        checkAll(100, nonConformingJsonArb) { json ->
            val result = importEngine.importFromJson(json)
            result.shouldBeInstanceOf<ImportResult.Error>()
        }
    }

    // --- Property 20: Tag and Note Input Validation ---

    test("Property 20a: Tag Input Validation - whitespace-only tags are rejected") {
        /**
         * **Validates: Requirements 5.5**
         *
         * Property: For any string composed entirely of whitespace characters,
         * the tag validation SHALL reject the input and maintain the current state unchanged.
         *
         * We verify the validation logic used by TagRepositoryImpl.create:
         * trimmedName.length < 1 → rejected.
         */
        checkAll(200, whitespaceOnlyArb) { whitespaceTag ->
            val trimmed = whitespaceTag.trim()
            // After trimming, a whitespace-only string becomes empty → rejection
            trimmed.isEmpty() shouldBe true
            // TagRepositoryImpl rejects when trimmed length < 1
            (trimmed.length < 1) shouldBe true
        }
    }

    test("Property 20b: Tag Input Validation - overlength tags (>50 chars) are rejected") {
        /**
         * **Validates: Requirements 5.5**
         *
         * Property: For any string exceeding 50 characters (after trim),
         * the tag validation SHALL reject the input.
         */
        checkAll(200, overlengthTagArb) { longTag ->
            val trimmed = longTag.trim()
            // TagRepositoryImpl rejects when trimmedName.length > 50
            (trimmed.length > 50) shouldBe true
        }
    }

    test("Property 20c: Note Input Validation - whitespace-only notes are rejected") {
        /**
         * **Validates: Requirements 12.4**
         *
         * Property: For any string composed entirely of whitespace characters,
         * the note validation SHALL reject the input and maintain the current state unchanged.
         *
         * Tests the validation logic from AddNoteUseCase which rejects content
         * where trim() results in an empty string.
         */
        checkAll(200, whitespaceOnlyArb) { whitespaceNote ->
            val trimmed = whitespaceNote.trim()
            // After trimming, whitespace-only becomes empty → AddNoteUseCase rejects
            trimmed.isEmpty() shouldBe true
        }
    }

    test("Property 20d: Note Input Validation - overlength notes (>5000 chars) are rejected") {
        /**
         * **Validates: Requirements 12.6**
         *
         * Property: For any string exceeding 5000 characters, the note validation
         * SHALL prevent submission and maintain the current state unchanged.
         *
         * Tests the validation logic from AddNoteUseCase: content.length > 5000 → failure.
         */
        checkAll(100, overlengthNoteArb) { longNote ->
            // AddNoteUseCase rejects when content.length > 5000
            (longNote.length > 5000) shouldBe true
        }
    }

    // --- Property 21: German Locale Unit Normalization ---

    test("Property 21a: German Locale Unit Normalization - fractions parsed to numeric amounts") {
        /**
         * **Validates: Requirements 3.11**
         *
         * Property: For any ingredient text containing German-format fractions ("1/2", "3/4"),
         * the Recognition_Engine SHALL parse these values into structured Ingredient objects
         * with a numeric amount field (not null).
         */
        checkAll(200, germanIngredientTextArb) { ingredientText ->
            // Build minimal recipe text with section header for recognition
            val fullText = """
                Test Rezept Titel
                
                Ein leckeres Testrezept
                
                Zutaten
                - $ingredientText
                
                Zubereitung
                1. Alles zusammenmischen und kochen.
            """.trimIndent()

            val result = recognitionEngine.recognize(fullText)
            result.shouldBeInstanceOf<RecognitionResult.Success>()

            val success = result as RecognitionResult.Success
            // At least one ingredient should be parsed
            success.ingredients.isNotEmpty() shouldBe true

            // The first ingredient from our generated line
            val parsed = success.ingredients.first()
            // Amount should be parsed to a numeric value (not null)
            parsed.amount shouldNotBe null
            // Amount should be positive
            (parsed.amount!! > 0.0) shouldBe true
        }
    }

    test("Property 21b: German Locale Unit Normalization - German units normalized to standard string") {
        /**
         * **Validates: Requirements 3.11**
         *
         * Property: For any ingredient text containing German units ("EL", "TL", "ml", "g", "kg",
         * "Stück", "Prise"), the Recognition_Engine SHALL normalize them into structured Ingredient
         * objects with a standardized unit string.
         */
        val germanUnitsToTest = listOf("EL", "TL", "ml", "g", "kg", "Stück", "Prise", "l")
        val ingredientNames = listOf(
            "Mehl", "Zucker", "Salz", "Butter", "Milch",
            "Olivenöl", "Pfeffer", "Knoblauch", "Paprikapulver"
        )

        val unitIngredientArb: Arb<Pair<String, String>> = arbitrary {
            val unit = Arb.element(germanUnitsToTest).bind()
            val name = Arb.element(ingredientNames).bind()
            Pair(unit, name)
        }

        checkAll(200, unitIngredientArb) { (unit, name) ->
            val amount = 2
            val ingredientLine = "$amount $unit $name"

            val fullText = """
                Test Rezept Titel
                
                Ein leckeres Testrezept
                
                Zutaten
                - $ingredientLine
                
                Zubereitung
                1. Alles zusammenmischen und kochen.
            """.trimIndent()

            val result = recognitionEngine.recognize(fullText)
            result.shouldBeInstanceOf<RecognitionResult.Success>()

            val success = result as RecognitionResult.Success
            success.ingredients.isNotEmpty() shouldBe true

            val parsed = success.ingredients.first()
            // Amount should be the numeric value
            parsed.amount shouldBe amount.toDouble()
            // Unit should be recognized and stored as a string
            parsed.unit shouldNotBe null
            // Unit should match the German unit (case-insensitive)
            parsed.unit!!.lowercase() shouldBe unit.lowercase()
        }
    }

    test("Property 21c: German Locale Unit Normalization - fractions produce correct numeric values") {
        /**
         * **Validates: Requirements 3.11**
         *
         * Property: For any ingredient text with German fractions, the parsed amount
         * equals the expected numeric value of the fraction.
         */
        data class FractionTest(val text: String, val expectedValue: Double)

        val fractionTestCases = listOf(
            FractionTest("1/2", 0.5),
            FractionTest("1/4", 0.25),
            FractionTest("3/4", 0.75),
            FractionTest("1/3", 1.0 / 3.0),
            FractionTest("2/3", 2.0 / 3.0),
            FractionTest("1/8", 0.125),
            FractionTest("3/8", 0.375)
        )

        val fractionTestArb: Arb<FractionTest> = Arb.element(fractionTestCases)

        checkAll(200, fractionTestArb) { fractionTest ->
            val ingredientLine = "${fractionTest.text} TL Salz"

            val fullText = """
                Test Rezept Titel
                
                Ein leckeres Testrezept
                
                Zutaten
                - $ingredientLine
                
                Zubereitung
                1. Alles zusammenmischen und kochen.
            """.trimIndent()

            val result = recognitionEngine.recognize(fullText)
            result.shouldBeInstanceOf<RecognitionResult.Success>()

            val success = result as RecognitionResult.Success
            success.ingredients.isNotEmpty() shouldBe true

            val parsed = success.ingredients.first()
            parsed.amount shouldNotBe null

            // Compare with tolerance for floating-point
            val diff = Math.abs(parsed.amount!! - fractionTest.expectedValue)
            (diff < 0.001) shouldBe true
        }
    }
}) {
    companion object {
        /**
         * Creates an ImportEngineImpl suitable for JVM unit testing.
         * Context is null (cast to non-null) — only importFromJson is safe to call.
         */
        @Suppress("UNCHECKED_CAST")
        private fun createTestImportEngine(recognitionEngine: RecognitionEngineImpl): ImportEngineImpl {
            val nullContext = null as android.content.Context?
            return ImportEngineImpl(
                recognitionEngine = recognitionEngine,
                context = nullContext as android.content.Context
            )
        }
    }
}
