package com.rezeptbibliothek.app.viewmodel

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezeptbibliothek.app.domain.ImportEngine
import com.rezeptbibliothek.app.domain.RecipeRepository
import com.rezeptbibliothek.app.domain.model.ImportResult
import com.rezeptbibliothek.app.domain.model.Recipe
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Sealed class representing the import source type.
 */
sealed class ImportSource {
    data object Text : ImportSource()
    data object Url : ImportSource()
    data object Clipboard : ImportSource()
    data object ShareIntent : ImportSource()
    data object Json : ImportSource()
    data object Markdown : ImportSource()
    data object Pdf : ImportSource()
}

/**
 * UI state for the import flow.
 */
data class ImportUiState(
    val importSource: ImportSource? = null,
    val isProcessing: Boolean = false,
    val previewRecipe: Recipe? = null,
    val error: String? = null
)

/**
 * ViewModel managing the recipe import flow:
 * source selection → processing → review → save.
 *
 * Handles error states for import failures and propagates
 * user-friendly error messages in German.
 *
 * Requirements: 2.1, 2.2, 2.8, 2.9, 2.10, 18.1, 18.5, 18.6
 */
@HiltViewModel
class ImportViewModel @Inject constructor(
    private val importEngine: ImportEngine,
    private val recipeRepository: RecipeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportUiState())
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    /**
     * Imports a recipe from raw text content.
     * The text is parsed and structured via the ImportEngine.
     */
    fun importFromText(content: String) {
        executeImport(ImportSource.Text) {
            importEngine.importFromText(content)
        }
    }

    /**
     * Imports a recipe from a URL.
     * The URL content is fetched (with 30s timeout) and parsed.
     */
    fun importFromUrl(url: String) {
        executeImport(ImportSource.Url) {
            importEngine.importFromUrl(url)
        }
    }

    /**
     * Imports a recipe from the system clipboard content.
     */
    fun importFromClipboard() {
        executeImport(ImportSource.Clipboard) {
            importEngine.importFromClipboard()
        }
    }

    /**
     * Imports a recipe from a shared intent (e.g., from another app).
     */
    fun importFromShareIntent(intent: Intent) {
        executeImport(ImportSource.ShareIntent) {
            importEngine.importFromShareIntent(intent)
        }
    }

    /**
     * Imports a recipe from JSON content with schema validation.
     */
    fun importFromJson(content: String) {
        executeImport(ImportSource.Json) {
            importEngine.importFromJson(content)
        }
    }

    /**
     * Imports a recipe from Markdown content.
     */
    fun importFromMarkdown(content: String) {
        executeImport(ImportSource.Markdown) {
            importEngine.importFromMarkdown(content)
        }
    }

    /**
     * Imports a recipe from a PDF file.
     */
    fun importFromPdf(uri: Uri) {
        executeImport(ImportSource.Pdf) {
            importEngine.importFromPdf(uri)
        }
    }

    /**
     * Saves the previewed recipe to the local database after user review.
     * Clears the preview state on success.
     */
    fun saveRecipe() {
        val recipe = _uiState.value.previewRecipe ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isProcessing = true, error = null)
            try {
                recipeRepository.insert(recipe)
                _uiState.value = ImportUiState() // Reset to initial state on success
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    error = "Rezept konnte nicht gespeichert werden: ${e.message ?: "Unbekannter Fehler"}"
                )
            }
        }
    }

    /**
     * Dismisses the current import state (error or preview) and resets to idle.
     */
    fun dismiss() {
        _uiState.value = ImportUiState()
    }

    /**
     * Executes an import operation, managing loading and error states.
     * On success, sets the preview recipe for user review before saving.
     */
    private fun executeImport(source: ImportSource, importAction: suspend () -> ImportResult) {
        viewModelScope.launch {
            _uiState.value = ImportUiState(
                importSource = source,
                isProcessing = true
            )

            try {
                when (val result = importAction()) {
                    is ImportResult.Success -> {
                        _uiState.value = _uiState.value.copy(
                            isProcessing = false,
                            previewRecipe = result.recipe,
                            error = null
                        )
                    }
                    is ImportResult.Error -> {
                        _uiState.value = _uiState.value.copy(
                            isProcessing = false,
                            error = result.message
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    error = mapImportError(source, e)
                )
            }
        }
    }

    /**
     * Maps exceptions to user-friendly German error messages based on import source.
     */
    private fun mapImportError(source: ImportSource, e: Exception): String {
        val baseMessage = when (source) {
            ImportSource.Text -> "Text-Import fehlgeschlagen"
            ImportSource.Url -> "URL-Import fehlgeschlagen"
            ImportSource.Clipboard -> "Zwischenablage-Import fehlgeschlagen"
            ImportSource.ShareIntent -> "Teilen-Import fehlgeschlagen"
            ImportSource.Json -> "JSON-Import fehlgeschlagen"
            ImportSource.Markdown -> "Markdown-Import fehlgeschlagen"
            ImportSource.Pdf -> "PDF-Import fehlgeschlagen"
        }
        return "$baseMessage: ${e.message ?: "Unbekannter Fehler"}"
    }
}
