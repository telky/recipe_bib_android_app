package com.rezeptbibliothek.app.domain.model

/**
 * Sealed class representing the result of a batch export operation.
 */
sealed class ExportResult {
    data class Success(val data: ByteArray) : ExportResult() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Success) return false
            return data.contentEquals(other.data)
        }

        override fun hashCode(): Int = data.contentHashCode()
    }

    data class Error(val message: String) : ExportResult()
}
