package com.rezeptbibliothek.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * A Snackbar host composable for displaying error messages with Material3 error styling.
 * Provides consistent error presentation across the app.
 *
 * @param snackbarHostState The state object controlling the snackbar display
 * @param modifier Optional modifier
 */
@Composable
fun ErrorSnackbarHost(
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = modifier,
        snackbar = { snackbarData ->
            ErrorSnackbar(snackbarData = snackbarData)
        }
    )
}

/**
 * A single error-styled Snackbar composable using Material3 error colors.
 *
 * @param snackbarData The data for the snackbar content and action
 */
@Composable
fun ErrorSnackbar(
    snackbarData: SnackbarData,
    modifier: Modifier = Modifier
) {
    Snackbar(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        actionContentColor = MaterialTheme.colorScheme.error,
        action = snackbarData.visuals.actionLabel?.let { actionLabel ->
            {
                TextButton(onClick = { snackbarData.performAction() }) {
                    Text(
                        text = actionLabel,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissAction = if (snackbarData.visuals.withDismissAction) {
            {
                TextButton(onClick = { snackbarData.dismiss() }) {
                    Text(
                        text = "Schließen",
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        } else null
    ) {
        Text(
            text = snackbarData.visuals.message,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
