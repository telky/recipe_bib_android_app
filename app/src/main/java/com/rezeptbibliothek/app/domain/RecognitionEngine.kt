package com.rezeptbibliothek.app.domain

import com.rezeptbibliothek.app.domain.model.RecognitionResult

/**
 * Interface for recognizing and structuring raw recipe content.
 * Handles parsing of unstructured text into structured recipe data,
 * including German locale support for units and fractions.
 */
interface RecognitionEngine {
    suspend fun recognize(rawContent: String): RecognitionResult
}
