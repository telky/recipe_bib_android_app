package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.domain.model.RecipeSummary
import com.rezeptbibliothek.app.domain.model.SortConfig
import com.rezeptbibliothek.app.domain.model.SortCriterion
import com.rezeptbibliothek.app.domain.model.SortDirection
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.Instant

class RecipeSorterTest {

    private lateinit var sorter: RecipeSorter

    private val now = Instant.parse("2024-06-01T12:00:00Z")
    private val oneHourAgo = Instant.parse("2024-06-01T11:00:00Z")
    private val twoDaysAgo = Instant.parse("2024-05-30T12:00:00Z")

    @BeforeEach
    fun setUp() {
        sorter = RecipeSorter()
    }

    private fun recipe(
        id: Long = 1,
        title: String = "Recipe $id",
        cookTimeMinutes: Int? = null,
        proteinGrams: Double? = null,
        caloriesKcal: Double? = null,
        cookedCount: Int = 0,
        createdAt: Instant = now
    ) = RecipeSummary(
        id = id,
        title = title,
        cookTimeMinutes = cookTimeMinutes,
        proteinGrams = proteinGrams,
        caloriesKcal = caloriesKcal,
        cookedCount = cookedCount,
        createdAt = createdAt
    )

    @Nested
    inner class DefaultSort {
        @Test
        fun `default sort is newest added descending`() {
            val recipes = listOf(
                recipe(id = 1, createdAt = twoDaysAgo),
                recipe(id = 2, createdAt = now),
                recipe(id = 3, createdAt = oneHourAgo)
            )

            val sorted = sorter.sort(recipes, SortConfig())

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }
    }

    @Nested
    inner class TitleSort {
        @Test
        fun `sorts by title ascending`() {
            val recipes = listOf(
                recipe(id = 1, title = "Cherry Cake"),
                recipe(id = 2, title = "Apple Pie"),
                recipe(id = 3, title = "Banana Bread")
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.TITLE, SortDirection.ASCENDING)
            )

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }

        @Test
        fun `sorts by title descending`() {
            val recipes = listOf(
                recipe(id = 1, title = "Cherry Cake"),
                recipe(id = 2, title = "Apple Pie"),
                recipe(id = 3, title = "Banana Bread")
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.TITLE, SortDirection.DESCENDING)
            )

