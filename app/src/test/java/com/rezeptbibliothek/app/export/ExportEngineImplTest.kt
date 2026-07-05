package com.rezeptbibliothek.app.export

import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Note
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Instant

class ExportEngineImplTest {

    private lateinit var engine: ExportEngineImpl

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    @BeforeEach
    fun setUp() {
        engine = ExportEngineImpl(PdfGenerator())
    }

    private fun fullRecipe(): Recipe = Recipe(
        id = 1,
        title = "Protein Pancakes",
        description = "Fluffige Pancakes mit extra Protein",
        ingredients = listOf(
            Ingredient("Haferflocken", 100.0, "g"),
            Ingredient("Whey Protein", 30.0, "g"),
            Ingredient("Ei", 2.0, "Stück"),
            Ingredient("Milch", 150.0, "ml"),
            Ingredient("Salz", null, null)
        ),
        steps = listOf(
            "Alle trockenen Zutaten mischen",
            "Ei und Milch hinzufügen und zu einem glatten Teig verrühren",
            "In einer heißen Pfanne goldbraun backen"
        ),
        servings = 2,
        prepTimeMinutes = 10,
        cookTimeMinutes = 15,
        difficulty = Difficulty.EASY,
        nutrition = NutritionValues(
            caloriesKcal = 350.0,
            proteinGrams = 28.5,
            fatGrams = 12.0,
            carbsGrams = 35.0
        ),
        categories = listOf("Frühstück", "High Protein"),
        tags = listOf("fitness", "schnell"),
        notes = listOf(
            Note(
                id = 1,
                content = "Nächstes Mal mehr Milch verwenden",
                createdAt = Instant.parse("2024-03-15T10:30:00Z")
            )
        ),
        imageRefs = listOf("img_001.jpg"),
        titleImageRef = "img_001.jpg",
        source = "Eigenkreation",
        isFavorite = true,
        isArchived = false,
        cookedCount = 5,
        lastCookedAt = Instant.parse("2024-03-20T18:00:00Z"),
        createdAt = Instant.parse("2024-01-10T12:00:00Z"),
        updatedAt = Instant.parse("2024-03-20T18:00:00Z")
    )

    private fun minimalRecipe(): Recipe = Recipe(
        title = "Einfaches Rezept",
        ingredients = listOf(Ingredient("Zutat", 1.0, "Stück")),
        steps = emptyList(),
        createdAt = Instant.parse("2024-01-01T00:00:00Z"),
        updatedAt = Instant.parse("2024-01-01T00:00:00Z")
    )

    @Nested
    inner class JsonExport {

        @Test
        fun `exports valid JSON`() = runTest {
            val result = engine.exportToJson(fullRecipe())
            // Should not throw
            val parsed = json.decodeFromString<Recipe>(result)
            assertNotNull(parsed)
        }

        @Test
        fun `JSON round-trip preserves all fields`() = runTest {
            val original = fullRecipe()
            val exported = engine.exportToJson(original)
            val reimported = json.decodeFromString<Recipe>(exported)

            assertEquals(original.id, reimported.id)
            assertEquals(original.title, reimported.title)
            assertEquals(original.description, reimported.description)
            assertEquals(original.ingredients, reimported.ingredients)
            assertEquals(original.steps, reimported.steps)
            assertEquals(original.servings, reimported.servings)
            assertEquals(original.prepTimeMinutes, reimported.prepTimeMinutes)
            assertEquals(original.cookTimeMinutes, reimported.cookTimeMinutes)
            assertEquals(original.difficulty, reimported.difficulty)
            assertEquals(original.nutrition, reimported.nutrition)
            assertEquals(original.categories, reimported.categories)
            assertEquals(original.tags, reimported.tags)
            assertEquals(original.notes, reimported.notes)
            assertEquals(original.imageRefs, reimported.imageRefs)
            assertEquals(original.titleImageRef, reimported.titleImageRef)
            assertEquals(original.source, reimported.source)
            assertEquals(original.isFavorite, reimported.isFavorite)
            assertEquals(original.isArchived, reimported.isArchived)
            assertEquals(original.cookedCount, reimported.cookedCount)
            assertEquals(original.lastCookedAt, reimported.lastCookedAt)
            assertEquals(original.createdAt, reimported.createdAt)
            assertEquals(original.updatedAt, reimported.updatedAt)
        }

        @Test
        fun `JSON round-trip with minimal recipe`() = runTest {
            val original = minimalRecipe()
            val exported = engine.exportToJson(original)
            val reimported = json.decodeFromString<Recipe>(exported)

            assertEquals(original, reimported)
        }

        @Test
        fun `JSON round-trip preserves null fields`() = runTest {
            val recipe = minimalRecipe().copy(
                description = null,
                prepTimeMinutes = null,
                cookTimeMinutes = null,
                difficulty = null,
                nutrition = null,
                lastCookedAt = null,
                titleImageRef = null,
                source = null
            )
            val exported = engine.exportToJson(recipe)
            val reimported = json.decodeFromString<Recipe>(exported)

            assertEquals(recipe, reimported)
        }

        @Test
        fun `JSON round-trip preserves enum serial names`() = runTest {
            val recipe = minimalRecipe().copy(difficulty = Difficulty.HARD)
            val exported = engine.exportToJson(recipe)

            assertTrue(exported.contains("\"hard\""))

            val reimported = json.decodeFromString<Recipe>(exported)
            assertEquals(Difficulty.HARD, reimported.difficulty)
        }

        @Test
        fun `JSON round-trip preserves Instant as ISO-8601`() = runTest {
            val recipe = minimalRecipe()
            val exported = engine.exportToJson(recipe)

            assertTrue(exported.contains("2024-01-01T00:00:00Z"))
        }

        @Test
        fun `JSON includes defaults when encodeDefaults is true`() = runTest {
            val recipe = minimalRecipe()
            val exported = engine.exportToJson(recipe)

            // Should include default values like isFavorite: false
            assertTrue(exported.contains("\"isFavorite\""))
            assertTrue(exported.contains("\"isArchived\""))
            assertTrue(exported.contains("\"cookedCount\""))
        }
    }

