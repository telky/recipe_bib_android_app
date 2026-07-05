package com.rezeptbibliothek.app.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezeptbibliothek.app.domain.ExportEngine
import com.rezeptbibliothek.app.domain.model.ExportFormat
import com.rezeptbibliothek.app.domain.model.ExportResult
import com.rezeptbibliothek.app.domain.model.Recipe
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * UI state for the export flow.
 */
data class ExportUiState(
    val selectedFormat: ExportFormat = ExportFormat.JSON,
    val isProcessing: Boolean = false,
    val exportData: ByteArray? = null,
    val error: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ExportUiState) return false
        if (selectedFormat != other.selectedFormat) return false
        if (isProcessing != other.isProcessing) return false
        if (exportData != null) {
            if (other.exportData == null) return false
            if (!exportData.contentEquals(other.exportData)) return false
        } else if (other.exportData != null) return false
        if (error != other.error) return false
        return true
    }

    override fun hashCode(): Int {
        var result = selectedFormat.hashCode()
        result = 31 * result + isProcessing.hashCode()
        result = 31 * result + (exportData?.contentHashCode() ?: 0)
        result = 31 * result + (error?.hashCode() ?: 0)
        return result
    }
}

/**
 * ViewModel managing the recipe export flow:
 * format selection → generation → share/save.
 *
 * Handles error states for export failures and propagates
 * user-friendly error messages in German.
 *
 * Requirements: 2.1, 2.2, 2.8, 2.9, 2.10, 18.1, 18.5, 18.6
 */
@HiltViewModel
class ExportViewModel @Inject constructor(
    private val exportEngine: ExportEngine
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    /**
     * Sets the export format for subsequent export operations.
     */
    fun setFormat(format: ExportFormat) {
        _uiState.value = _uiState.value.copy(selectedFormat = format, error = null)
    }

    /**
     * Exports a single recipe in the currently selected format.
     * On success, the generated data is stored in [ExportUiState.exportData]
     * for sharing or saving.
     */
    fun exportSingle(recipe: Recipe) {
        val format = _uiState.value.selectedFormat
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, error = null, exportData = null)
            try {
                val data = when (format) {
                    ExportFormat.JSON -> exportEngine.exportToJson(recipe).toByteArray(Charsets.UTF_8)
                    ExportFormat.PDF -> exportEngine.exportToPdf(recipe)
                    ExportFormat.MARKDOWN -> exportEngine.exportToMarkdown(recipe).toByteArray(Charsets.UTF_8)
                    ExportFormat.TEXT -> exportEngine.exportToText(recipe).toByteArray(Charsets.UTF_8)
                }
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    exportData = data
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    error = mapExportError(format, e)
                )
            }
        }
    }

    /**
     * Exports a batch of recipes (up to 50) in the currently selected format.
     * On success, the combined data is stored in [ExportUiState.exportData].
     */
    fun exportBatch(recipes: List<Recipe>) {
        val format = _uiState.value.selectedFormat
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, error = null, exportData = null)
            try {
                when (val result = exportEngine.batchExport(recipes, format)) {
                    is ExportResult.Success -> {
                        _uiState.value = _uiState.value.copy(
                            isProcessing = false,
                            exportData = result.data
                        )
                    }
                    is ExportResult.Error -> {
                        _uiState.value = _uiState.value.copy(
                            isProcessing = false,
                            error = result.message
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    error = mapExportError(format, e)
                )
            }
        }
    }

    /**
     * Triggers the system share sheet with the currently generated export data.
     * Returns the export data for the UI layer to create a share intent.
     * Returns null if no export data is available.
     */
    fun share(): ByteArray? {
        return _uiState.value.exportData
    }

    /**
     * Provides the export data for saving to a user-selected URI.
     * The actual file writing is handled by the UI layer using ContentResolver.
     * Returns null if no export data is available.
     */
    fun save(uri: Uri): ByteArray? {
        return _uiState.value.exportData
    }

    /**
     * Dismisses the current export state (error or completed export) and resets to idle.
     */
    fun dismiss() {
        _uiState.value = ExportUiState(selectedFormat = _uiState.value.selectedFormat)
    }

    /**
     * Maps exceptions to user-friendly German error messages based on export format.
     */
    private fun mapExportError(format: ExportFormat, e: Exception): String {
        val formatName = when (format) {
            ExportFormat.JSON -> "JSON"
            ExportFormat.PDF -> "PDF"
            ExportFormat.MARKDOWN -> "Markdown"
            ExportFormat.TEXT -> "Text"
        }
        return "$formatName-Export fehlgeschlagen: ${e.message ?: "Unbekannter Fehler"}"
    }
}
