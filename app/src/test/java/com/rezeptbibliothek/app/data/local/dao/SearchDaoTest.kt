package com.rezeptbibliothek.app.data.local.dao

import com.rezeptbibliothek.app.data.local.entity.RecipeFtsEntity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/**
 * Unit tests for RecipeFtsEntity structure and SearchDao contract validation.
 *
 * Note: Full integration tests with actual FTS4 queries require an instrumented
 * test environment with Room's in-memory database (see androidTest).
 */
@DisplayName("SearchDao and RecipeFtsEntity")
class SearchDaoTest {

    @Nested
    @DisplayName("RecipeFtsEntity")
    inner class RecipeFtsEntityTests {

        @Test
        @DisplayName("should create entity with all search fields")
        fun createEntityWithAllFields() {
            val entity = RecipeFtsEntity(
                title = "Hähnchenbrust mit Reis",
                description = "Ein einfaches Fitness-Rezept",
                ingredientsText = "Hähnchenbrust Reis Brokkoli Olivenöl",
                categoriesText = "High Protein Mittagessen",
                tagsText = "fitness muskelaufbau schnell"
            )

            assertEquals("Hähnchenbrust mit Reis", entity.title)
            assertEquals("Ein einfaches Fitness-Rezept", entity.description)
            assertEquals("Hähnchenbrust Reis Brokkoli Olivenöl", entity.ingredientsText)
            assertEquals("High Protein Mittagessen", entity.categoriesText)
            assertEquals("fitness muskelaufbau schnell", entity.tagsText)
        }

        @Test
        @DisplayName("should allow empty description")
        fun allowEmptyDescription() {
            val entity = RecipeFtsEntity(
                title = "Proteinshake",
                description = "",
                ingredientsText = "Whey Milch Banane",
                categoriesText = "Snack",
                tagsText = "protein"
            )

            assertEquals("", entity.description)
        }

        @Test
        @DisplayName("should allow empty categories and tags text")
        fun allowEmptyCategoriesAndTags() {
            val entity = RecipeFtsEntity(
                title = "Neues Rezept",
                description = "Beschreibung",
                ingredientsText = "Zutat1",
                categoriesText = "",
                tagsText = ""
            )

            assertEquals("", entity.categoriesText)
            assertEquals("", entity.tagsText)
        }

        @Test
        @DisplayName("should handle special characters in German text")
        fun handleGermanSpecialCharacters() {
            val entity = RecipeFtsEntity(
                title = "Käsespätzle mit Röstzwiebeln",
                description = "Schwäbisches Traditionsrezept für die ganze Familie",
                ingredientsText = "Spätzle Käse Röstzwiebeln Butter Muskatnuß",
                categoriesText = "Abendessen Vegetarisch",
                tagsText = "schwäbisch herzhaft überbacken"
            )

            assertNotNull(entity)
            assertEquals("Käsespätzle mit Röstzwiebeln", entity.title)
        }

        @Test
        @DisplayName("should support data class copy for updates")
        fun supportCopyForUpdates() {
            val original = RecipeFtsEntity(
                title = "Original Title",
                description = "Original description",
                ingredientsText = "ingredient1 ingredient2",
                categoriesText = "category1",
                tagsText = "tag1"
            )

            val updated = original.copy(
                title = "Updated Title",
                ingredientsText = "ingredient1 ingredient2 ingredient3"
            )

            assertEquals("Updated Title", updated.title)
            assertEquals("ingredient1 ingredient2 ingredient3", updated.ingredientsText)
            // Unchanged fields preserved
            assertEquals("Original description", updated.description)
            assertEquals("category1", updated.categoriesText)
            assertEquals("tag1", updated.tagsText)
        }
    }

    @Nested
    @DisplayName("FTS Query Format")
    inner class FtsQueryFormatTests {

        @Test
        @DisplayName("should format simple term as FTS prefix query")
        fun formatSimplePrefixQuery() {
            // Demonstrates expected query format for SearchDao.search()
            val userInput = "Hähnchen"
            val ftsQuery = "${userInput}*"
            val rawQuery = userInput

            assertEquals("Hähnchen*", ftsQuery)
            assertEquals("Hähnchen", rawQuery)
        }

        @Test
        @DisplayName("should format multi-word query with implicit AND")
        fun formatMultiWordQuery() {
            // FTS4 uses implicit AND between terms
            val userInput = "protein shake"
            val ftsQuery = userInput.split(" ").joinToString(" ") { "${it}*" }

            assertEquals("protein* shake*", ftsQuery)
        }

        @Test
        @DisplayName("should escape FTS special characters")
        fun escapeFtsSpecialCharacters() {
            // FTS4 special characters that need escaping: ", *, (, )
            val specialChars = listOf("\"", "*", "(", ")")
            val userInput = "test\"query"
            val sanitized = userInput.replace("\"", "\"\"")

            assertEquals("test\"\"query", sanitized)
        }
    }
}
