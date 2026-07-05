package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.domain.model.Ingredient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@DisplayName("ScalePortionsUseCase")
class ScalePortionsUseCaseTest {

    private lateinit var useCase: ScalePortionsUseCase

    @BeforeEach
    fun setUp() {
        useCase = ScalePortionsUseCase()
    }

    @Test
    @DisplayName("scaling down halves amounts (4 portions to 2)")
    fun `scaling down halves amounts`() {
        val ingredients = listOf(
            Ingredient(name = "Mehl", amount = 400.0, unit = "g"),
            Ingredient(name = "Zucker", amount = 200.0, unit = "g"),
            Ingredient(name = "Eier", amount = 4.0, unit = "Stück")
        )

        val result = useCase(ingredients, originalPortions = 4, newPortions = 2)

        assertTrue(result.isSuccess)
        val scaled = result.getOrThrow()
        assertEquals(200.0, scaled[0].amount)
        assertEquals(100.0, scaled[1].amount)
        assertEquals(2.0, scaled[2].amount)
    }

    @Test
    @DisplayName("scaling up triples amounts (2 portions to 6)")
    fun `scaling up triples amounts`() {
        val ingredients = listOf(
            Ingredient(name = "Mehl", amount = 200.0, unit = "g"),
            Ingredient(name = "Milch", amount = 150.0, unit = "ml")
        )

        val result = useCase(ingredients, originalPortions = 2, newPortions = 6)

        assertTrue(result.isSuccess)
        val scaled = result.getOrThrow()
        assertEquals(600.0, scaled[0].amount)
        assertEquals(450.0, scaled[1].amount)
    }

    @Test
    @DisplayName("rounds to 2 decimal places")
    fun `rounds to 2 decimal places`() {
        val ingredients = listOf(
            Ingredient(name = "Butter", amount = 100.0, unit = "g")
        )

        // 100 * 3 / 7 = 42.857142... -> rounded to 42.86
        val result = useCase(ingredients, originalPortions = 7, newPortions = 3)

        assertTrue(result.isSuccess)
        val scaled = result.getOrThrow()
        assertEquals(42.86, scaled[0].amount)
    }

    @Test
    @DisplayName("null amounts remain null")
    fun `null amounts remain null`() {
        val ingredients = listOf(
            Ingredient(name = "Salz", amount = null, unit = null),
            Ingredient(name = "Pfeffer", amount = null, unit = "Prise"),
            Ingredient(name = "Mehl", amount = 200.0, unit = "g")
        )

        val result = useCase(ingredients, originalPortions = 4, newPortions = 8)

        assertTrue(result.isSuccess)
        val scaled = result.getOrThrow()
        assertEquals(null, scaled[0].amount)
        assertEquals(null, scaled[1].amount)
        assertEquals(400.0, scaled[2].amount)
    }

    @ParameterizedTest
    @ValueSource(ints = [0, -1, -100, 100, 200])
    @DisplayName("invalid portion counts are rejected")
    fun `invalid portion counts are rejected`(invalidPortions: Int) {
        val ingredients = listOf(
            Ingredient(name = "Mehl", amount = 200.0, unit = "g")
        )

        val result = useCase(ingredients, originalPortions = 4, newPortions = invalidPortions)

        assertTrue(result.isFailure)
        val exception = result.exceptionOrNull()
        assertTrue(exception is IllegalArgumentException)
        assertEquals("Portion count must be between 1 and 99", exception?.message)
    }

    @Test
    @DisplayName("portions equal to original returns unchanged amounts")
    fun `portions equal to original returns unchanged amounts`() {
        val ingredients = listOf(
            Ingredient(name = "Mehl", amount = 250.0, unit = "g"),
            Ingredient(name = "Zucker", amount = 75.5, unit = "g"),
            Ingredient(name = "Salz", amount = null, unit = null)
        )

        val result = useCase(ingredients, originalPortions = 4, newPortions = 4)

        assertTrue(result.isSuccess)
        val scaled = result.getOrThrow()
        assertEquals(250.0, scaled[0].amount)
        assertEquals(75.5, scaled[1].amount)
        assertEquals(null, scaled[2].amount)
    }

    @Test
    @DisplayName("originalPortions of 0 is coerced to 1")
    fun `originalPortions of 0 is coerced to 1`() {
        val ingredients = listOf(
            Ingredient(name = "Mehl", amount = 200.0, unit = "g")
        )

        val result = useCase(ingredients, originalPortions = 0, newPortions = 3)

        assertTrue(result.isSuccess)
        val scaled = result.getOrThrow()
        // 200 * 3 / 1 = 600
        assertEquals(600.0, scaled[0].amount)
    }

    @Test
    @DisplayName("empty ingredients list returns empty list")
    fun `empty ingredients list returns empty list`() {
        val result = useCase(emptyList(), originalPortions = 4, newPortions = 2)

        assertTrue(result.isSuccess)
        assertEquals(emptyList<Ingredient>(), result.getOrThrow())
    }

    @Test
    @DisplayName("boundary valid portion counts (1 and 99) are accepted")
    fun `boundary valid portion counts are accepted`() {
        val ingredients = listOf(
            Ingredient(name = "Mehl", amount = 100.0, unit = "g")
        )

        val result1 = useCase(ingredients, originalPortions = 1, newPortions = 1)
        assertTrue(result1.isSuccess)
        assertEquals(100.0, result1.getOrThrow()[0].amount)

        val result99 = useCase(ingredients, originalPortions = 1, newPortions = 99)
        assertTrue(result99.isSuccess)
        assertEquals(9900.0, result99.getOrThrow()[0].amount)
    }

    @Test
    @DisplayName("ingredient name and unit are preserved during scaling")
    fun `ingredient name and unit are preserved during scaling`() {
        val ingredients = listOf(
            Ingredient(name = "Mehl", amount = 200.0, unit = "g"),
            Ingredient(name = "Vanillezucker", amount = null, unit = "Päckchen")
        )

        val result = useCase(ingredients, originalPortions = 2, newPortions = 4)

        assertTrue(result.isSuccess)
        val scaled = result.getOrThrow()
        assertEquals("Mehl", scaled[0].name)
        assertEquals("g", scaled[0].unit)
        assertEquals("Vanillezucker", scaled[1].name)
        assertEquals("Päckchen", scaled[1].unit)
    }
}
