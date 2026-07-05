package com.rezeptbibliothek.app.data.mapper

import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.data.local.entity.IngredientEntity
import com.rezeptbibliothek.app.data.local.entity.NoteEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeImageEntity
import com.rezeptbibliothek.app.data.local.entity.StepEntity
import com.rezeptbibliothek.app.data.local.entity.TagEntity
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Note
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant

class RecipeMapperTest {

    private val sampleEntity = RecipeEntity(
        id = 1L,
        title = "Pasta Carbonara",
        description = "Classic Italian pasta",
        servings = 4,
        prepTimeMinutes = 10,
        cookTimeMinutes = 20,
        difficulty = "medium",
        caloriesKcal = 550.0,
        proteinGrams = 25.0,
        fatGrams = 20.0,
        carbsGrams = 60.0,
        titleImageRef = "img/pasta.jpg",
        source = "https://example.com",
        isFavorite = true,
        isArchived = false,
        cookedCount = 5,
        lastCookedAt = 1705312200000L,
        createdAt = 1704067200000L,
        updatedAt = 1705312200000L
    )

    private val sampleIngredients = listOf(
        IngredientEntity(1, 1L, "Spaghetti", 400.0, "g", 0),
        IngredientEntity(2, 1L, "Eier", 4.0, "Stück", 1)
    )

    private val sampleSteps = listOf(
        StepEntity(1, 1L, "Wasser kochen", 0),
        StepEntity(2, 1L, "Pasta kochen", 1)
    )

    private val sampleCategories = listOf(
        CategoryEntity(1L, "Mittagessen", true),
        CategoryEntity(2L, "High Protein", true)
    )

    private val sampleTags = listOf(
        TagEntity(1L, "Italian", "italian"),
        TagEntity(2L, "Quick", "quick")
    )

    private val sampleNotes = listOf(
        NoteEntity(1, 1L, "Sehr lecker!", 1705312200000L)
    )

    private val sampleImages = listOf(
        RecipeImageEntity(1, 1L, "img/pasta1.jpg", false, 0),
        RecipeImageEntity(2, 1L, "img/pasta2.jpg", false, 1)
    )

    @Test
    fun `toDomain maps all fields correctly`() {
        val recipe = sampleEntity.toDomain(
            ingredients = sampleIngredients,
            steps = sampleSteps,
            categories = sampleCategories,
            tags = sampleTags,
            notes = sampleNotes,
            images = sampleImages
        )

        assertEquals(1L, recipe.id)
        assertEquals("Pasta Carbonara", recipe.title)
        assertEquals("Classic Italian pasta", recipe.description)
        assertEquals(4, recipe.servings)
        assertEquals(10, recipe.prepTimeMinutes)
        assertEquals(20, recipe.cookTimeMinutes)
        assertEquals(Difficulty.MEDIUM, recipe.difficulty)
        assertEquals(NutritionValues(550.0, 25.0, 20.0, 60.0), recipe.nutrition)
        assertEquals(listOf("Mittagessen", "High Protein"), recipe.categories)
        assertEquals(listOf("Italian", "Quick"), recipe.tags)
        assertEquals("img/pasta.jpg", recipe.titleImageRef)
        assertEquals("https://example.com", recipe.source)
        assertEquals(true, recipe.isFavorite)
        assertEquals(false, recipe.isArchived)
        assertEquals(5, recipe.cookedCount)
        assertEquals(Instant.ofEpochMilli(1705312200000L), recipe.lastCookedAt)
        assertEquals(Instant.ofEpochMilli(1704067200000L), recipe.createdAt)
        assertEquals(Instant.ofEpochMilli(1705312200000L), recipe.updatedAt)
    }

    @Test
    fun `toDomain maps ingredients sorted by sortOrder`() {
        val ingredients = listOf(
            IngredientEntity(2, 1L, "Eier", 4.0, "Stück", 1),
            IngredientEntity(1, 1L, "Spaghetti", 400.0, "g", 0)
        )

        val recipe = sampleEntity.toDomain(
            ingredients = ingredients,
            steps = sampleSteps,
            categories = sampleCategories,
            tags = sampleTags,
            notes = sampleNotes,
            images = sampleImages
        )

        assertEquals("Spaghetti", recipe.ingredients[0].name)
        assertEquals("Eier", recipe.ingredients[1].name)
    }

