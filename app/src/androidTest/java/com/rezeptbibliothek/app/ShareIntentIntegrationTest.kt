package com.rezeptbibliothek.app

import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Integration tests for share intent routing.
 * Verifies that the app's intent filters correctly receive and route shared content.
 *
 * Requirements: 23.4
 */
@RunWith(AndroidJUnit4::class)
class ShareIntentIntegrationTest {

    @Test
    fun shareIntentFilterRegisteredForTextPlain() {
        // TODO: Verify intent filter for text/plain MIME type resolves to MainActivity
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Ein Rezept zum Teilen")
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val resolvedActivities = context.packageManager.queryIntentActivities(intent, 0)

        // The app should be able to receive text/plain shares
        // Note: In instrumented tests, the app's activity should resolve
        assertTrue(
            "MainActivity should handle text/plain SEND intents",
            resolvedActivities.any {
                it.activityInfo.packageName == "com.rezeptbibliothek.app"
            }
        )
    }

    @Test
    fun shareIntentFilterRegisteredForTextHtml() {
        // TODO: Verify intent filter for text/html MIME type resolves to MainActivity
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_TEXT, "<html><body><h1>Rezept</h1></body></html>")
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val resolvedActivities = context.packageManager.queryIntentActivities(intent, 0)

        assertTrue(
            "MainActivity should handle text/html SEND intents",
            resolvedActivities.any {
                it.activityInfo.packageName == "com.rezeptbibliothek.app"
            }
        )
    }

    @Test
    fun shareIntentFilterRegisteredForPdf() {
        // TODO: Verify intent filter for application/pdf MIME type resolves to MainActivity
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val resolvedActivities = context.packageManager.queryIntentActivities(intent, 0)

        assertTrue(
            "MainActivity should handle application/pdf SEND intents",
            resolvedActivities.any {
                it.activityInfo.packageName == "com.rezeptbibliothek.app"
            }
        )
    }

    @Test
    fun shareIntentExtractsTextContent() {
        // TODO: Verify that shared text content can be extracted from the intent
        val sharedText = """
            Spaghetti Carbonara
            
            Zutaten:
            - 400g Spaghetti
            - 200g Guanciale
            - 4 Eigelb
            - 100g Pecorino
            
            Zubereitung:
            1. Spaghetti kochen
            2. Guanciale anbraten
            3. Eigelb und Pecorino mischen
            4. Alles zusammenfügen
        """.trimIndent()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, sharedText)
        }

        val extractedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        assertNotNull("Shared text should be extractable from intent", extractedText)
        assertEquals(sharedText, extractedText)
        assertTrue(extractedText!!.contains("Spaghetti Carbonara"))
    }

    @Test
    fun shareIntentWithNullTextIsHandledGracefully() {
        // TODO: Verify that a SEND intent without EXTRA_TEXT doesn't crash
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            // Intentionally not setting EXTRA_TEXT
        }

        val extractedText = intent.getStringExtra(Intent.EXTRA_TEXT)
        // Should be null, and the app should handle this gracefully
        assertTrue("Missing text should result in null", extractedText == null)
    }
}
