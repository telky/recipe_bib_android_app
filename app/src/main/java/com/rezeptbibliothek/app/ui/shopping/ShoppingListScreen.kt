package com.rezeptbibliothek.app.ui.shopping

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.rezeptbibliothek.app.domain.model.ShoppingItem
import com.rezeptbibliothek.app.domain.model.TransferItem
import com.rezeptbibliothek.app.ui.components.EmptyState
import com.rezeptbibliothek.app.ui.components.ErrorSnackbarHost
import com.rezeptbibliothek.app.viewmodel.ShoppingListViewModel
import com.rezeptbibliothek.app.viewmodel.TransferState

/**
 * Shopping list screen composable.
 *
 * Displays items ordered with unpurchased first, then purchased items (with strikethrough).
 * Provides controls for marking items purchased, removing items, clearing the list,
 * and transferring items to Bring! or the Android share fallback.
 *
 * @param viewModel The ShoppingListViewModel (injected via Hilt)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingListScreen(
    viewModel: ShoppingListViewModel = hiltViewModel()
) {
    val items by viewModel.items.collectAsState()
    val error by viewModel.error.collectAsState()
    val transferState by viewModel.transferState.collectAsState()

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    // Handle error display via snackbar
    LaunchedEffect(error) {
        error?.let { message ->
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
            viewModel.dismissError()
        }
    }

    // Handle transfer state feedback
    LaunchedEffect(transferState) {
        when (transferState) {
            is TransferState.Success -> {
                snackbarHostState.showSnackbar(
                    message = "Erfolgreich gesendet",
                    duration = SnackbarDuration.Short
                )
                viewModel.resetTransferState()
            }
            is TransferState.Error -> {
                snackbarHostState.showSnackbar(
                    message = (transferState as TransferState.Error).message,
                    duration = SnackbarDuration.Long
                )
                viewModel.resetTransferState()
            }
            else -> { /* No-op for Idle and Loading */ }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(text = "Einkaufsliste")
                },
                actions = {
                    IconButton(onClick = { showOverflowMenu = true }) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Mehr Optionen"
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Alles löschen") },
                            onClick = {
                                viewModel.clearAll()
                                showOverflowMenu = false
                            }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (items.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showTransferDialog = true },
                    icon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null
                        )
                    },
                    text = { Text("An Bring! senden") }
                )
            }
        },
        snackbarHost = {
            ErrorSnackbarHost(snackbarHostState = snackbarHostState)
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (items.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.ShoppingCart,
                    title = "Einkaufsliste ist leer",
                    subtitle = "Füge Zutaten aus einem Rezept hinzu."
                )
            } else {
                ShoppingItemList(
                    items = items,
                    onTogglePurchased = { itemId, purchased ->
                        viewModel.togglePurchased(itemId, purchased)
                    },
                    onDeleteItem = { itemId ->
                        viewModel.removeItem(itemId)
                    }
                )
            }

            // Loading overlay for transfer
            if (transferState is TransferState.Loading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }

    // Transfer dialog
    if (showTransferDialog) {
        TransferItemSelectionDialog(
            items = items,
            onDismiss = { showTransferDialog = false },
            onConfirm = { selectedItems ->
                showTransferDialog = false
                viewModel.transferToBring(selectedItems)
            }
        )
    }
}

/**
 * LazyColumn displaying the shopping list items.
 * Items are rendered with swipe-to-delete support.
 */
@Composable
private fun ShoppingItemList(
    items: List<ShoppingItem>,
    onTogglePurchased: (Long, Boolean) -> Unit,
    onDeleteItem: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize()
    ) {
        items(items, key = { it.id }) { item ->
            ShoppingItemRow(
                item = item,
                onTogglePurchased = { purchased ->
                    onTogglePurchased(item.id, purchased)
                },
                onDelete = { onDeleteItem(item.id) }
            )
            HorizontalDivider()
        }
    }
}

/**
 * A single shopping list item row with checkbox, name, amount/unit, and delete button.
 * Purchased items are displayed with strikethrough text decoration.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShoppingItemRow(
    item: ShoppingItem,
    onTogglePurchased: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val color by animateColorAsState(
                targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    Color.Transparent
                },
                label = "swipe_bg_color"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Löschen",
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        },
        enableDismissFromStartToEnd = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isPurchased,
                onCheckedChange = { checked -> onTogglePurchased(checked) }
            )

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = item.ingredientName,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (item.isPurchased) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (item.isPurchased) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val amountText = formatAmount(item.amount, item.unit)
                if (amountText.isNotEmpty()) {
                    Text(
                        text = amountText,
                        style = MaterialTheme.typography.bodySmall,
                        textDecoration = if (item.isPurchased) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (item.isPurchased) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Eintrag löschen",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Dialog for selecting items to transfer to Bring! or the Android share fallback.
 * Shows checkboxes for each shopping list item with a "Senden" (send) confirmation button.
 */
@Composable
private fun TransferItemSelectionDialog(
    items: List<ShoppingItem>,
    onDismiss: () -> Unit,
    onConfirm: (List<TransferItem>) -> Unit
) {
    val selectedItems = remember {
        mutableStateMapOf<Long, Boolean>().apply {
            // Pre-select all unpurchased items
            items.filter { !it.isPurchased }.forEach { put(it.id, true) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Zutaten auswählen")
        },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = selectedItems[item.id] == true,
                            onCheckedChange = { checked ->
                                selectedItems[item.id] = checked
                            }
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.ingredientName,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            val amountText = formatAmount(item.amount, item.unit)
                            if (amountText.isNotEmpty()) {
                                Text(
                                    text = amountText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = items
                        .filter { selectedItems[it.id] == true }
                        .map { TransferItem(name = it.ingredientName, amount = it.amount, unit = it.unit) }
                    onConfirm(selected)
                },
                enabled = selectedItems.values.any { it }
            ) {
                Text("Senden")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

/**
 * Formats amount and unit into a display string.
 * Returns empty string if amount is zero and unit is null.
 */
private fun formatAmount(amount: Double, unit: String?): String {
    if (amount == 0.0 && unit == null) return ""

    val amountStr = if (amount == amount.toLong().toDouble()) {
        amount.toLong().toString()
    } else {
        String.format("%.2g", amount)
    }

    return if (unit != null) {
        "$amountStr $unit"
    } else {
        amountStr
    }
}
