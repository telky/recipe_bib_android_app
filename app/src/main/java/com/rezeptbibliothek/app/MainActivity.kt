package com.rezeptbibliothek.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.rezeptbibliothek.app.ui.navigation.RezeptbibliothekNavHost
import com.rezeptbibliothek.app.ui.theme.RezeptbibliothekTheme
import com.rezeptbibliothek.app.viewmodel.ImportViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val importViewModel: ImportViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle share intent on initial launch
        handleShareIntent(intent)

        setContent {
            RezeptbibliothekTheme {
                RezeptbibliothekNavHost(modifier = Modifier.fillMaxSize())
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Handle share intent when the activity is already running
        handleShareIntent(intent)
    }

    /**
     * Checks if the incoming intent is a SEND action and routes
     * shared content to the ImportViewModel for processing.
     *
     * Supports MIME types: text/plain, text/html, application/pdf
     *
     * Requirements: 2.5, 2.6
     */
    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action != Intent.ACTION_SEND) return

        val mimeType = intent.type ?: return

        when {
            mimeType == "application/pdf" -> {
                // For PDF shares, extract the content URI and import via PDF engine
                val pdfUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
                }
                if (pdfUri != null) {
                    importViewModel.importFromPdf(pdfUri)
                }
            }
            mimeType.startsWith("text/") -> {
                // For text/plain and text/html, delegate to share intent import
                importViewModel.importFromShareIntent(intent)
            }
        }
    }
}
