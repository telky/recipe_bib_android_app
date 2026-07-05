package com.rezeptbibliothek.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rezeptbibliothek.app.domain.ShoppingListManager
import com.rezeptbibliothek.app.domain.ShoppingListTransfer
import com.rezeptbibliothek.app.domain.model.ShoppingItem
import com.rezeptbibliothek.app.domain.model.TransferItem
import com.rezeptbibliothek.app.domain.model.TransferResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Represents the state of a shopping list transfer operation.
 */
sealed class TransferState {
    data object Idle : TransferState()
    data object Loading : TransferState()
    data object Success : TransferState()
    data class Error(val message: String) : TransferState()
}

/**
 * ViewModel for the shopping list screen.
 *
 * Exposes the shopping list state ordered by purchase status (unpurchased first),
 * handles adding ingredients from recipes, removing items, toggling purchased state,
 * clearing the list, and transferring items to Bring! or a fallback share mechanism.
 */
@HiltViewModel
class ShoppingListViewModel @Inject constructor(
    private val shoppingListManager: ShoppingListManager,
    private val shoppingListTransfer: ShoppingListTransfer
) : ViewModel() {

    private val _items = MutableStateFlow<List<ShoppingItem>>(emptyList())
    val items: StateFlow<List<ShoppingItem>> = _items.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _transferState = MutableStateFlow<TransferState>(TransferState.Idle)
    val transferState: StateFlow<TransferState> = _transferState.asStateFlow()

    init {
        observeShoppingList()
    }

    /**
     * Observes the shopping list from the manager and applies purchased ordering:
     * unpurchased items first, then purchased items.
     */
    private fun observeShoppingList() {
        shoppingListManager.observeShoppingList()
            .onEach { list ->
                _items.value = list.sortedBy { it.isPurchased }
            }
            .launchIn(viewModelScope)
    }

    /**
     * Adds all ingredients from the given recipe to the shopping list,
     * scaled to the specified portion count.
     */
    fun addFromRecipe(recipeId: Long, portionCount: Int) {
        viewModelScope.launch {
            try {
                shoppingListManager.addRecipeIngredients(recipeId, portionCount)
                _error.value = null
            } catch (e: Exception) {
                _error.value = "Zutaten konnten nicht hinzugefügt werden."
            }
        }
    }

    /**
     * Removes a single item from the shopping list.
     */
    fun removeItem(itemId: Long) {
        viewModelScope.launch {
            try {
                shoppingListManager.removeItem(itemId)
                _error.value = null
            } catch (e: Exception) {
                _error.value = "Eintrag konnte nicht entfernt werden."
            }
        }
    }

    /**
     * Toggles the purchased status of a shopping list item.
     */
    fun togglePurchased(itemId: Long, isPurchased: Boolean) {
        viewModelScope.launch {
            try {
                shoppingListManager.markPurchased(itemId, isPurchased)
                _error.value = null
            } catch (e: Exception) {
                _error.value = "Status konnte nicht aktualisiert werden."
            }
        }
    }

    /**
     * Clears all items from the shopping list.
     */
    fun clearAll() {
        viewModelScope.launch {
            try {
                shoppingListManager.clearList()
                _error.value = null
            } catch (e: Exception) {
                _error.value = "Einkaufsliste konnte nicht geleert werden."
            }
        }
    }

    /**
     * Transfers selected items to Bring! or uses the share fallback if unavailable.
     * Updates [transferState] to reflect the operation lifecycle.
     */
    fun transferToBring(selectedItems: List<TransferItem>) {
        viewModelScope.launch {
            _transferState.value = TransferState.Loading
            try {
                val result = shoppingListTransfer.transfer(selectedItems)
                _transferState.value = when (result) {
                    is TransferResult.Success -> TransferState.Success
                    is TransferResult.Unavailable -> TransferState.Error(
                        "Bring! ist nicht installiert. Bitte verwende die Teilen-Funktion."
                    )
                    is TransferResult.Error -> TransferState.Error(
                        result.message
                    )
                }
                _error.value = null
            } catch (e: Exception) {
                _transferState.value = TransferState.Error(
                    "Übertragung fehlgeschlagen. Bitte erneut versuchen."
                )
            }
        }
    }

    /**
     * Resets the transfer state back to idle. Call this after the UI has
     * handled the success or error state.
     */
    fun resetTransferState() {
        _transferState.value = TransferState.Idle
    }

    /**
     * Dismisses the current error message.
     */
    fun dismissError() {
        _error.value = null
    }
}
