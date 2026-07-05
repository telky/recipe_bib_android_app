package com.rezeptbibliothek.app.domain

import com.rezeptbibliothek.app.domain.model.ExportFormat
import com.rezeptbibliothek.app.domain.model.ExportResult
import com.rezeptbibliothek.app.domain.model.Recipe

/**
 * Interface for exporting recipes to various formats.
 */
interface ExportEngine {
    suspend fun exportToJson(recipe: Recipe): String
    suspend fun exportToPdf(recipe: Recipe): ByteArray
    suspend fun exportToMarkdown(recipe: Recipe): String
    suspend fun exportToText(recipe: Recipe): String
    suspend fun batchExport(recipes: List<Recipe>, format: ExportFormat): ExportResult
}
