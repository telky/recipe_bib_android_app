package com.rezeptbibliothek.app.property.generators

import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Note
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.filter
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.orNull
import io.kotest.property.arbitrary.string
import java.time.Instant

/**
 * Shared Kotest Arb generators for property-based testing throughout the project.
 *
 * **Validates: All properties** — these generators support all 21 correctness properties
 * defined in the design document by providing valid and invalid Recipe domain objects
 * for comprehensive property testing.
 */
object Generators {

    // =====================================================
    // Instant generators
    // =====================================================

    /**
     * Generates arbitrary [Instant] values within the range 2020-01-01 to 2025-12-31.
     * This provides a realistic date range for recipe creation/update timestamps.
     */
    val instantArb: Arb<Instant> = Arb.long(
        min = 1_577_836_800_000L, // 2020-01-01T00:00:00Z
        max = 1_767_225_600_000L  // 2025-12-31T00:00:00Z
    ).map { Instant.ofEpochMilli(it) }

    // =====================================================
    // Ingredient generators
    // =====================================================

    /**
     * German ingredient names commonly found in recipes.
     */
    private val ingredientNames = listOf(
        "Mehl", "Zucker", "Butter", "Milch", "Eier", "Salz", "Pfeffer",
        "Olivenöl", "Knoblauch", "Zwiebeln", "Tomaten", "Kartoffeln",
        "Hähnchenbrust", "Reis", "Nudeln", "Sahne", "Käse", "Paprika",
        "Karotten", "Brokkoli", "Spinat", "Zitrone", "Ingwer", "Petersilie",
        "Hackfleisch", "Lachs", "Tofu", "Quinoa", "Linsen", "Kichererbsen"
    )

    /**
     * Standard German measurement units.
     */
    private val germanUnits = listOf(
        "g", "kg", "ml", "l", "EL", "TL", "Stück", "Prise", "Bund", "Packung"
    )

    /**
     * Generates a valid [Ingredient] with German unit and a realistic amount.
     * Amount is rounded to 2 decimal places and constrained to 0.01–9999.0.
     */
    val ingredientArb: Arb<Ingredient> = arbitrary {
        val name = Arb.element(ingredientNames).bind()
        val amount = Arb.double(range = 0.01..9999.0)
            .map { Math.round(it * 100.0) / 100.0 }
            .orNull(nullProbability = 0.15).bind()
        val unit = if (amount != null) {
            Arb.element(germanUnits).orNull(nullProbability = 0.1).bind()
        } else {
            null
        }
        Ingredient(name = name, amount = amount, unit = unit)
    }

    // =====================================================
    // Nutrition generators
    // =====================================================

    /**
     * Generates valid [NutritionValues] with realistic ranges per portion.
     * Each field has a 30% chance of being null (nutrition info is optional).
     */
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

    // =====================================================
    // Note generators
    // =====================================================

    /**
     * Common German recipe note contents.
     */
    private val noteContents = listOf(
        "Sehr lecker!", "Beim nächsten Mal mehr Salz.", "Gut für Gäste.",
        "Kinder lieben es.", "Variante mit Paprika probieren.",
        "Zubereitungszeit war kürzer als erwartet.",
        "Passt gut zu Reis.", "Auch kalt sehr gut.",
        "Kann man gut einfrieren.", "Doppelte Menge beim nächsten Mal."
    )

    /**
     * Generates a valid [Note] with realistic content and a timestamp within 2020-2025.
     */
    val noteArb: Arb<Note> = arbitrary {
        val content = Arb.element(noteContents).bind()
        Note(
            id = 0,
            content = content,
            createdAt = instantArb.bind()
        )
    }

    // =====================================================
    // Recipe generators
    // =====================================================

