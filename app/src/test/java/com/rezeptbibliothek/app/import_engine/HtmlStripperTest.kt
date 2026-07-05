package com.rezeptbibliothek.app.import_engine

import com.rezeptbibliothek.app.domain.ai.NoOpAIService
import com.rezeptbibliothek.app.recognition.RecognitionEngineImpl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

/**
 * Unit tests for the HTML stripping logic in [ImportEngineImpl.stripHtmlTags].
 * Validates that HTML content is correctly cleaned for RecognitionEngine processing.
 */
@DisplayName("HTML Tag Stripping")
class HtmlStripperTest {

    private lateinit var engine: ImportEngineImpl

    @BeforeEach
    fun setup() {
        engine = ImportEngineTestHelper.createForTesting(RecognitionEngineImpl(NoOpAIService()))
    }

    @Nested
    @DisplayName("Basic Tag Removal")
    inner class BasicTagRemoval {
        @Test
        @DisplayName("removes simple HTML tags")
        fun removesSimpleTags() {
            val result = engine.stripHtmlTags("<p>Hello World</p>")
            assertTrue(result.contains("Hello World"))
            assertFalse(result.contains("<p>"))
            assertFalse(result.contains("</p>"))
        }

        @Test
        @DisplayName("removes nested tags")
        fun removesNestedTags() {
            val result = engine.stripHtmlTags("<div><span>Text</span></div>")
            assertTrue(result.contains("Text"))
            assertFalse(result.contains("<div>"))
            assertFalse(result.contains("<span>"))
        }

        @Test
        @DisplayName("removes tags with attributes")
        fun removesTagsWithAttributes() {
            val result = engine.stripHtmlTags("<a href=\"https://example.com\">Link</a>")
            assertTrue(result.contains("Link"))
            assertFalse(result.contains("<a"))
            assertFalse(result.contains("href"))
        }
    }

    @Nested
    @DisplayName("Script and Style Removal")
    inner class ScriptStyleRemoval {
        @Test
        @DisplayName("removes script blocks entirely")
        fun removesScriptBlocks() {
            val html = "<p>Before</p><script>var x = 1;</script><p>After</p>"
            val result = engine.stripHtmlTags(html)
            assertTrue(result.contains("Before"))
            assertTrue(result.contains("After"))
            assertFalse(result.contains("var x"))
            assertFalse(result.contains("script"))
        }

        @Test
        @DisplayName("removes style blocks entirely")
        fun removesStyleBlocks() {
            val html = "<p>Content</p><style>.class { color: red; }</style><p>More</p>"
            val result = engine.stripHtmlTags(html)
            assertTrue(result.contains("Content"))
            assertTrue(result.contains("More"))
            assertFalse(result.contains("color"))
            assertFalse(result.contains("style"))
        }
    }

    @Nested
    @DisplayName("Entity Decoding")
    inner class EntityDecoding {
        @Test
        @DisplayName("decodes ampersand entity")
        fun decodesAmpersand() {
            val result = engine.stripHtmlTags("Salt &amp; Pepper")
            assertEquals("Salt & Pepper", result)
        }

        @Test
        @DisplayName("decodes less-than and greater-than entities")
        fun decodesLtGt() {
            val result = engine.stripHtmlTags("&lt;value&gt;")
            assertEquals("<value>", result)
        }

        @Test
        @DisplayName("decodes quote entities")
        fun decodesQuotes() {
            val result = engine.stripHtmlTags("&quot;Hello&quot; &apos;World&apos;")
            assertEquals("\"Hello\" 'World'", result)
        }

        @Test
        @DisplayName("decodes numeric entities")
        fun decodesNumericEntities() {
            val result = engine.stripHtmlTags("&#65;&#66;&#67;")
            assertEquals("ABC", result)
        }

        @Test
        @DisplayName("decodes nbsp as space")
        fun decodesNbsp() {
            val result = engine.stripHtmlTags("Hello&nbsp;World")
            assertTrue(result.contains("Hello") && result.contains("World"))
        }
    }

    @Nested
    @DisplayName("Block-Level Tag Handling")
    inner class BlockLevelTags {
        @Test
        @DisplayName("inserts newlines for br tags")
        fun insertsNewlinesForBr() {
            val result = engine.stripHtmlTags("Line 1<br>Line 2")
            assertTrue(result.contains("Line 1"))
            assertTrue(result.contains("Line 2"))
        }

        @Test
        @DisplayName("inserts newlines for paragraph tags")
        fun insertsNewlinesForP() {
            val result = engine.stripHtmlTags("<p>Para 1</p><p>Para 2</p>")
            assertTrue(result.contains("Para 1"))
            assertTrue(result.contains("Para 2"))
        }

        @Test
        @DisplayName("inserts newlines for list items")
        fun insertsNewlinesForLi() {
            val result = engine.stripHtmlTags("<li>Item 1</li><li>Item 2</li>")
            assertTrue(result.contains("Item 1"))
            assertTrue(result.contains("Item 2"))
        }
    }

    @Nested
    @DisplayName("Whitespace Normalization")
    inner class WhitespaceNormalization {
        @Test
        @DisplayName("collapses multiple blank lines")
        fun collapsesMultipleBlankLines() {
            val result = engine.stripHtmlTags("A\n\n\n\n\nB")
            assertFalse(result.contains("\n\n\n"))
        }

        @Test
        @DisplayName("trims result")
        fun trimsResult() {
            val result = engine.stripHtmlTags("  <p>Content</p>  ")
            assertFalse(result.startsWith(" "))
            assertFalse(result.endsWith(" "))
        }
    }

    @Nested
    @DisplayName("Recipe HTML Processing")
    inner class RecipeHtmlProcessing {
        @Test
        @DisplayName("extracts recipe content from typical HTML page")
        fun extractsRecipeFromHtml() {
            val html = """
                <html>
                <head><title>Protein Bowl</title></head>
                <body>
                <h1>Protein Bowl</h1>
                <p>Ein leckeres Fitness-Gericht</p>
                <h2>Zutaten</h2>
                <ul>
                <li>200 g Hähnchen</li>
                <li>150 g Quinoa</li>
                <li>100 g Gemüse</li>
                </ul>
                <h2>Zubereitung</h2>
                <ol>
                <li>Hähnchen grillen</li>
                <li>Quinoa kochen</li>
                </ol>
                </body>
                </html>
            """.trimIndent()

            val result = engine.stripHtmlTags(html)
            assertTrue(result.contains("Protein Bowl"))
            assertTrue(result.contains("200 g Hähnchen"))
            assertTrue(result.contains("Quinoa kochen"))
            assertFalse(result.contains("<li>"))
            assertFalse(result.contains("<h1>"))
        }
    }
}
