package com.rezeptbibliothek.app.data.repository

import android.content.Context
import android.net.Uri
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.RecipeImageDao
import com.rezeptbibliothek.app.data.local.entity.RecipeImageEntity
import com.rezeptbibliothek.app.domain.ImageRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject

/**
 * Implementation of [ImageRepository] that stores recipe images as local files
 * in the app's internal storage and manages their metadata in Room.
 */
class ImageRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val recipeImageDao: RecipeImageDao,
    private val recipeDao: RecipeDao
) : ImageRepository {

    companion object {
        private const val MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB
        private const val MAX_ADDITIONAL_IMAGES = 20
        private const val IMAGE_DIR = "recipe_images"

        private val SUPPORTED_MIME_TYPES = setOf(
            "image/jpeg",
            "image/png"
        )

        private val SUPPORTED_EXTENSIONS = setOf(
            "jpg", "jpeg", "png"
        )
    }

    override suspend fun addImage(
        recipeId: Long,
        sourceUri: Uri,
        isTitleImage: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            // Validate format
            if (!isFormatSupported(sourceUri)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Unsupported format. Only JPEG and PNG images are supported.")
                )
            }

            // Validate file size
            val fileSize = getFileSize(sourceUri)
            if (fileSize > MAX_FILE_SIZE_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException("File size exceeds maximum of 10 MB.")
                )
            }

            // Check image count limit (1 title + 20 additional)
            val currentCount = recipeImageDao.countByRecipeId(recipeId)
            if (currentCount >= MAX_ADDITIONAL_IMAGES + 1) {
                return@withContext Result.failure(
                    IllegalStateException("Maximum number of images (21) reached for this recipe.")
                )
            }

            // Check available storage
            val storageDir = getRecipeImageDir(recipeId)
            if (!hasEnoughStorage(storageDir, fileSize)) {
                return@withContext Result.failure(
                    IOException("Insufficient storage space to save the image.")
                )
            }

            // Copy file to internal storage
            val extension = resolveExtension(sourceUri)
            val fileName = "${UUID.randomUUID()}.$extension"
            val destFile = File(storageDir, fileName)

            copyFileFromUri(sourceUri, destFile)

            val filePath = destFile.absolutePath

            // Determine sort order
            val sortOrder = currentCount

            // Insert image entity
            val imageEntity = RecipeImageEntity(
                recipeId = recipeId,
                filePath = filePath,
                isTitleImage = isTitleImage,
                sortOrder = sortOrder
            )
            val imageId = recipeImageDao.insert(imageEntity)

            // If title image: update existing title images and recipe entity
            if (isTitleImage) {
                recipeImageDao.setTitleImage(recipeId, imageId)
                recipeDao.updateTitleImageRef(recipeId, filePath)
            }

            Result.success(filePath)
        } catch (e: SecurityException) {
            Result.failure(IOException("Cannot access the selected image. Permission denied."))
        } catch (e: IOException) {
            Result.failure(IOException("Insufficient storage space to save the image."))
        } catch (e: Exception) {
            Result.failure(IOException("Failed to save image: ${e.message}"))
        }
    }

    override suspend fun removeImage(recipeId: Long, imageId: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val imageEntity = recipeImageDao.getById(imageId)
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Image not found.")
                    )

                // Delete the physical file
                val file = File(imageEntity.filePath)
                if (file.exists()) {
                    file.delete()
                }

                // Delete the database entry
                recipeImageDao.delete(imageId)

                // If this was the title image, clear the title image ref on the recipe
                if (imageEntity.isTitleImage) {
                    recipeDao.updateTitleImageRef(recipeId, null)
                }

                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(IOException("Failed to remove image: ${e.message}"))
            }
        }

    override suspend fun setTitleImage(recipeId: Long, imageId: Long): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val imageEntity = recipeImageDao.getById(imageId)
                    ?: return@withContext Result.failure(
                        IllegalArgumentException("Image not found.")
                    )

                // Update the DAO (clears previous title, marks new one)
                recipeImageDao.setTitleImage(recipeId, imageId)

                // Update the recipe entity's titleImageRef
                recipeDao.updateTitleImageRef(recipeId, imageEntity.filePath)

                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(IOException("Failed to set title image: ${e.message}"))
            }
        }

    override suspend fun getImagesForRecipe(recipeId: Long): List<RecipeImageEntity> {
        return recipeImageDao.getByRecipeId(recipeId)
    }

    // --- Private helper methods ---

    private fun getRecipeImageDir(recipeId: Long): File {
        val dir = File(context.filesDir, "$IMAGE_DIR/$recipeId")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun isFormatSupported(uri: Uri): Boolean {
        // Check MIME type first
        val mimeType = context.contentResolver.getType(uri)
        if (mimeType != null) {
            return mimeType in SUPPORTED_MIME_TYPES
        }

        // Fallback to extension check
        val extension = getExtensionFromUri(uri)
        return extension in SUPPORTED_EXTENSIONS
    }

    private fun getFileSize(uri: Uri): Long {
        return context.contentResolver.openAssetFileDescriptor(uri, "r")?.use {
            it.length
        } ?: 0L
    }

    private fun hasEnoughStorage(dir: File, requiredBytes: Long): Boolean {
        return dir.usableSpace > requiredBytes
    }

    private fun resolveExtension(uri: Uri): String {
        val mimeType = context.contentResolver.getType(uri)
        return when (mimeType) {
            "image/png" -> "png"
            "image/jpeg" -> "jpg"
            else -> {
                val ext = getExtensionFromUri(uri)
                if (ext in SUPPORTED_EXTENSIONS) ext else "jpg"
            }
        }
    }

    private fun getExtensionFromUri(uri: Uri): String {
        val path = uri.path ?: return ""
        val dotIndex = path.lastIndexOf('.')
        return if (dotIndex >= 0) path.substring(dotIndex + 1).lowercase() else ""
    }

    private fun copyFileFromUri(sourceUri: Uri, destFile: File) {
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: throw IOException("Cannot open source image for reading.")
    }
}