    /**
     * German recipe titles.
     */
    private val recipeTitles = listOf(
        "Spaghetti Bolognese", "Kartoffelsuppe", "Apfelkuchen",
        "Hähnchen Curry", "Gemüsepfanne", "Linsensuppe",
        "Schokoladenmousse", "Rindergulasch", "Pilzrisotto",
        "Griechischer Salat", "Lachs mit Dill", "Bauernbrot",
        "Kürbissuppe", "Wiener Schnitzel", "Pfannkuchen"
    )

    /**
     * German recipe descriptions.
     */
    private val descriptions = listOf(
        "Ein klassisches Familienrezept",
        "Schnell und einfach zubereitet",
        "Perfekt für den Sommer",
        "Ideal als Meal-Prep",
        "Traditionelles deutsches Rezept",
        "Proteinreich und sättigend",
        null
    )

    /**
     * German recipe step instructions.
     */
    private val steps = listOf(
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
     * German recipe category names.
     */
    private val categories = listOf(
        "Hauptgericht", "Vorspeise", "Dessert", "Snack", "Frühstück",
        "Suppe", "Salat", "Beilage", "Getränk", "Backen"
    )

    /**
     * German recipe tag names.
     */
    private val tags = listOf(
        "schnell", "vegetarisch", "vegan", "glutenfrei", "laktosefrei",
        "proteinreich", "lowcarb", "highprotein", "familienfreundlich", "meal-prep"
    )

    /**
     * Generates a fully valid [Recipe] with all fields populated.
     * The recipe satisfies all validation constraints:
     * - Title: 1-100 characters, non-blank
     * - Ingredients: at least 1, max 100
     * - Servings: 1-999
     * - All time values within valid ranges
     */
    val recipeArb: Arb<Recipe> = arbitrary {
        val title = Arb.element(recipeTitles).bind()
        val description = Arb.element(descriptions).bind()
        val ingredients = Arb.list(ingredientArb, range = 1..10).bind()
        val recipeSteps = Arb.list(Arb.element(steps), range = 0..10).bind()
        val servings = Arb.int(range = 1..99).bind()
        val prepTimeMinutes = Arb.int(range = 5..120).orNull(nullProbability = 0.3).bind()
        val cookTimeMinutes = Arb.int(range = 5..240).orNull(nullProbability = 0.3).bind()
        val difficulty = Arb.element(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD)
            .orNull(nullProbability = 0.3).bind()
        val nutrition = nutritionArb.orNull(nullProbability = 0.4).bind()
        val recipeCategories = Arb.list(Arb.element(categories), range = 0..3).bind().distinct()
        val recipeTags = Arb.list(Arb.element(tags), range = 0..5).bind().distinct()
        val notes = Arb.list(noteArb, range = 0..3).bind()
        val isFavorite = Arb.boolean().bind()
        val isArchived = Arb.boolean().bind()
        val cookedCount = Arb.int(range = 0..100).bind()
        val createdAt = instantArb.bind()
        val updatedAt = instantArb.bind()

        Recipe(
            id = Arb.long(range = 1L..10_000L).bind(),
            title = title,
            description = description,
            ingredients = ingredients,
            steps = recipeSteps,
            servings = servings,
            prepTimeMinutes = prepTimeMinutes,
            cookTimeMinutes = cookTimeMinutes,
            difficulty = difficulty,
            nutrition = nutrition,
            categories = recipeCategories,
            tags = recipeTags,
            notes = notes,
            imageRefs = emptyList(),
            titleImageRef = null,
            source = null,
            isFavorite = isFavorite,
            isArchived = isArchived,
            cookedCount = cookedCount,
            lastCookedAt = null,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    // =====================================================
    // Invalid input generators
    // =====================================================

    /**
     * Generates blank or whitespace-only strings that should fail title validation.
     * Includes: empty string, spaces, tabs, newlines, mixed whitespace.
     */
    val emptyTitleArb: Arb<String> = arbitrary {
        val strategy = Arb.int(0..4).bind()
        when (strategy) {
            0 -> "" // empty
            1 -> " ".repeat(Arb.int(1..20).bind()) // spaces only
            2 -> "\t".repeat(Arb.int(1..5).bind()) // tabs only
            3 -> "\n".repeat(Arb.int(1..5).bind()) // newlines only
            else -> { // mixed whitespace
                val length = Arb.int(1..15).bind()
                val chars = listOf(' ', '\t', '\n', '\r')
                buildString {
                    repeat(length) {
                        append(chars[Arb.int(0 until chars.size).bind()])
                    }
                }
            }
        }
    }

    /**
     * Generates strings exceeding 100 characters that should fail title length validation.
     * Produces strings between 101 and 300 characters.
     */
    val overlengthTitleArb: Arb<String> = Arb.string(minSize = 101, maxSize = 300)
        .filter { it.trim().length > 100 }

    /**
     * Generates [Recipe] objects that fail validation:
     * - Empty/whitespace-only title
     * - Title exceeding 100 characters
     * - Empty ingredient list
     *
     * Each generated recipe violates at least one validation constraint.
     */
    val invalidRecipeArb: Arb<Recipe> = arbitrary {
        val strategy = Arb.int(0..2).bind()
        val now = instantArb.bind()

        when (strategy) {
            // Empty/whitespace title with valid ingredients
            0 -> {
                val title = emptyTitleArb.bind()
                val ingredients = Arb.list(ingredientArb, range = 1..5).bind()
                Recipe(
                    title = title,
                    ingredients = ingredients,
                    steps = emptyList(),
                    createdAt = now,
                    updatedAt = now
                )
            }
            // Overlength title with valid ingredients
            1 -> {
                val title = overlengthTitleArb.bind()
                val ingredients = Arb.list(ingredientArb, range = 1..5).bind()
                Recipe(
                    title = title,
                    ingredients = ingredients,
                    steps = emptyList(),
                    createdAt = now,
                    updatedAt = now
                )
            }
            // Valid title but empty ingredient list
            else -> {
                val title = Arb.element(recipeTitles).bind()
                Recipe(
                    title = title,
                    ingredients = emptyList(),
                    steps = emptyList(),
                    createdAt = now,
                    updatedAt = now
                )
            }
        }
    }

    // =====================================================
    // German measurement generators
    // =====================================================

    /**
     * German fraction strings commonly used in recipe measurements.
     */
    private val germanFractions = listOf(
        "1/2", "1/4", "3/4", "1/3", "2/3", "1/8", "3/8"
    )

    /**
     * Generates German-format measurement strings combining fractions or whole numbers
     * with German units. Examples: "1/2 EL", "3 TL", "250 g", "1/4 l".
     *
     * These are useful for testing the RecognitionEngine's ability to parse
     * German locale ingredient measurements.
     */
    val germanMeasurementArb: Arb<String> = arbitrary {
        val useFraction = Arb.boolean().bind()
        val unit = Arb.element(germanUnits).bind()

        if (useFraction) {
            val fraction = Arb.element(germanFractions).bind()
            "$fraction $unit"
        } else {
            val wholeNumber = Arb.int(1..500).bind()
            "$wholeNumber $unit"
        }
    }

    /**
     * Generates a full German ingredient text line with amount, unit, and name.
     * Examples: "1/2 EL Olivenöl", "250 g Mehl", "3 Stück Eier".
     *
     * Useful for testing the RecognitionEngine's German locale parsing capability.
     */
    val germanIngredientTextArb: Arb<String> = arbitrary {
        val measurement = germanMeasurementArb.bind()
        val name = Arb.element(ingredientNames).bind()
        "$measurement $name"
    }

    // =====================================================
    // Additional validation generators
    // =====================================================

    /**
     * Generates whitespace-only strings for testing input rejection.
     * Covers spaces, tabs, newlines, carriage returns, and combinations.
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
        val base = "Lorem ipsum dolor sit amet, consectetur adipiscing elit. "
        base.repeat((targetLength / base.length) + 1).take(targetLength)
    }
}
