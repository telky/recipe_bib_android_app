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

class ExportEngineTextTest {

    private lateinit var engine: ExportEngineImpl

    @BeforeEach
    fun setUp() {
        engine = ExportEngineImpl(PdfGenerator())
    }

    private fun createRecipe(
        title: String = "Protein Pancakes",
        description: String? = "Leckere High-Protein Pancakes",
        ingredients: List<Ingredient> = listOf(
            Ingredient("Haferflocken", 80.0, "g"),
            Ingredient("Eier", 2.0, "Stück"),
            Ingredient("Proteinpulver", 30.0, "g")
        ),
        steps: List<String> = listOf(
            "Haferflocken mahlen",
            "Alle Zutaten vermengen",
            "In der Pfanne ausbacken"
        ),
        servings: Int = 2,
        prepTimeMinutes: Int? = 5,
        cookTimeMinutes: Int? = 10,
        difficulty: Difficulty? = Difficulty.EASY,
        nutrition: NutritionValues? = NutritionValues(
            caloriesKcal = 350.0,
            proteinGrams = 35.0,
            fatGrams = 12.0,
            carbsGrams = 28.0
        ),
        categories: List<String> = listOf("Frühstück", "High Protein"),
        tags: List<String> = listOf("schnell", "meal-prep"),
        notes: List<Note> = emptyList()
    ): Recipe = Recipe(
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
        createdAt = Instant.parse("2024-01-15T10:00:00Z"),
        updatedAt = Instant.parse("2024-01-15T10:00:00Z")
    )

    @Test
    fun `exports title with equals underline`() = runTest {
        val result = engine.exportToText(createRecipe(title = "Protein Pancakes"))

        assertTrue(result.startsWith("Protein Pancakes\n================\n"))
    }

    @Test
    fun `underline length matches title length`() = runTest {
        val title = "Short"
        val result = engine.exportToText(createRecipe(title = title))

        val lines = result.lines()
        assertEquals(title, lines[0])
        assertEquals("=".repeat(title.length), lines[1])
    }

    @Test
    fun `includes description when present`() = runTest {
        val result = engine.exportToText(createRecipe(description = "Eine tolle Beschreibung"))

        assertTrue(result.contains("Eine tolle Beschreibung"))
    }

    @Test
    fun `skips description when null`() = runTest {
        val result = engine.exportToText(createRecipe(description = null))

        val afterTitle = result.substringAfter("=".repeat("Protein Pancakes".length) + "\n")
        assertTrue(afterTitle.trimStart().startsWith("Zutaten"))
    }

    @Test
    fun `skips description when blank`() = runTest {
        val result = engine.exportToText(createRecipe(description = "   "))

        val afterTitle = result.substringAfter("=".repeat("Protein Pancakes".length) + "\n")
        assertTrue(afterTitle.trimStart().startsWith("Zutaten"))
    }

    @Test
    fun `formats ingredients section with servings`() = runTest {
        val result = engine.exportToText(createRecipe(servings = 4))

        assertTrue(result.contains("Zutaten (4 Portionen):"))
    }

    @Test
    fun `formats ingredients with amount and unit`() = runTest {
        val ingredients = listOf(
            Ingredient("Mehl", 200.0, "g"),
            Ingredient("Milch", 250.0, "ml")
        )
        val result = engine.exportToText(createRecipe(ingredients = ingredients))

        assertTrue(result.contains("  - 200 g Mehl"))
        assertTrue(result.contains("  - 250 ml Milch"))
    }

    @Test
    fun `formats ingredient without amount or unit`() = runTest {
        val ingredients = listOf(Ingredient("Salz", null, null))
        val result = engine.exportToText(createRecipe(ingredients = ingredients))

        assertTrue(result.contains("  - Salz"))
    }

    @Test
    fun `formats ingredient with amount but no unit`() = runTest {
        val ingredients = listOf(Ingredient("Eier", 3.0, null))
        val result = engine.exportToText(createRecipe(ingredients = ingredients))

        assertTrue(result.contains("  - 3 Eier"))
    }

    @Test
    fun `formats decimal amounts correctly`() = runTest {
        val ingredients = listOf(Ingredient("Öl", 1.5, "EL"))
        val result = engine.exportToText(createRecipe(ingredients = ingredients))

        assertTrue(result.contains("  - 1.5 EL Öl"))
    }

    @Test
    fun `formats steps as numbered list`() = runTest {
        val steps = listOf("Schritt eins", "Schritt zwei", "Schritt drei")
        val result = engine.exportToText(createRecipe(steps = steps))

        assertTrue(result.contains("Zubereitung:"))
        assertTrue(result.contains("  1. Schritt eins"))
        assertTrue(result.contains("  2. Schritt zwei"))
        assertTrue(result.contains("  3. Schritt drei"))
    }

    @Test
    fun `skips steps section when empty`() = runTest {
        val result = engine.exportToText(createRecipe(steps = emptyList()))

        assertFalse(result.contains("Zubereitung:"))
    }

    @Test
    fun `formats nutrition values section`() = runTest {
        val nutrition = NutritionValues(
            caloriesKcal = 350.0,
            proteinGrams = 35.0,
            fatGrams = 12.5,
            carbsGrams = 28.0
        )
        val result = engine.exportToText(createRecipe(nutrition = nutrition))

        assertTrue(result.contains("Nährwerte (pro Portion):"))
        assertTrue(result.contains("  Kalorien: 350 kcal"))
        assertTrue(result.contains("  Protein: 35 g"))
        assertTrue(result.contains("  Fett: 12.5 g"))
        assertTrue(result.contains("  Kohlenhydrate: 28 g"))
    }

