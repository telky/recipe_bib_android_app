package com.rezeptbibliothek.app.domain

import android.net.Uri
import com.rezeptbibliothek.app.data.local.entity.RecipeImageEntity

/**
 * Repository interface for managing recipe images.
 * Handles local file storage, title image assignment, and cleanup.
 */
interface ImageRepository {
    /**
     * Adds an image to a recipe by copying it from the source URI to internal storage.
     * Validates format (JPEG/PNG) and size (≤10 MB).
     *
     * @param recipeId The recipe to associate the image with.
     * @param sourceUri The URI of the image to copy.
     * @param isTitleImage Whether this image should be the recipe's title image.
     * @return Result containing the internal file path on success, or an error on failure.
     */
    suspend fun addImage(recipeId: Long, sourceUri: Uri, isTitleImage: Boolean): Result<String>

    /**
     * Removes an image from a recipe, deleting the file from internal storage.
     * If the removed image was the title image, clears the title image assignment.
     *
     * @param recipeId The recipe the image belongs to.
     * @param imageId The ID of the image entity to remove.
     * @return Result indicating success or describing the error.
     */
    suspend fun removeImage(recipeId: Long, imageId: Long): Result<Unit>

    /**
     * Sets the specified image as the title image for the recipe.
     *
     * @param recipeId The recipe to update.
     * @param imageId The ID of the image to set as title.
     * @return Result indicating success or describing the error.
     */
    suspend fun setTitleImage(recipeId: Long, imageId: Long): Result<Unit>

    /**
     * Retrieves all images associated with a recipe, ordered by sortOrder.
     *
     * @param recipeId The recipe to get images for.
     * @return List of image entities for the recipe.
     */
    suspend fun getImagesForRecipe(recipeId: Long): List<RecipeImageEntity>
}