    @Test
    fun `toDomain maps steps sorted by sortOrder`() {
        val steps = listOf(
            StepEntity(2, 1L, "Pasta kochen", 1),
            StepEntity(1, 1L, "Wasser kochen", 0)
        )

        val recipe = sampleEntity.toDomain(
            ingredients = sampleIngredients,
            steps = steps,
            categories = sampleCategories,
            tags = sampleTags,
            notes = sampleNotes,
            images = sampleImages
        )

        assertEquals("Wasser kochen", recipe.steps[0])
        assertEquals("Pasta kochen", recipe.steps[1])
    }

    @Test
    fun `toDomain returns null nutrition when all fields are null`() {
        val entity = sampleEntity.copy(
            caloriesKcal = null,
            proteinGrams = null,
            fatGrams = null,
            carbsGrams = null
        )

        val recipe = entity.toDomain(
            ingredients = sampleIngredients,
            steps = sampleSteps,
            categories = sampleCategories,
            tags = sampleTags,
            notes = sampleNotes,
            images = sampleImages
        )

        assertNull(recipe.nutrition)
    }

    @Test
    fun `toDomain returns NutritionValues when at least one field is non-null`() {
        val entity = sampleEntity.copy(
            caloriesKcal = 200.0,
            proteinGrams = null,
            fatGrams = null,
            carbsGrams = null
        )

        val recipe = entity.toDomain(
            ingredients = sampleIngredients,
            steps = sampleSteps,
            categories = sampleCategories,
            tags = sampleTags,
            notes = sampleNotes,
            images = sampleImages
        )

        assertEquals(NutritionValues(200.0, null, null, null), recipe.nutrition)
    }

    @Test
    fun `toDomain handles null lastCookedAt`() {
        val entity = sampleEntity.copy(lastCookedAt = null)

        val recipe = entity.toDomain(
            ingredients = sampleIngredients,
            steps = sampleSteps,
            categories = sampleCategories,
            tags = sampleTags,
            notes = sampleNotes,
            images = sampleImages
        )

        assertNull(recipe.lastCookedAt)
    }

    @Test
    fun `toDomain handles null difficulty`() {
        val entity = sampleEntity.copy(difficulty = null)

        val recipe = entity.toDomain(
            ingredients = sampleIngredients,
            steps = sampleSteps,
            categories = sampleCategories,
            tags = sampleTags,
            notes = sampleNotes,
            images = sampleImages
        )

        assertNull(recipe.difficulty)
    }

    @Test
    fun `toDomain handles unknown difficulty string gracefully`() {
        val entity = sampleEntity.copy(difficulty = "unknown")

        val recipe = entity.toDomain(
            ingredients = sampleIngredients,
            steps = sampleSteps,
            categories = sampleCategories,
            tags = sampleTags,
            notes = sampleNotes,
            images = sampleImages
        )

        assertNull(recipe.difficulty)
    }

    @Test
    fun `toEntity maps all fields correctly`() {
        val now = Instant.now()
        val recipe = Recipe(
            id = 5L,
            title = "Test Recipe",
            description = "A test",
            ingredients = listOf(Ingredient("Mehl", 500.0, "g")),
            steps = listOf("Step 1"),
            servings = 2,
            prepTimeMinutes = 15,
            cookTimeMinutes = 30,
            difficulty = Difficulty.HARD,
            nutrition = NutritionValues(400.0, 30.0, 15.0, 50.0),
            categories = listOf("Dessert"),
            tags = listOf("Baking"),
            notes = listOf(Note(1L, "Good", now)),
            imageRefs = listOf("img.jpg"),
            titleImageRef = "title.jpg",
            source = "book",
            isFavorite = false,
            isArchived = true,
            cookedCount = 3,
            lastCookedAt = now,
            createdAt = now,
            updatedAt = now
        )

        val entity = recipe.toEntity()

        assertEquals(5L, entity.id)
        assertEquals("Test Recipe", entity.title)
        assertEquals("A test", entity.description)
        assertEquals(2, entity.servings)
        assertEquals(15, entity.prepTimeMinutes)
        assertEquals(30, entity.cookTimeMinutes)
        assertEquals("hard", entity.difficulty)
        assertEquals(400.0, entity.caloriesKcal)
        assertEquals(30.0, entity.proteinGrams)
        assertEquals(15.0, entity.fatGrams)
        assertEquals(50.0, entity.carbsGrams)
        assertEquals("title.jpg", entity.titleImageRef)
        assertEquals("book", entity.source)
        assertEquals(false, entity.isFavorite)
        assertEquals(true, entity.isArchived)
        assertEquals(3, entity.cookedCount)
        assertEquals(now.toEpochMilli(), entity.lastCookedAt)
        assertEquals(now.toEpochMilli(), entity.createdAt)
        assertEquals(now.toEpochMilli(), entity.updatedAt)
    }