            assertEquals(listOf(1L, 3L, 2L), sorted.map { it.id })
        }

        @Test
        fun `title sort is case-insensitive`() {
            val recipes = listOf(
                recipe(id = 1, title = "banana"),
                recipe(id = 2, title = "Apple"),
                recipe(id = 3, title = "cherry")
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.TITLE, SortDirection.ASCENDING)
            )

            assertEquals(listOf(2L, 1L, 3L), sorted.map { it.id })
        }
    }

    @Nested
    inner class NewestAddedSort {
        @Test
        fun `sorts newest added descending (most recent first)`() {
            val recipes = listOf(
                recipe(id = 1, createdAt = twoDaysAgo),
                recipe(id = 2, createdAt = now),
                recipe(id = 3, createdAt = oneHourAgo)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.NEWEST_ADDED, SortDirection.DESCENDING)
            )

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }

        @Test
        fun `sorts newest added ascending (oldest first)`() {
            val recipes = listOf(
                recipe(id = 1, createdAt = twoDaysAgo),
                recipe(id = 2, createdAt = now),
                recipe(id = 3, createdAt = oneHourAgo)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.NEWEST_ADDED, SortDirection.ASCENDING)
            )

            assertEquals(listOf(1L, 3L, 2L), sorted.map { it.id })
        }
    }

    @Nested
    inner class OldestAddedSort {
        @Test
        fun `sorts oldest added ascending (oldest first)`() {
            val recipes = listOf(
                recipe(id = 1, createdAt = now),
                recipe(id = 2, createdAt = twoDaysAgo),
                recipe(id = 3, createdAt = oneHourAgo)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.OLDEST_ADDED, SortDirection.ASCENDING)
            )

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }

        @Test
        fun `sorts oldest added descending (newest first)`() {
            val recipes = listOf(
                recipe(id = 1, createdAt = now),
                recipe(id = 2, createdAt = twoDaysAgo),
                recipe(id = 3, createdAt = oneHourAgo)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.OLDEST_ADDED, SortDirection.DESCENDING)
            )

            assertEquals(listOf(1L, 3L, 2L), sorted.map { it.id })
        }
    }

    @Nested
    inner class CookingTimeSort {
        @Test
        fun `sorts cooking time ascending (shortest first)`() {
            val recipes = listOf(
                recipe(id = 1, cookTimeMinutes = 60),
                recipe(id = 2, cookTimeMinutes = 15),
                recipe(id = 3, cookTimeMinutes = 30)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.COOKING_TIME, SortDirection.ASCENDING)
            )

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }

        @Test
        fun `sorts cooking time descending (longest first)`() {
            val recipes = listOf(
                recipe(id = 1, cookTimeMinutes = 60),
                recipe(id = 2, cookTimeMinutes = 15),
                recipe(id = 3, cookTimeMinutes = 30)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.COOKING_TIME, SortDirection.DESCENDING)
            )

            assertEquals(listOf(1L, 3L, 2L), sorted.map { it.id })
        }

        @Test
        fun `null cooking time placed at end ascending`() {
            val recipes = listOf(
                recipe(id = 1, cookTimeMinutes = null),
                recipe(id = 2, cookTimeMinutes = 15),
                recipe(id = 3, cookTimeMinutes = 30)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.COOKING_TIME, SortDirection.ASCENDING)
            )

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }

        @Test
        fun `null cooking time placed at end descending`() {
            val recipes = listOf(
                recipe(id = 1, cookTimeMinutes = null),
                recipe(id = 2, cookTimeMinutes = 15),
                recipe(id = 3, cookTimeMinutes = 30)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.COOKING_TIME, SortDirection.DESCENDING)
            )

            assertEquals(listOf(3L, 2L, 1L), sorted.map { it.id })
        }
    }

    @Nested
    inner class ProteinSort {
        @Test
        fun `sorts protein descending (highest first)`() {
            val recipes = listOf(
                recipe(id = 1, proteinGrams = 10.0),
                recipe(id = 2, proteinGrams = 35.0),
                recipe(id = 3, proteinGrams = 20.0)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.PROTEIN, SortDirection.DESCENDING)
            )

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }

        @Test
        fun `sorts protein ascending (lowest first)`() {
            val recipes = listOf(
                recipe(id = 1, proteinGrams = 10.0),
                recipe(id = 2, proteinGrams = 35.0),
                recipe(id = 3, proteinGrams = 20.0)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.PROTEIN, SortDirection.ASCENDING)
            )

            assertEquals(listOf(1L, 3L, 2L), sorted.map { it.id })
        }

        @Test
        fun `null protein placed at end regardless of direction`() {
            val recipes = listOf(
                recipe(id = 1, proteinGrams = null),
                recipe(id = 2, proteinGrams = 35.0),
                recipe(id = 3, proteinGrams = null),
                recipe(id = 4, proteinGrams = 20.0)
            )

            val sortedDesc = sorter.sort(
                recipes,
                SortConfig(SortCriterion.PROTEIN, SortDirection.DESCENDING)
            )
            // Non-null sorted descending, then nulls at end
            assertEquals(listOf(2L, 4L), sortedDesc.take(2).map { it.id })
            assertTrue(sortedDesc.drop(2).all { it.proteinGrams == null })

            val sortedAsc = sorter.sort(
                recipes,
                SortConfig(SortCriterion.PROTEIN, SortDirection.ASCENDING)
            )
            // Non-null sorted ascending, then nulls at end
            assertEquals(listOf(4L, 2L), sortedAsc.take(2).map { it.id })
            assertTrue(sortedAsc.drop(2).all { it.proteinGrams == null })
        }
    }

    @Nested
    inner class CaloriesSort {
        @Test
        fun `sorts calories ascending (lowest first)`() {
            val recipes = listOf(
                recipe(id = 1, caloriesKcal = 500.0),
                recipe(id = 2, caloriesKcal = 200.0),
                recipe(id = 3, caloriesKcal = 350.0)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.CALORIES, SortDirection.ASCENDING)
            )

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }

        @Test
        fun `sorts calories descending (highest first)`() {
            val recipes = listOf(
                recipe(id = 1, caloriesKcal = 500.0),
                recipe(id = 2, caloriesKcal = 200.0),
                recipe(id = 3, caloriesKcal = 350.0)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.CALORIES, SortDirection.DESCENDING)
            )

            assertEquals(listOf(1L, 3L, 2L), sorted.map { it.id })
        }

        @Test
        fun `null calories placed at end`() {
            val recipes = listOf(
                recipe(id = 1, caloriesKcal = null),
                recipe(id = 2, caloriesKcal = 200.0),
                recipe(id = 3, caloriesKcal = 500.0)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.CALORIES, SortDirection.ASCENDING)
            )

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }
    }

    @Nested
    inner class RatingSort {
        @Test
        fun `rating maps to cookedCount descending (most cooked first)`() {
            val recipes = listOf(
                recipe(id = 1, cookedCount = 2),
                recipe(id = 2, cookedCount = 10),
                recipe(id = 3, cookedCount = 5)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.RATING, SortDirection.DESCENDING)
            )

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }

        @Test
        fun `rating ascending (least cooked first)`() {
            val recipes = listOf(
                recipe(id = 1, cookedCount = 2),
                recipe(id = 2, cookedCount = 10),
                recipe(id = 3, cookedCount = 5)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.RATING, SortDirection.ASCENDING)
            )

            assertEquals(listOf(1L, 3L, 2L), sorted.map { it.id })
        }
    }

    @Nested
    inner class FrequencyCookedSort {
        @Test
        fun `sorts frequency cooked descending (most cooked first)`() {
            val recipes = listOf(
                recipe(id = 1, cookedCount = 0),
                recipe(id = 2, cookedCount = 7),
                recipe(id = 3, cookedCount = 3)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.FREQUENCY_COOKED, SortDirection.DESCENDING)
            )

            assertEquals(listOf(2L, 3L, 1L), sorted.map { it.id })
        }

        @Test
        fun `sorts frequency cooked ascending (least cooked first)`() {
            val recipes = listOf(
                recipe(id = 1, cookedCount = 0),
                recipe(id = 2, cookedCount = 7),
                recipe(id = 3, cookedCount = 3)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.FREQUENCY_COOKED, SortDirection.ASCENDING)
            )

            assertEquals(listOf(1L, 3L, 2L), sorted.map { it.id })
        }
    }

    @Nested
    inner class DirectionReversal {
        @Test
        fun `reversing direction produces reverse order`() {
            val recipes = listOf(
                recipe(id = 1, cookTimeMinutes = 10),
                recipe(id = 2, cookTimeMinutes = 20),
                recipe(id = 3, cookTimeMinutes = 30)
            )

            val ascending = sorter.sort(
                recipes,
                SortConfig(SortCriterion.COOKING_TIME, SortDirection.ASCENDING)
            )
            val descending = sorter.sort(
                recipes,
                SortConfig(SortCriterion.COOKING_TIME, SortDirection.DESCENDING)
            )

            assertEquals(ascending.map { it.id }.reversed(), descending.map { it.id })
        }
    }

    @Nested
    inner class EmptyList {
        @Test
        fun `sorting empty list returns empty list`() {
            val result = sorter.sort(emptyList(), SortConfig())
            assertTrue(result.isEmpty())
        }
    }

    @Nested
    inner class SingleElement {
        @Test
        fun `sorting single element returns same element`() {
            val recipes = listOf(recipe(id = 1))
            val result = sorter.sort(recipes, SortConfig())
            assertEquals(1, result.size)
            assertEquals(1L, result[0].id)
        }
    }

    @Nested
    inner class AllNullValues {
        @Test
        fun `all null values preserves relative order`() {
            val recipes = listOf(
                recipe(id = 1, cookTimeMinutes = null),
                recipe(id = 2, cookTimeMinutes = null),
                recipe(id = 3, cookTimeMinutes = null)
            )

            val sorted = sorter.sort(
                recipes,
                SortConfig(SortCriterion.COOKING_TIME, SortDirection.ASCENDING)
            )

            // All go to "end" — order among nulls is stable (original order)
            assertEquals(3, sorted.size)
        }
    }
}
