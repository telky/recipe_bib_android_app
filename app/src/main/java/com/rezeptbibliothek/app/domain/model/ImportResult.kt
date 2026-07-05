package com.rezeptbibliothek.app.domain.model

/**
 * Sealed class representing the result of an import operation.
 */
sealed class ImportResult {
    data class Success(val recipe: Recipe) : ImportResult()
    data class Error(val message: String) : ImportResult()
}