    @Nested
    inner class MarkdownExport {

        @Test
        fun `exports title as h1 heading`() = runTest {
            val result = engine.exportToMarkdown(fullRecipe())
            assertTrue(result.startsWith("# Protein Pancakes"))
        }

        @Test
        fun `exports description after title`() = runTest {
            val result = engine.exportToMarkdown(fullRecipe())
            assertTrue(result.contains("Fluffige Pancakes mit extra Protein"))
        }

        @Test
        fun `exports ingredients section with servings`() = runTest {
            val result = engine.exportToMarkdown(fullRecipe())
            assertTrue(result.contains("## Zutaten (2 Portionen)"))
            assertTrue(result.contains("- 100 g Haferflocken"))
            assertTrue(result.contains("- 30 g Whey Protein"))
            assertTrue(result.contains("- 2 Stück Ei"))
            assertTrue(result.contains("- 150 ml Milch"))
            assertTrue(result.contains("- Salz"))
        }

        @Test
        fun `exports steps as numbered list`() = runTest {
            val result = engine.exportToMarkdown(fullRecipe())
            assertTrue(result.contains("## Zubereitung"))
            assertTrue(result.contains("1. Alle trockenen Zutaten mischen"))
            assertTrue(result.contains("2. Ei und Milch hinzufügen und zu einem glatten Teig verrühren"))
            assertTrue(result.contains("3. In einer heißen Pfanne goldbraun backen"))
        }

        @Test
        fun `exports nutrition section`() = runTest {
            val result = engine.exportToMarkdown(fullRecipe())
            assertTrue(result.contains("## Nährwerte (pro Portion)"))
            assertTrue(result.contains("- Kalorien: 350 kcal"))
            assertTrue(result.contains("- Protein: 28.5 g"))
            assertTrue(result.contains("- Fett: 12 g"))
            assertTrue(result.contains("- Kohlenhydrate: 35 g"))
        }

        @Test
        fun `exports information section`() = runTest {
            val result = engine.exportToMarkdown(fullRecipe())
            assertTrue(result.contains("## Informationen"))
            assertTrue(result.contains("- Zubereitungszeit: 10 Min."))
            assertTrue(result.contains("- Kochzeit: 15 Min."))
            assertTrue(result.contains("- Schwierigkeit: Einfach"))
        }

        @Test
        fun `exports difficulty in German`() = runTest {
            val easyRecipe = minimalRecipe().copy(difficulty = Difficulty.EASY)
            val mediumRecipe = minimalRecipe().copy(difficulty = Difficulty.MEDIUM)
            val hardRecipe = minimalRecipe().copy(difficulty = Difficulty.HARD)

            assertTrue(engine.exportToMarkdown(easyRecipe).contains("Einfach"))
            assertTrue(engine.exportToMarkdown(mediumRecipe).contains("Mittel"))
            assertTrue(engine.exportToMarkdown(hardRecipe).contains("Schwer"))
        }

        @Test
        fun `exports categories section`() = runTest {
            val result = engine.exportToMarkdown(fullRecipe())
            assertTrue(result.contains("## Kategorien"))
            assertTrue(result.contains("Frühstück, High Protein"))
        }

        @Test
        fun `exports tags section`() = runTest {
            val result = engine.exportToMarkdown(fullRecipe())
            assertTrue(result.contains("## Tags"))
            assertTrue(result.contains("fitness, schnell"))
        }

        @Test
        fun `exports notes section with date headers`() = runTest {
            val result = engine.exportToMarkdown(fullRecipe())
            assertTrue(result.contains("## Notizen"))
            assertTrue(result.contains("### 15.03.2024"))
            assertTrue(result.contains("Nächstes Mal mehr Milch verwenden"))
        }

        @Test
        fun `skips description section when null`() = runTest {
            val recipe = minimalRecipe().copy(description = null)
            val result = engine.exportToMarkdown(recipe)
            // Should just have title, then ingredients
            val lines = result.lines()
            val titleLine = lines.indexOfFirst { it == "# Einfaches Rezept" }
            val ingredientLine = lines.indexOfFirst { it.contains("## Zutaten") }
            // No blank paragraph of description between them
            assertFalse(lines.subList(titleLine + 1, ingredientLine).any { it.isNotBlank() && !it.startsWith("#") && it != "" })
        }

        @Test
        fun `skips nutrition section when null`() = runTest {
            val recipe = minimalRecipe().copy(nutrition = null)
            val result = engine.exportToMarkdown(recipe)
            assertFalse(result.contains("## Nährwerte"))
        }

        @Test
        fun `skips nutrition section when all values are null`() = runTest {
            val recipe = minimalRecipe().copy(
                nutrition = NutritionValues(null, null, null, null)
            )
            val result = engine.exportToMarkdown(recipe)
            assertFalse(result.contains("## Nährwerte"))
        }

        @Test
        fun `skips information section when no time or difficulty`() = runTest {
            val recipe = minimalRecipe().copy(
                prepTimeMinutes = null,
                cookTimeMinutes = null,
                difficulty = null
            )
            val result = engine.exportToMarkdown(recipe)
            assertFalse(result.contains("## Informationen"))
        }

        @Test
        fun `skips categories section when empty`() = runTest {
            val recipe = minimalRecipe().copy(categories = emptyList())
            val result = engine.exportToMarkdown(recipe)
            assertFalse(result.contains("## Kategorien"))
        }

        @Test
        fun `skips tags section when empty`() = runTest {
            val recipe = minimalRecipe().copy(tags = emptyList())
            val result = engine.exportToMarkdown(recipe)
            assertFalse(result.contains("## Tags"))
        }

        @Test
        fun `skips notes section when empty`() = runTest {
            val recipe = minimalRecipe().copy(notes = emptyList())
            val result = engine.exportToMarkdown(recipe)
            assertFalse(result.contains("## Notizen"))
        }

        @Test
        fun `skips steps section when empty`() = runTest {
            val recipe = minimalRecipe().copy(steps = emptyList())
            val result = engine.exportToMarkdown(recipe)
            assertFalse(result.contains("## Zubereitung"))
        }

        @Test
        fun `formats amounts with up to 2 decimal places stripping trailing zeros`() = runTest {
            val recipe = minimalRecipe().copy(
                ingredients = listOf(
                    Ingredient("Mehl", 1.5, "kg"),
                    Ingredient("Zucker", 200.0, "g"),
                    Ingredient("Vanille", 0.25, "TL")
                )
            )
            val result = engine.exportToMarkdown(recipe)
            assertTrue(result.contains("- 1.5 kg Mehl"))
            assertTrue(result.contains("- 200 g Zucker"))
            assertTrue(result.contains("- 0.25 TL Vanille"))
        }

        @Test
        fun `ingredient without amount or unit shows only name`() = runTest {
            val recipe = minimalRecipe().copy(
                ingredients = listOf(Ingredient("Salz", null, null))
            )
            val result = engine.exportToMarkdown(recipe)
            assertTrue(result.contains("- Salz"))
        }

        @Test
        fun `minimal recipe exports correctly`() = runTest {
            val recipe = minimalRecipe()
            val result = engine.exportToMarkdown(recipe)
            assertTrue(result.contains("# Einfaches Rezept"))
            assertTrue(result.contains("## Zutaten (1 Portionen)"))
            assertTrue(result.contains("- 1 Stück Zutat"))
            assertFalse(result.contains("## Zubereitung"))
            assertFalse(result.contains("## Nährwerte"))
            assertFalse(result.contains("## Informationen"))
            assertFalse(result.contains("## Kategorien"))
            assertFalse(result.contains("## Tags"))
            assertFalse(result.contains("## Notizen"))
        }
    }

    @Nested
    inner class FormatAmount {

        @Test
        fun `integer amounts have no decimal`() {
            assertEquals("100", engine.formatAmount(100.0))
            assertEquals("1", engine.formatAmount(1.0))
            assertEquals("0", engine.formatAmount(0.0))
        }

        @Test
        fun `one decimal place preserved`() {
            assertEquals("1.5", engine.formatAmount(1.5))
            assertEquals("28.5", engine.formatAmount(28.5))
        }

        @Test
        fun `two decimal places preserved`() {
            assertEquals("0.25", engine.formatAmount(0.25))
            assertEquals("1.75", engine.formatAmount(1.75))
        }

        @Test
        fun `trailing zeros stripped`() {
            assertEquals("1.5", engine.formatAmount(1.50))
            assertEquals("2", engine.formatAmount(2.00))
        }
    }
}
