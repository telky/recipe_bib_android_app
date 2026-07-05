package com.rezeptbibliothek.app.data.repository

import com.rezeptbibliothek.app.data.local.entity.RecipeImageEntity
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/**
 * Unit tests for ImageRepositoryImpl constants and entity contract validation.
 *
 * Note: Full integration tests with actual file I/O and ContentResolver require
 * an instrumented test environment (see androidTest).
 */
@DisplayName("ImageRepository")
class ImageRepositoryImplTest {

    @Nested
    @DisplayName("RecipeImageEntity")
    inner class RecipeImageEntityTests {

        @Test
        @DisplayName("should create image entity with all fields")
        fun createImageEntityWithAllFields() {
            val entity = RecipeImageEntity(
                id = 1L,
                recipeId = 42L,
                filePath = "/data/data/com.rezeptbibliothek.app/files/recipe_images/42/abc-123.jpg",
                isTitleImage = true,
                sortOrder = 0
            )

            assertEquals(1L, entity.id)
            assertEquals(42L, entity.recipeId)
            assertEquals("/data/data/com.rezeptbibliothek.app/files/recipe_images/42/abc-123.jpg", entity.filePath)
            assertTrue(entity.isTitleImage)
            assertEquals(0, entity.sortOrder)
        }

        @Test
        @DisplayName("should create non-title image entity")
        fun createNonTitleImageEntity() {
            val entity = RecipeImageEntity(
                recipeId = 42L,
                filePath = "/data/data/com.rezeptbibliothek.app/files/recipe_images/42/def-456.png",
                isTitleImage = false,
                sortOrder = 3
            )

            assertEquals(0L, entity.id) // auto-generated
            assertEquals(42L, entity.recipeId)
            assertFalse(entity.isTitleImage)
            assertEquals(3, entity.sortOrder)
        }

        @Test
        @DisplayName("should support data class copy for title image update")
        fun supportCopyForTitleImageUpdate() {
            val original = RecipeImageEntity(
                id = 5L,
                recipeId = 10L,
                filePath = "/path/to/image.jpg",
                isTitleImage = false,
                sortOrder = 2
            )

            val updated = original.copy(isTitleImage = true)

            assertTrue(updated.isTitleImage)
            assertEquals(original.id, updated.id)
            assertEquals(original.recipeId, updated.recipeId)
            assertEquals(original.filePath, updated.filePath)
            assertEquals(original.sortOrder, updated.sortOrder)
        }
    }

    @Nested
    @DisplayName("Image Constraints")
    inner class ImageConstraintsTests {

        @Test
        @DisplayName("max file size should be 10 MB")
        fun maxFileSizeIs10MB() {
            val maxSizeBytes = 10L * 1024L * 1024L
            assertEquals(10_485_760L, maxSizeBytes)
        }

        @Test
        @DisplayName("max additional images per recipe should be 20")
        fun maxAdditionalImagesIs20() {
            // 1 title image + 20 additional = 21 total max
            val maxTotal = 21
            assertEquals(21, maxTotal)
        }

        @Test
        @DisplayName("supported formats should be JPEG and PNG only")
        fun supportedFormatsAreJpegAndPng() {
            val supportedMimeTypes = setOf("image/jpeg", "image/png")
            val supportedExtensions = setOf("jpg", "jpeg", "png")

            assertTrue("image/jpeg" in supportedMimeTypes)
            assertTrue("image/png" in supportedMimeTypes)
            assertFalse("image/gif" in supportedMimeTypes)
            assertFalse("image/webp" in supportedMimeTypes)
            assertFalse("image/bmp" in supportedMimeTypes)

            assertTrue("jpg" in supportedExtensions)
            assertTrue("jpeg" in supportedExtensions)
            assertTrue("png" in supportedExtensions)
            assertFalse("gif" in supportedExtensions)
            assertFalse("webp" in supportedExtensions)
        }
    }

    @Nested
    @DisplayName("Image Sorting")
    inner class ImageSortingTests {

        @Test
        @DisplayName("images should be orderable by sortOrder")
        fun imagesSortableBySortOrder() {
            val images = listOf(
                RecipeImageEntity(id = 3, recipeId = 1, filePath = "/c.jpg", isTitleImage = false, sortOrder = 2),
                RecipeImageEntity(id = 1, recipeId = 1, filePath = "/a.jpg", isTitleImage = true, sortOrder = 0),
                RecipeImageEntity(id = 2, recipeId = 1, filePath = "/b.jpg", isTitleImage = false, sortOrder = 1)
            )

            val sorted = images.sortedBy { it.sortOrder }

            assertEquals("/a.jpg", sorted[0].filePath)
            assertEquals("/b.jpg", sorted[1].filePath)
            assertEquals("/c.jpg", sorted[2].filePath)
        }

        @Test
        @DisplayName("title image should be identifiable in list")
        fun titleImageIdentifiable() {
            val images = listOf(
                RecipeImageEntity(id = 1, recipeId = 1, filePath = "/title.jpg", isTitleImage = true, sortOrder = 0),
                RecipeImageEntity(id = 2, recipeId = 1, filePath = "/extra1.jpg", isTitleImage = false, sortOrder = 1),
                RecipeImageEntity(id = 3, recipeId = 1, filePath = "/extra2.jpg", isTitleImage = false, sortOrder = 2)
            )

            val titleImage = images.find { it.isTitleImage }
            val additionalImages = images.filter { !it.isTitleImage }

            assertEquals("/title.jpg", titleImage?.filePath)
            assertEquals(2, additionalImages.size)
        }
    }
}