    @Test
    fun `skips nutrition section when null`() = runTest {
        val result = engine.exportToText(createRecipe(nutrition = null))

        assertFalse(result.contains("Nährwerte"))
    }

    @Test
    fun `skips nutrition section when all values null`() = runTest {
        val nutrition = NutritionValues(null, null, null, null)
        val result = engine.exportToText(createRecipe(nutrition = nutrition))

        assertFalse(result.contains("Nährwerte"))
    }

    @Test
    fun `formats information section with prep time, cook time, and difficulty`() = runTest {
        val result = engine.exportToText(
            createRecipe(prepTimeMinutes = 15, cookTimeMinutes = 30, difficulty = Difficulty.MEDIUM)
        )

        assertTrue(result.contains("Informationen:"))
        assertTrue(result.contains("  Zubereitungszeit: 15 Min."))
        assertTrue(result.contains("  Kochzeit: 30 Min."))
        assertTrue(result.contains("  Schwierigkeit: Mittel"))
    }

    @Test
    fun `skips information section when all values null`() = runTest {
        val result = engine.exportToText(
            createRecipe(prepTimeMinutes = null, cookTimeMinutes = null, difficulty = null)
        )

        assertFalse(result.contains("Informationen:"))
    }

    @Test
    fun `formats difficulty values in German`() = runTest {
        val easy = engine.exportToText(createRecipe(difficulty = Difficulty.EASY, prepTimeMinutes = null, cookTimeMinutes = null))
        val medium = engine.exportToText(createRecipe(difficulty = Difficulty.MEDIUM, prepTimeMinutes = null, cookTimeMinutes = null))
        val hard = engine.exportToText(createRecipe(difficulty = Difficulty.HARD, prepTimeMinutes = null, cookTimeMinutes = null))

        assertTrue(easy.contains("Schwierigkeit: Einfach"))
        assertTrue(medium.contains("Schwierigkeit: Mittel"))
        assertTrue(hard.contains("Schwierigkeit: Schwer"))
    }

    @Test
    fun `formats categories as comma-separated list`() = runTest {
        val result = engine.exportToText(createRecipe(categories = listOf("Frühstück", "High Protein", "Vegetarisch")))

        assertTrue(result.contains("Kategorien: Frühstück, High Protein, Vegetarisch"))
    }

    @Test
    fun `skips categories when empty`() = runTest {
        val result = engine.exportToText(createRecipe(categories = emptyList()))

        assertFalse(result.contains("Kategorien:"))
    }

    @Test
    fun `formats tags as comma-separated list`() = runTest {
        val result = engine.exportToText(createRecipe(tags = listOf("schnell", "einfach")))

        assertTrue(result.contains("Tags: schnell, einfach"))
    }

    @Test
    fun `skips tags when empty`() = runTest {
        val result = engine.exportToText(createRecipe(tags = emptyList()))

        assertFalse(result.contains("Tags:"))
    }

    @Test
    fun `formats notes with date and content`() = runTest {
        val noteInstant = Instant.parse("2024-03-20T14:30:00Z")
        val notes = listOf(Note(id = 1, content = "Sehr lecker!", createdAt = noteInstant))
        val result = engine.exportToText(createRecipe(notes = notes))

        assertTrue(result.contains("Notizen:"))
        assertTrue(result.contains("Sehr lecker!"))
        // Verify date bracket format exists
        assertTrue(result.lines().any { it.trim().matches(Regex("\\[\\d{2}\\.\\d{2}\\.\\d{4}\\] Sehr lecker!")) })
    }

    @Test
    fun `skips notes when empty`() = runTest {
        val result = engine.exportToText(createRecipe(notes = emptyList()))

        assertFalse(result.contains("Notizen:"))
    }

    @Test
    fun `full recipe export has correct section order`() = runTest {
        val result = engine.exportToText(createRecipe())

        val titleIdx = result.indexOf("Protein Pancakes")
        val ingredientsIdx = result.indexOf("Zutaten")
        val stepsIdx = result.indexOf("Zubereitung:")
        val nutritionIdx = result.indexOf("Nährwerte")
        val infoIdx = result.indexOf("Informationen:")
        val categoriesIdx = result.indexOf("Kategorien:")
        val tagsIdx = result.indexOf("Tags:")

        assertTrue(titleIdx < ingredientsIdx)
        assertTrue(ingredientsIdx < stepsIdx)
        assertTrue(stepsIdx < nutritionIdx)
        assertTrue(nutritionIdx < infoIdx)
        assertTrue(infoIdx < categoriesIdx)
        assertTrue(categoriesIdx < tagsIdx)
    }

    @Test
    fun `minimal recipe with only required fields`() = runTest {
        val recipe = Recipe(
            title = "Wasser",
            ingredients = listOf(Ingredient("Wasser", 1.0, "L")),
            steps = emptyList(),
            createdAt = Instant.now(),
            updatedAt = Instant.now()
        )
        val result = engine.exportToText(recipe)

        assertTrue(result.startsWith("Wasser\n======\n"))
        assertTrue(result.contains("Zutaten (1 Portionen):"))
        assertTrue(result.contains("  - 1 L Wasser"))
        assertFalse(result.contains("Zubereitung:"))
        assertFalse(result.contains("Nährwerte"))
        assertFalse(result.contains("Informationen:"))
        assertFalse(result.contains("Kategorien:"))
        assertFalse(result.contains("Tags:"))
        assertFalse(result.contains("Notizen:"))
    }

    @Test
    fun `result ends with single newline`() = runTest {
        val result = engine.exportToText(createRecipe())

        assertTrue(result.endsWith("\n"))
        assertFalse(result.endsWith("\n\n"))
    }
}
