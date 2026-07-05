package com.rezeptbibliothek.app.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezeptbibliothek.app.domain.RecipeRepository
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Note
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.usecase.AddNoteUseCase
import com.rezeptbibliothek.app.domain.usecase.DeleteNoteUseCase
import com.rezeptbibliothek.app.domain.usecase.EditNoteUseCase
import com.rezeptbibliothek.app.domain.usecase.MarkCookedUseCase
import com.rezeptbibliothek.app.domain.usecase.ScalePortionsUseCase
import com.rezeptbibliothek.app.domain.usecase.ToggleFavoriteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel managing recipe detail state including portion scaling, cooked tracking,
 * favorite toggling, note management, and screen wake lock state.
 *
 * Requirements: 9.1, 9.2, 9.3, 10.2, 10.3, 10.4, 10.5, 12.1, 12.2, 12.3, 15.1, 15.4
 */
@HiltViewModel
class RecipeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val recipeRepository: RecipeRepository,
    private val scalePortionsUseCase: ScalePortionsUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val markCookedUseCase: MarkCookedUseCase,
    private val addNoteUseCase: AddNoteUseCase,
    private val editNoteUseCase: EditNoteUseCase,
    private val deleteNoteUseCase: DeleteNoteUseCase
) : ViewModel() {

    private val _recipe = MutableStateFlow<Recipe?>(null)
    val recipe: StateFlow<Recipe?> = _recipe.asStateFlow()

    private val _scaledIngredients = MutableStateFlow<List<Ingredient>>(emptyList())
    val scaledIngredients: StateFlow<List<Ingredient>> = _scaledIngredients.asStateFlow()

    private val _currentPortions = MutableStateFlow(1)
    val currentPortions: StateFlow<Int> = _currentPortions.asStateFlow()

    private val _isWakeLockActive = MutableStateFlow(false)
    val isWakeLockActive: StateFlow<Boolean> = _isWakeLockActive.asStateFlow()

    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var wakeLockTimeoutJob: Job? = null

    companion object {
        /** Maximum wake lock duration: 2 hours in milliseconds (Requirement 9.3) */
        private const val WAKE_LOCK_MAX_DURATION_MS = 2 * 60 * 60 * 1000L
    }

    init {
        // Load recipe from navigation argument if provided
        val recipeId = savedStateHandle.get<Long>("recipeId")
        if (recipeId != null && recipeId > 0) {
            loadRecipe(recipeId)
        }
    }

    /**
     * Loads a recipe by ID from the repository and initializes display state.
     */
    fun loadRecipe(recipeId: Long) {
        viewModelScope.launch {
            val loadedRecipe = recipeRepository.getById(recipeId)
            if (loadedRecipe != null) {
                _recipe.value = loadedRecipe
                _currentPortions.value = loadedRecipe.servings
                _scaledIngredients.value = loadedRecipe.ingredients
                _notes.value = loadedRecipe.notes
                _error.value = null
            } else {
                _error.value = "Recipe not found"
            }
        }
    }

    /**
     * Sets the portion count and recalculates scaled ingredient amounts.
     * Valid range: 1-99. Invalid values produce a validation error.
     * (Requirements 10.2, 10.3, 10.5)
     */
    fun setPortions(count: Int) {
        val currentRecipe = _recipe.value ?: return

        val result = scalePortionsUseCase(
            ingredients = currentRecipe.ingredients,
            originalPortions = currentRecipe.servings,
            newPortions = count
        )

        result.onSuccess { scaledIngredients ->
            _currentPortions.value = count
            _scaledIngredients.value = scaledIngredients
            _error.value = null
        }.onFailure { exception ->
            _error.value = exception.message
        }
    }

    /**
     * Toggles the favorite status of the current recipe.
     * (Requirement 1.6)
     */
    fun toggleFavorite() {
        val currentRecipe = _recipe.value ?: return
        viewModelScope.launch {
            val newFavorite = !currentRecipe.isFavorite
            val result = toggleFavoriteUseCase(currentRecipe.id, newFavorite)
            result.onSuccess {
                _recipe.value = currentRecipe.copy(isFavorite = newFavorite)
            }.onFailure { exception ->
                _error.value = exception.message
            }
        }
    }

    /**
     * Records a cooking event for the current recipe.
     * Increments the cooked counter and updates the last cooked date.
     * (Requirements 15.1, 15.2, 15.3)
     */
    fun markCooked() {
        val currentRecipe = _recipe.value ?: return
        viewModelScope.launch {
            val result = markCookedUseCase(currentRecipe.id)
            result.onSuccess {
                // Reload recipe to get updated cooked count and timestamp
                val updatedRecipe = recipeRepository.getById(currentRecipe.id)
                if (updatedRecipe != null) {
                    _recipe.value = updatedRecipe
                }
            }.onFailure { exception ->
                _error.value = exception.message
            }
        }
    }

    /**
     * Adds a new note to the current recipe.
     * Validates content (non-blank, max 5000 chars, max 50 notes).
     * (Requirements 12.1, 12.4, 12.5, 12.6)
     */
    fun addNote(content: String) {
        val currentRecipe = _recipe.value ?: return
        viewModelScope.launch {
            val result = addNoteUseCase(currentRecipe.id, content)
            result.onSuccess {
                // Reload recipe to get updated notes list
                val updatedRecipe = recipeRepository.getById(currentRecipe.id)
                if (updatedRecipe != null) {
                    _recipe.value = updatedRecipe
                    _notes.value = updatedRecipe.notes
                }
            }.onFailure { exception ->
                _error.value = exception.message
            }
        }
    }

    /**
     * Edits an existing note's content.
     * Validates content (non-blank, max 5000 chars).
     * (Requirement 12.2)
     */
    fun editNote(noteId: Long, newContent: String) {
        val currentRecipe = _recipe.value ?: return
        viewModelScope.launch {
            val result = editNoteUseCase(noteId, newContent)
            result.onSuccess {
                // Reload recipe to get updated notes list
                val updatedRecipe = recipeRepository.getById(currentRecipe.id)
                if (updatedRecipe != null) {
                    _recipe.value = updatedRecipe
                    _notes.value = updatedRecipe.notes
                }
            }.onFailure { exception ->
                _error.value = exception.message
            }
        }
    }

    /**
     * Deletes a note from the current recipe.
     * (Requirement 12.5)
     */
    fun deleteNote(noteId: Long) {
        val currentRecipe = _recipe.value ?: return
        viewModelScope.launch {
            val result = deleteNoteUseCase(noteId)
            result.onSuccess {
                // Reload recipe to get updated notes list
                val updatedRecipe = recipeRepository.getById(currentRecipe.id)
                if (updatedRecipe != null) {
                    _recipe.value = updatedRecipe
                    _notes.value = updatedRecipe.notes
                }
            }.onFailure { exception ->
                _error.value = exception.message
            }
        }
    }

    /**
     * Activates or deactivates the screen wake lock state.
     * When activated, automatically deactivates after 2 hours (Requirement 9.3).
     */
    fun setWakeLock(active: Boolean) {
        _isWakeLockActive.value = active

        // Cancel any existing timeout job
        wakeLockTimeoutJob?.cancel()

        if (active) {
            // Schedule automatic deactivation after 2 hours
            wakeLockTimeoutJob = viewModelScope.launch {
                delay(WAKE_LOCK_MAX_DURATION_MS)
                _isWakeLockActive.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        wakeLockTimeoutJob?.cancel()
        // Ensure wake lock is released when ViewModel is cleared
        _isWakeLockActive.value = false
    }
}