    @Test
    fun `toEntity maps null nutrition to null fields`() {
        val now = Instant.now()
        val recipe = Recipe(
            id = 1L,
            title = "Simple",
            ingredients = listOf(Ingredient("Water", null, null)),
            steps = emptyList(),
            nutrition = null,
            createdAt = now,
            updatedAt = now
        )

        val entity = recipe.toEntity()

        assertNull(entity.caloriesKcal)
        assertNull(entity.proteinGrams)
        assertNull(entity.fatGrams)
        assertNull(entity.carbsGrams)
    }

    @Test
    fun `toEntity maps null difficulty to null`() {
        val now = Instant.now()
        val recipe = Recipe(
            id = 1L,
            title = "Simple",
            ingredients = listOf(Ingredient("Water", null, null)),
            steps = emptyList(),
            difficulty = null,
            createdAt = now,
            updatedAt = now
        )

        val entity = recipe.toEntity()

        assertNull(entity.difficulty)
    }

    @Test
    fun `toSummary maps fields correctly`() {
        val summary = sampleEntity.toSummary(sampleCategories)

        assertEquals(1L, summary.id)
        assertEquals("Pasta Carbonara", summary.title)
        assertEquals("img/pasta.jpg", summary.titleImageRef)
        assertEquals(true, summary.isFavorite)
        assertEquals(listOf("Mittagessen", "High Protein"), summary.categories)
        assertEquals(Difficulty.MEDIUM, summary.difficulty)
        assertEquals(20, summary.cookTimeMinutes)
        assertEquals(10, summary.prepTimeMinutes)
        assertEquals(5, summary.cookedCount)
        assertEquals(Instant.ofEpochMilli(1705312200000L), summary.lastCookedAt)
        assertEquals(Instant.ofEpochMilli(1704067200000L), summary.createdAt)
        assertEquals(false, summary.isArchived)
    }

    @Test
    fun `toDomain maps images sorted by sortOrder`() {
        val images = listOf(
            RecipeImageEntity(2, 1L, "img/second.jpg", false, 1),
            RecipeImageEntity(1, 1L, "img/first.jpg", false, 0)
        )

        val recipe = sampleEntity.toDomain(
            ingredients = sampleIngredients,
            steps = sampleSteps,
            categories = sampleCategories,
            tags = sampleTags,
            notes = sampleNotes,
            images = images
        )

        assertEquals("img/first.jpg", recipe.imageRefs[0])
        assertEquals("img/second.jpg", recipe.imageRefs[1])
    }

    @Test
    fun `toDomain handles empty related entities`() {
        val recipe = sampleEntity.toDomain(
            ingredients = emptyList(),
            steps = emptyList(),
            categories = emptyList(),
            tags = emptyList(),
            notes = emptyList(),
            images = emptyList()
        )

        assertEquals(emptyList<Ingredient>(), recipe.ingredients)
        assertEquals(emptyList<String>(), recipe.steps)
        assertEquals(emptyList<String>(), recipe.categories)
        assertEquals(emptyList<String>(), recipe.tags)
        assertEquals(emptyList<Note>(), recipe.notes)
        assertEquals(emptyList<String>(), recipe.imageRefs)
    }
}
