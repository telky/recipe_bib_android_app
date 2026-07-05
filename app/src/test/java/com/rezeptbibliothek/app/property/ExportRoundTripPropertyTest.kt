package com.rezeptbibliothek.app.property

import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.ImportResult
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Note
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.export.ExportEngineImpl
import com.rezeptbibliothek.app.export.PdfGenerator
import com.rezeptbibliothek.app.import_engine.ImportEngineImpl
import com.rezeptbibliothek.app.domain.ai.NoOpAIService
import com.rezeptbibliothek.app.recognition.RecognitionEngineImpl
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.orNull
import io.kotest.property.forAll
import java.time.Instant

/**
 * Property-based tests for export round-trip fidelity.
 *
 * **Validates: Requirements 18.2, 18.4, 19.1, 19.2, 23.1, 23.3, 23.4, 23.5, 23.6, 23.7**
 */
class ExportRoundTripPropertyTest : FunSpec({

    // --- Generators ---

    // German units commonly used in recipes
    val germanUnitsArb: Arb<String> = Arb.element(
        "g", "kg", "ml", "l", "EL", "TL", "Stück", "Prise", "Bund", "Packung"
    )

    val ingredientNameArb: Arb<String> = Arb.element(
        "Mehl", "Zucker", "Butter", "Milch", "Eier", "Salz", "Pfeffer",
        "Olivenöl", "Knoblauch", "Zwiebeln", "Tomaten", "Kartoffeln",
        "Hähnchenbrust", "Reis", "Nudeln", "Sahne", "Käse", "Paprika",
        "Karotten", "Brokkoli", "Spinat", "Zitrone", "Ingwer", "Petersilie"
    )

    val ingredientArb: Arb<Ingredient> = arbitrary {
        val name = ingredientNameArb.bind()
        val amount = Arb.double(range = 0.01..9999.0)
            .map { Math.round(it * 100.0) / 100.0 } // ensure 2 decimal places max
            .orNull(nullProbability = 0.2).bind()
        val unit = if (amount != null) {
            germanUnitsArb.orNull(nullProbability = 0.1).bind()
        } else {
            null
        }
        Ingredient(name = name, amount = amount, unit = unit)
    }

    val nutritionArb: Arb<NutritionValues> = arbitrary {
        NutritionValues(
            caloriesKcal = Arb.double(range = 1.0..2000.0)
                .map { Math.round(it * 100.0) / 100.0 }
                .orNull(nullProbability = 0.3).bind(),
            proteinGrams = Arb.double(range = 0.1..200.0)
                .map { Math.round(it * 100.0) / 100.0 }
                .orNull(nullProbability = 0.3).bind(),
            fatGrams = Arb.double(range = 0.1..200.0)
                .map { Math.round(it * 100.0) / 100.0 }
                .orNull(nullProbability = 0.3).bind(),
            carbsGrams = Arb.double(range = 0.1..500.0)
                .map { Math.round(it * 100.0) / 100.0 }
                .orNull(nullProbability = 0.3).bind()
        )
    }

    val noteArb: Arb<Note> = arbitrary {
        val content = Arb.element(
            "Sehr lecker!", "Beim nächsten Mal mehr Salz.", "Gut für Gäste.",
            "Kinder lieben es.", "Variante mit Paprika probieren.",
            "Zubereitungszeit war kürzer als erwartet."
        ).bind()
        Note(
            id = 0,
            content = content,
            createdAt = Arb.element(
                Instant.parse("2024-01-15T10:00:00Z"),
                Instant.parse("2024-03-22T14:30:00Z"),
                Instant.parse("2024-06-01T08:15:00Z"),
                Instant.parse("2024-09-10T18:45:00Z")
            ).bind()
        )
    }

    val difficultyArb: Arb<Difficulty> = Arb.element(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD)

    val recipeTitleArb: Arb<String> = Arb.element(
        "Spaghetti Bolognese", "Kartoffelsuppe", "Apfelkuchen",
        "Hähnchen Curry", "Gemüsepfanne", "Linsensuppe",
        "Schokoladenmousse", "Rindergulasch", "Pilzrisotto",
        "Griechischer Salat", "Lachs mit Dill", "Bauernbrot"
    )

    val categoryArb: Arb<String> = Arb.element(
        "Hauptgericht", "Vorspeise", "Dessert", "Snack", "Frühstück",
        "Suppe", "Salat", "Beilage", "Getränk", "Backen"
    )

    val tagArb: Arb<String> = Arb.element(
        "schnell", "vegetarisch", "vegan", "glutenfrei", "laktosefrei",
        "proteinreich", "lowcarb", "highprotein", "familienfreundlich", "meal-prep"
    )

    val stepArb: Arb<String> = Arb.element(
        "Wasser zum Kochen bringen",
        "Zwiebeln fein würfeln",
        "Öl in einer Pfanne erhitzen",
        "Gemüse waschen und schneiden",
        "Alles gut vermischen",
        "Bei 180 Grad 30 Minuten backen",
        "Mit Salz und Pfeffer abschmecken",
        "Auf Tellern anrichten und servieren",
        "Reis nach Packungsanleitung kochen",
        "Sauce einreduzieren lassen"
    )

    /**
     * Generates valid Recipe objects suitable for export round-trip testing.
     * Avoids characters and patterns that would break Markdown parsing.
     */
    val recipeArb: Arb<Recipe> = arbitrary {
        val title = recipeTitleArb.bind()
        val description = Arb.element(
            "Ein klassisches Familienrezept", "Schnell und einfach zubereitet",
            "Perfekt für den Sommer", "Ideal als Meal-Prep", null
        ).bind()
        val ingredients = Arb.list(ingredientArb, range = 1..10).bind()
        val steps = Arb.list(stepArb, range = 0..10).bind()
        val servings = Arb.int(range = 1..99).bind()
        val prepTimeMinutes = Arb.int(range = 5..120).orNull(nullProbability = 0.3).bind()
        val cookTimeMinutes = Arb.int(range = 5..240).orNull(nullProbability = 0.3).bind()
        val difficulty = difficultyArb.orNull(nullProbability = 0.3).bind()
        val nutrition = nutritionArb.orNull(nullProbability = 0.4).bind()
        val categories = Arb.list(categoryArb, range = 0..3).bind().distinct()
        val tags = Arb.list(tagArb, range = 0..5).bind().distinct()
        val notes = Arb.list(noteArb, range = 0..3).bind()
        val isFavorite = Arb.boolean().bind()
        val cookedCount = Arb.int(range = 0..100).bind()
        val now = Instant.parse("2024-06-15T12:00:00Z")

        Recipe(
            id = Arb.int(range = 1..10000).bind().toLong(),
            title = title,
            description = description,
            ingredients = ingredients,
            steps = steps,
            servings = servings,
            prepTimeMinutes = prepTimeMinutes,
            cookTimeMinutes = cookTimeMinutes,
            difficulty = difficulty,
            nutrition = nutrition,
            categories = categories,
            tags = tags,
            notes = notes,
            imageRefs = emptyList(),
            titleImageRef = null,
            source = null,
            isFavorite = isFavorite,
            isArchived = Arb.boolean().bind(),
            cookedCount = cookedCount,
            lastCookedAt = null,
            createdAt = now,
            updatedAt = now
        )
    }

    // --- Setup ---

    val pdfGenerator = PdfGenerator()
    val exportEngine = ExportEngineImpl(pdfGenerator)
    val recognitionEngine = RecognitionEngineImpl(NoOpAIService())
    val importEngine = createTestImportEngine(recognitionEngine)

    // --- Property 1: JSON Round-Trip Fidelity ---

    test("Property 1: JSON Round-Trip Fidelity - export to JSON then import produces structurally equal Recipe") {
        /**
         * **Validates: Requirements 18.2, 19.1, 23.1, 23.3, 23.4**
         *
         * Property: For any valid Recipe object R, exporting R to JSON via ExportEngineImpl
         * and then parsing that JSON back via ImportEngineImpl.importFromJson() SHALL produce
         * a Recipe object structurally equal to R — all field names, values, data types, and
         * collection ordering are identical.
         *
         * Note: id is reset to 0 on import, isArchived is reset to false.
         */
        forAll(recipeArb) { recipe ->
            val jsonString = exportEngine.exportToJson(recipe)
            val importResult = importEngine.importFromJson(jsonString)

            importResult.shouldBeInstanceOf<ImportResult.Success>()
            val imported = (importResult as ImportResult.Success).recipe

            // id is reset to 0 on import
            // isArchived is reset to false on import
            val expected = recipe.copy(id = 0, isArchived = false)

            imported.title shouldBe expected.title
            imported.description shouldBe expected.description
            imported.ingredients shouldBe expected.ingredients
            imported.steps shouldBe expected.steps
            imported.servings shouldBe expected.servings
            imported.prepTimeMinutes shouldBe expected.prepTimeMinutes
            imported.cookTimeMinutes shouldBe expected.cookTimeMinutes
            imported.difficulty shouldBe expected.difficulty
            imported.nutrition shouldBe expected.nutrition
            imported.categories shouldBe expected.categories
            imported.tags shouldBe expected.tags
            imported.isFavorite shouldBe expected.isFavorite
            imported.cookedCount shouldBe expected.cookedCount
            imported.imageRefs shouldBe expected.imageRefs
            imported.titleImageRef shouldBe expected.titleImageRef
            imported.source shouldBe expected.source
            imported.createdAt shouldBe expected.createdAt
            imported.updatedAt shouldBe expected.updatedAt

            // Verify notes (id is reset to 0)
            imported.notes.size shouldBe expected.notes.size
            imported.notes.zip(expected.notes).all { (imp, exp) ->
                imp.content == exp.content && imp.createdAt == exp.createdAt
            } shouldBe true

            true
        }
    }

    // --- Property 2: Markdown Round-Trip Semantic Equivalence ---

    test("Property 2: Markdown Round-Trip Semantic Equivalence - export to Markdown then import preserves semantics") {
        /**
         * **Validates: Requirements 18.4, 19.2, 23.5, 23.6, 23.7**
         *
         * Property: For any valid Recipe object R, exporting R to Markdown via ExportEngineImpl
         * and then parsing that Markdown back via ImportEngineImpl.importFromMarkdown() SHALL
         * produce a Recipe object semantically equal to R — title, ingredients (name/amount/unit),
         * steps, servings, nutrition values, prep/cook time, difficulty, categories, tags, notes
         * content are all preserved. Formatting whitespace may differ.
         */
        // Use a constrained recipe generator that always has ingredients (required for MD round-trip)
        val markdownRecipeArb: Arb<Recipe> = arbitrary {
            val title = recipeTitleArb.bind()
            val description = Arb.element(
                "Ein klassisches Familienrezept", "Schnell und einfach zubereitet",
                "Perfekt für den Sommer", null
            ).bind()
            val ingredients = Arb.list(ingredientArb, range = 1..8).bind()
            val steps = Arb.list(stepArb, range = 1..8).bind()
            val servings = Arb.int(range = 1..99).bind()
            val prepTimeMinutes = Arb.int(range = 5..120).orNull(nullProbability = 0.3).bind()
            val cookTimeMinutes = Arb.int(range = 5..240).orNull(nullProbability = 0.3).bind()
            val difficulty = difficultyArb.orNull(nullProbability = 0.3).bind()
            val nutrition = nutritionArb.orNull(nullProbability = 0.4).bind()
            val categories = Arb.list(categoryArb, range = 0..3).bind().distinct()
            val tags = Arb.list(tagArb, range = 0..5).bind().distinct()
            val notes = Arb.list(noteArb, range = 0..3).bind()
            val now = Instant.parse("2024-06-15T12:00:00Z")

            Recipe(
                id = 1,
                title = title,
                description = description,
                ingredients = ingredients,
                steps = steps,
                servings = servings,
                prepTimeMinutes = prepTimeMinutes,
                cookTimeMinutes = cookTimeMinutes,
                difficulty = difficulty,
                nutrition = nutrition,
                categories = categories,
                tags = tags,
                notes = notes,
                imageRefs = emptyList(),
                titleImageRef = null,
                source = null,
                isFavorite = false,
                isArchived = false,
                cookedCount = 0,
                lastCookedAt = null,
                createdAt = now,
                updatedAt = now
            )
        }

        forAll(markdownRecipeArb) { recipe ->
            val markdown = exportEngine.exportToMarkdown(recipe)
            val importResult = importEngine.importFromMarkdown(markdown)

            importResult.shouldBeInstanceOf<ImportResult.Success>()
            val imported = (importResult as ImportResult.Success).recipe

            // Title must match exactly
            imported.title shouldBe recipe.title

            // Description
            imported.description shouldBe recipe.description

            // Servings
            imported.servings shouldBe recipe.servings

            // Steps
            imported.steps shouldBe recipe.steps

            // Ingredients: semantic equivalence (name, amount, unit)
            imported.ingredients.size shouldBe recipe.ingredients.size
            imported.ingredients.zip(recipe.ingredients).all { (imp, orig) ->
                imp.name == orig.name &&
                    amountsEqual(imp.amount, orig.amount) &&
                    imp.unit == orig.unit
            } shouldBe true

            // Nutrition values
            if (recipe.nutrition != null && hasAnyNutritionValue(recipe.nutrition!!)) {
                imported.nutrition shouldBe recipe.nutrition
            }

            // Prep/cook time
            imported.prepTimeMinutes shouldBe recipe.prepTimeMinutes
            imported.cookTimeMinutes shouldBe recipe.cookTimeMinutes

            // Difficulty
            imported.difficulty shouldBe recipe.difficulty

            // Categories
            imported.categories shouldBe recipe.categories

            // Tags
            imported.tags shouldBe recipe.tags

            // Notes content (dates may lose time precision due to dd.MM.yyyy format)
            imported.notes.size shouldBe recipe.notes.size
            imported.notes.zip(recipe.notes).all { (imp, orig) ->
                imp.content == orig.content
            } shouldBe true

            true
        }
    }
}) {
    companion object {
        /**
         * Creates an ImportEngineImpl suitable for JVM unit testing.
         * Context is null (cast to non-null) — only importFromJson and importFromMarkdown are safe.
         */
        @Suppress("UNCHECKED_CAST")
        private fun createTestImportEngine(recognitionEngine: RecognitionEngineImpl): ImportEngineImpl {
            val nullContext = null as android.content.Context?
            return ImportEngineImpl(
                recognitionEngine = recognitionEngine,
                context = nullContext as android.content.Context
            )
        }

        /**
         * Compares two nullable Double amounts with tolerance for floating-point formatting.
         * The export engine formats with up to 2 decimal places and strips trailing zeros,
         * so re-parsing should match within a small epsilon.
         */
        private fun amountsEqual(a: Double?, b: Double?): Boolean {
            if (a == null && b == null) return true
            if (a == null || b == null) return false
            return Math.abs(a - b) < 0.01
        }

        /**
         * Checks if any nutrition field is non-null.
         */
        private fun hasAnyNutritionValue(nutrition: NutritionValues): Boolean {
            return nutrition.caloriesKcal != null ||
                nutrition.proteinGrams != null ||
                nutrition.fatGrams != null ||
                nutrition.carbsGrams != null
        }
    }
}
