package com.rezeptbibliothek.app.domain.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant

class DomainModelsTest {

    private val json = Json { prettyPrint = false }

    @Test
    fun `Recipe serialization round-trip preserves all fields`() {
        val now = Instant.parse("2024-01-15T10:30:00Z")
        val recipe = Recipe(
            id = 1,
            title = "Test Recipe",
            description = "A test description",
            ingredients = listOf(
                Ingredient(name = "Flour", amount = 500.0, unit = "g"),
                Ingredient(name = "Salt", amount = 1.0, unit = "TL")
            ),
            steps = listOf("Mix ingredients", "Bake for 30 minutes"),
            servings = 4,
            prepTimeMinutes = 15,
            cookTimeMinutes = 30,
            difficulty = Difficulty.MEDIUM,
            nutrition = NutritionValues(
                caloriesKcal = 250.0,
                proteinGrams = 8.0,
                fatGrams = 12.0,
                carbsGrams = 30.0
            ),
            categories = listOf("Frühstück", "High Protein"),
            tags = listOf("schnell", "einfach"),
            notes = listOf(
                Note(id = 1, content = "Tastes great!", createdAt = now)
            ),
            imageRefs = listOf("img_001.jpg"),
            titleImageRef = "img_001.jpg",
            source = "Grandma's cookbook",
            isFavorite = true,
            isArchived = false,
            cookedCount = 5,
            lastCookedAt = now,
            createdAt = now,
            updatedAt = now
        )

        val jsonString = json.encodeToString(recipe)
        val deserialized = json.decodeFromString<Recipe>(jsonString)

        assertEquals(recipe, deserialized)
    }

    @Test
    fun `Recipe serialization with null fields`() {
        val now = Instant.parse("2024-01-15T10:30:00Z")
        val recipe = Recipe(
            title = "Minimal Recipe",
            ingredients = listOf(Ingredient(name = "Water")),
            steps = emptyList(),
            createdAt = now,
            updatedAt = now
        )

        val jsonString = json.encodeToString(recipe)
        val deserialized = json.decodeFromString<Recipe>(jsonString)

        assertEquals(recipe, deserialized)
        assertNull(deserialized.description)
        assertNull(deserialized.prepTimeMinutes)
        assertNull(deserialized.cookTimeMinutes)
        assertNull(deserialized.difficulty)
        assertNull(deserialized.nutrition)
        assertNull(deserialized.titleImageRef)
        assertNull(deserialized.source)
        assertNull(deserialized.lastCookedAt)
    }

    @Test
    fun `Ingredient serialization with optional fields`() {
        val ingredient = Ingredient(name = "Sugar", amount = 200.0, unit = "g")
        val jsonString = json.encodeToString(ingredient)
        val deserialized = json.decodeFromString<Ingredient>(jsonString)
        assertEquals(ingredient, deserialized)

        val minimalIngredient = Ingredient(name = "Salt")
        val minimalJson = json.encodeToString(minimalIngredient)
        val minimalDeserialized = json.decodeFromString<Ingredient>(minimalJson)
        assertEquals(minimalIngredient, minimalDeserialized)
        assertNull(minimalDeserialized.amount)
        assertNull(minimalDeserialized.unit)
    }

    @Test
    fun `NutritionValues serialization with partial data`() {
        val nutrition = NutritionValues(caloriesKcal = 350.0, proteinGrams = 25.0)
        val jsonString = json.encodeToString(nutrition)
        val deserialized = json.decodeFromString<NutritionValues>(jsonString)
        assertEquals(nutrition, deserialized)
        assertNull(deserialized.fatGrams)
        assertNull(deserialized.carbsGrams)
    }

    @Test
    fun `Difficulty enum serialization uses lowercase names`() {
        assertEquals("\"easy\"", json.encodeToString(Difficulty.EASY))
        assertEquals("\"medium\"", json.encodeToString(Difficulty.MEDIUM))
        assertEquals("\"hard\"", json.encodeToString(Difficulty.HARD))

        assertEquals(Difficulty.EASY, json.decodeFromString<Difficulty>("\"easy\""))
        assertEquals(Difficulty.MEDIUM, json.decodeFromString<Difficulty>("\"medium\""))
        assertEquals(Difficulty.HARD, json.decodeFromString<Difficulty>("\"hard\""))
    }

    @Test
    fun `Note serialization preserves timestamp`() {
        val timestamp = Instant.parse("2024-06-20T14:00:00Z")
        val note = Note(id = 42, content = "Remember to add more salt", createdAt = timestamp)
        val jsonString = json.encodeToString(note)
        val deserialized = json.decodeFromString<Note>(jsonString)
        assertEquals(note, deserialized)
        assertEquals(timestamp, deserialized.createdAt)
    }

    @Test
    fun `InstantSerializer handles ISO-8601 format`() {
        val instant = Instant.parse("2024-12-25T18:30:45.123Z")
        val note = Note(id = 1, content = "Test", createdAt = instant)
        val jsonString = json.encodeToString(note)
        assert(jsonString.contains("2024-12-25T18:30:45.123Z"))
        val deserialized = json.decodeFromString<Note>(jsonString)
        assertEquals(instant, deserialized.createdAt)
    }

