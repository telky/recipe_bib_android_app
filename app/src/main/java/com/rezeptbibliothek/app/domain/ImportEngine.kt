package com.rezeptbibliothek.app.domain

import android.content.Intent
import android.net.Uri
import com.rezeptbibliothek.app.domain.model.ImportResult

/**
 * Interface for importing recipes from various sources.
 * Each method returns an [ImportResult] indicating success or failure.
 */
interface ImportEngine {
    suspend fun importFromText(content: String): ImportResult
    suspend fun importFromUrl(url: String): ImportResult
    suspend fun importFromPdf(uri: Uri): ImportResult
    suspend fun importFromClipboard(): ImportResult
    suspend fun importFromShareIntent(intent: Intent): ImportResult
    suspend fun importFromJson(content: String): ImportResult
    suspend fun importFromMarkdown(content: String): ImportResult
}