    @Test
    fun `RecipeFilter sealed class variants are distinct`() {
        val filters: List<RecipeFilter> = listOf(
            RecipeFilter.ByCategory(setOf(1L, 2L)),
            RecipeFilter.ByTags(setOf(3L)),
            RecipeFilter.ByCalories(min = 100, max = 500),
            RecipeFilter.ByProtein(min = 10.0f, max = null),
            RecipeFilter.ByFat(min = null, max = 20.0f),
            RecipeFilter.ByCarbs(min = 0, max = 50.0f),
            RecipeFilter.ByCookingTime(min = 10, max = 60),
            RecipeFilter.ByPrepTime(min = null, max = 30),
            RecipeFilter.ByDifficulty(setOf(Difficulty.EASY, Difficulty.MEDIUM)),
            RecipeFilter.ByFavorites(favoritesOnly = true),
            RecipeFilter.ByLastCooked(from = java.time.LocalDate.of(2024, 1, 1), to = null),
            RecipeFilter.ByDateAdded(from = null, to = java.time.LocalDate.of(2024, 12, 31))
        )

        assertEquals(12, filters.size)
        assertEquals(12, filters.toSet().size)
    }

    @Test
    fun `ExportFormat enum contains all formats`() {
        val formats = ExportFormat.entries
        assertEquals(4, formats.size)
        assert(ExportFormat.JSON in formats)
        assert(ExportFormat.PDF in formats)
        assert(ExportFormat.MARKDOWN in formats)
        assert(ExportFormat.TEXT in formats)
    }

    @Test
    fun `ImportResult sealed class variants`() {
        val now = Instant.parse("2024-01-01T00:00:00Z")
        val recipe = Recipe(
            title = "Imported",
            ingredients = listOf(Ingredient(name = "Test")),
            steps = emptyList(),
            createdAt = now,
            updatedAt = now
        )

        val success: ImportResult = ImportResult.Success(recipe)
        val error: ImportResult = ImportResult.Error("File not found")

        assert(success is ImportResult.Success)
        assert(error is ImportResult.Error)
        assertEquals(recipe, (success as ImportResult.Success).recipe)
        assertEquals("File not found", (error as ImportResult.Error).message)
    }

    @Test
    fun `ExportResult sealed class variants`() {
        val data = "test content".toByteArray()
        val success: ExportResult = ExportResult.Success(data, "/path/to/file.json")
        val error: ExportResult = ExportResult.Error("Insufficient storage")

        assert(success is ExportResult.Success)
        assert(error is ExportResult.Error)
        assertEquals("/path/to/file.json", (success as ExportResult.Success).path)
        assertEquals("Insufficient storage", (error as ExportResult.Error).message)
    }

    @Test
    fun `RecognitionResult sealed class variants`() {
        val success: RecognitionResult = RecognitionResult.Success(
            title = "Detected Recipe",
            ingredients = listOf(Ingredient(name = "Egg", amount = 2.0, unit = "Stück")),
            steps = listOf("Boil eggs"),
            suggestedCategories = listOf("Frühstück"),
            suggestedTags = listOf("schnell")
        )
        val error: RecognitionResult = RecognitionResult.Error("Content too short")

        assert(success is RecognitionResult.Success)
        assert(error is RecognitionResult.Error)
        assertEquals("Detected Recipe", (success as RecognitionResult.Success).title)
        assertEquals("Content too short", (error as RecognitionResult.Error).message)
    }

    @Test
    fun `TransferResult sealed class variants`() {
        val success: TransferResult = TransferResult.Success
        val unavailable: TransferResult = TransferResult.Unavailable
        val error: TransferResult = TransferResult.Error("Connection failed")

        assert(success is TransferResult.Success)
        assert(unavailable is TransferResult.Unavailable)
        assert(error is TransferResult.Error)
        assertEquals("Connection failed", (error as TransferResult.Error).message)
    }

    @Test
    fun `RecipeSummary contains expected fields`() {
        val now = Instant.parse("2024-03-15T08:00:00Z")
        val summary = RecipeSummary(
            id = 1,
            title = "Quick Breakfast",
            titleImageRef = "img_001.jpg",
            isFavorite = true,
            categories = listOf("Frühstück"),
            difficulty = Difficulty.EASY,
            cookTimeMinutes = 10,
            prepTimeMinutes = 5,
            cookedCount = 3,
            lastCookedAt = now,
            createdAt = now,
            isArchived = false
        )

        assertEquals(1L, summary.id)
        assertEquals("Quick Breakfast", summary.title)
        assertEquals("img_001.jpg", summary.titleImageRef)
        assertEquals(true, summary.isFavorite)
        assertEquals(listOf("Frühstück"), summary.categories)
        assertEquals(Difficulty.EASY, summary.difficulty)
        assertEquals(10, summary.cookTimeMinutes)
        assertEquals(5, summary.prepTimeMinutes)
        assertEquals(3, summary.cookedCount)
        assertEquals(now, summary.lastCookedAt)
        assertEquals(now, summary.createdAt)
        assertEquals(false, summary.isArchived)
    }
}
