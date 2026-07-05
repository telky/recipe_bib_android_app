package com.rezeptbibliothek.app.import_engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.rezeptbibliothek.app.domain.ImportEngine
import com.rezeptbibliothek.app.domain.RecognitionEngine
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.ImportResult
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Note
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecognitionResult
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementation of [ImportEngine] supporting import from text, JSON, Markdown,
 * clipboard, share intents, URL, and PDF sources.
 *
 * JSON import uses kotlinx.serialization with manual schema validation.
 * Markdown import parses the German-format structure (headings, bullets, ordered lists).
 * File size limit: 20 MB for all file-based imports.
 */
@Singleton
class ImportEngineImpl @Inject constructor(
    private val recognitionEngine: RecognitionEngine,
    @ApplicationContext private val context: Context?
) : ImportEngine {

    companion object {
        const val MAX_FILE_SIZE_BYTES: Long = 20L * 1024 * 1024 // 20 MB
        const val MAX_SIZE_BYTES: Long = MAX_FILE_SIZE_BYTES
        const val MAX_RESPONSE_SIZE_BYTES: Long = 5L * 1024 * 1024 // 5 MB max for URL responses
        const val TIMEOUT_MS = 30_000
        private const val PDF_READ_BUFFER_SIZE = 64 * 1024 // 64 KB chunks for PDF streaming
        const val ERROR_INVALID_URL = "Ungültige URL: Bitte geben Sie eine gültige HTTP(S)-URL ein."
        const val ERROR_TIMEOUT = "Zeitüberschreitung: Die URL konnte nicht innerhalb von 30 Sekunden erreicht werden."
        const val ERROR_CONNECTION_FAILED = "Verbindungsfehler: Die URL konnte nicht erreicht werden."
        const val ERROR_INSUFFICIENT_DATA = "Unzureichende Daten: Es konnte kein Titel und mindestens Zutaten oder Zubereitungsschritte erkannt werden."
        private const val ERROR_EMPTY_CONTENT = "Kein Text zum Importieren vorhanden."
        private const val ERROR_FILE_TOO_LARGE = "Die Datei überschreitet die maximale Größe von 20 MB."
        private const val ERROR_INVALID_JSON = "Ungültiges JSON: "
        private const val ERROR_SCHEMA_VALIDATION = "Schema-Validierung fehlgeschlagen: "
        private const val ERROR_MISSING_TITLE = "Import fehlgeschlagen: Ein Titel ist erforderlich."
        private const val ERROR_MISSING_CONTENT = "Import fehlgeschlagen: Mindestens Zutaten oder Zubereitungsschritte sind erforderlich."
        private const val ERROR_PDF_READ_FAILED = "PDF konnte nicht gelesen werden."
        private const val ERROR_PDF_EMPTY = "PDF enthält keinen extrahierbaren Text."
    }

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    // region ImportEngine interface methods

    override suspend fun importFromText(content: String): ImportResult {
        if (content.isBlank()) {
            return ImportResult.Error(ERROR_EMPTY_CONTENT)
        }
        val recognitionResult = recognitionEngine.recognize(content)
        return validateAndBuildRecipe(recognitionResult)
    }

    override suspend fun importFromUrl(url: String): ImportResult {
        // 1. Validate URL format
        val parsedUrl = try {
            java.net.URL(url)
        } catch (e: java.net.MalformedURLException) {
            return ImportResult.Error(ERROR_INVALID_URL)
        }

        if (parsedUrl.protocol != "http" && parsedUrl.protocol != "https") {
            return ImportResult.Error(ERROR_INVALID_URL)
        }

        // 2. Reject private/internal network addresses (SSRF protection)
        if (isPrivateOrReservedHost(parsedUrl.host)) {
            return ImportResult.Error(ERROR_INVALID_URL)
        }

        // 3. Fetch content with 30-second timeout
        val responseBody: String = try {
            fetchUrlContent(parsedUrl)
        } catch (e: java.net.SocketTimeoutException) {
            return ImportResult.Error(ERROR_TIMEOUT)
        } catch (e: java.io.IOException) {
            return ImportResult.Error(ERROR_CONNECTION_FAILED)
        }

        // 3. Invoke RecognitionEngine on extracted text
        val result = recognitionEngine.recognize(responseBody)

        // 4. Validate and build recipe with URL as source
        return validateAndBuildRecipe(result, source = url)
    }

    /**
     * Fetches content from the given URL using [java.net.HttpURLConnection] with
     * a 30-second connect and read timeout. Limits response to [MAX_RESPONSE_SIZE_BYTES]
     * to prevent OOM. Strips HTML tags from the response to produce plain text
     * for the RecognitionEngine.
     */
    private suspend fun fetchUrlContent(url: java.net.URL): String =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val connection = url.openConnection() as java.net.HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.requestMethod = "GET"
                connection.setRequestProperty("User-Agent", "MeineRezeptbibliothek/1.0")
                connection.setRequestProperty("Accept", "text/html, text/plain, */*")
                connection.instanceFollowRedirects = true

                val responseCode = connection.responseCode
                if (responseCode !in 200..299) {
                    throw java.io.IOException("HTTP $responseCode")
                }

                // Check Content-Length if available; reject oversized responses early
                val contentLength = connection.contentLengthLong
                if (contentLength > MAX_RESPONSE_SIZE_BYTES) {
                    throw java.io.IOException("Response too large: $contentLength bytes")
                }

                // Read with size limit to prevent OOM on unknown-length responses
                val rawContent = connection.inputStream.bufferedReader().use { reader ->
                    val buffer = StringBuilder()
                    val charBuf = CharArray(8192)
                    var totalRead = 0L
                    var read: Int
                    while (reader.read(charBuf).also { read = it } != -1) {
                        totalRead += read
                        if (totalRead > MAX_RESPONSE_SIZE_BYTES) {
                            throw java.io.IOException("Response too large (exceeded ${MAX_RESPONSE_SIZE_BYTES / 1024 / 1024} MB)")
                        }
                        buffer.append(charBuf, 0, read)
                    }
                    buffer.toString()
                }

                // Strip HTML tags to extract text content
                stripHtmlTags(rawContent)
            } finally {
                connection.disconnect()
            }
        }

    /**
     * Checks whether the given hostname points to a private, loopback, or reserved
     * network address. Used to prevent SSRF attacks via URL import.
     */
    private fun isPrivateOrReservedHost(host: String): Boolean {
        val lowerHost = host.lowercase()

        // Block localhost variants
        if (lowerHost == "localhost" || lowerHost == "127.0.0.1" || lowerHost == "::1" || lowerHost == "[::1]") {
            return true
        }

        // Block common metadata endpoints
        if (lowerHost == "169.254.169.254" || lowerHost == "metadata.google.internal") {
            return true
        }

        // Block private IPv4 ranges
        try {
            val address = java.net.InetAddress.getByName(host)
            if (address.isLoopbackAddress || address.isLinkLocalAddress ||
                address.isSiteLocalAddress || address.isAnyLocalAddress
            ) {
                return true
            }

            // Additional check for IPv4 private ranges
            val bytes = address.address
            if (bytes.size == 4) {
                val first = bytes[0].toInt() and 0xFF
                val second = bytes[1].toInt() and 0xFF
                when {
                    first == 10 -> return true                           // 10.0.0.0/8
                    first == 172 && second in 16..31 -> return true      // 172.16.0.0/12
                    first == 192 && second == 168 -> return true         // 192.168.0.0/16
                    first == 0 -> return true                            // 0.0.0.0/8
                }
            }
        } catch (_: Exception) {
            // If resolution fails, allow the request to proceed (will fail at connection)
        }

        return false
    }

    /**
     * Removes HTML tags from content, normalizes whitespace, and decodes
     * common HTML entities to produce clean text for recognition.
     */
    internal fun stripHtmlTags(html: String): String {
        // Remove script and style blocks entirely
        var text = html.replace(Regex("<script[^>]*>.*?</script>", RegexOption.DOT_MATCHES_ALL), " ")
        text = text.replace(Regex("<style[^>]*>.*?</style>", RegexOption.DOT_MATCHES_ALL), " ")

        // Replace block-level tags with newlines
        text = text.replace(Regex("<(?:br|p|div|h[1-6]|li|tr)[^>]*>", RegexOption.IGNORE_CASE), "\n")

        // Remove remaining tags
        text = text.replace(Regex("<[^>]+>"), "")

        // Decode common HTML entities
        text = text.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("&#(\\d+);")) { matchResult ->
                val code = matchResult.groupValues[1].toIntOrNull()
                if (code != null) code.toChar().toString() else matchResult.value
            }

        // Normalize whitespace: collapse multiple blank lines to single
        text = text.replace(Regex("""[ \t]+"""), " ")
        text = text.replace(Regex("""\n{3,}"""), "\n\n")

        return text.trim()
    }

    override suspend fun importFromPdf(uri: Uri): ImportResult {
        // 1. Check file size
        val fileSize = getFileSize(uri)
        if (fileSize > MAX_FILE_SIZE_BYTES) {
            return ImportResult.Error(ERROR_FILE_TOO_LARGE)
        }

        // 2. Extract text from PDF
        val extractedText: String = try {
            extractTextFromPdf(uri)
        } catch (e: SecurityException) {
            return ImportResult.Error(ERROR_PDF_READ_FAILED)
        } catch (e: java.io.IOException) {
            return ImportResult.Error(ERROR_PDF_READ_FAILED)
        } catch (e: Exception) {
            return ImportResult.Error(ERROR_PDF_READ_FAILED)
        }

        if (extractedText.isBlank()) {
            return ImportResult.Error(ERROR_PDF_EMPTY)
        }

        // 3. Invoke RecognitionEngine on extracted text
        val result = recognitionEngine.recognize(extractedText)

        // 4. Validate and build recipe with URI as source
        return validateAndBuildRecipe(result, source = uri.toString())
    }

    /**
     * Gets the file size for the given content URI.
     * Returns 0 if the size cannot be determined.
     */
    private fun getFileSize(uri: Uri): Long {
        return try {
            context?.contentResolver?.openFileDescriptor(uri, "r")?.use { fd ->
                fd.statSize
            } ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    /**
     * Extracts text content from a PDF file using Android's [android.graphics.pdf.PdfRenderer]
     * combined with raw PDF stream text extraction.
     *
     * First attempts to extract text from the raw PDF byte stream by parsing
     * BT/ET text blocks and Tj/TJ operators. If that yields no text,
     * returns empty (image-only PDFs cannot be OCR'd without external services).
     */
    private suspend fun extractTextFromPdf(uri: Uri): String =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            // Primary approach: extract text from PDF byte stream
            val rawText = extractTextFromPdfBytes(uri)
            if (rawText.isNotBlank()) {
                return@withContext rawText
            }

            // Fallback: try to use PdfRenderer to at least validate it's a PDF
            // PdfRenderer cannot extract text directly, but confirms the file is readable
            try {
                val pfd = context?.contentResolver?.openFileDescriptor(uri, "r")
                    ?: throw java.io.IOException("Cannot open PDF file")
                val renderer = android.graphics.pdf.PdfRenderer(pfd)
                val pageCount = renderer.pageCount
                renderer.close()
                pfd.close()

                // If we get here, it's a valid PDF but with no extractable text
                ""
            } catch (e: Exception) {
                throw java.io.IOException("Cannot read PDF: ${e.message}")
            }
        }

    /**
     * Extracts text from PDF content by parsing text objects from the PDF stream.
     * Uses chunked reading with a bounded buffer to avoid loading the entire file
     * into memory at once. Processes text blocks (BT/ET) as they're found in each chunk.
     *
     * Memory usage is bounded to approximately [PDF_READ_BUFFER_SIZE] * 2 at any time.
     */
    private fun extractTextFromPdfBytes(uri: Uri): String {
        return try {
            val inputStream = context?.contentResolver?.openInputStream(uri)
                ?: return ""

            val textBuilder = StringBuilder()
            val textStringPattern = Regex("""\((.*?)\)\s*Tj""")
            val textArrayPattern = Regex("""\[(.*?)\]\s*TJ""", RegexOption.DOT_MATCHES_ALL)

            inputStream.use { stream ->
                val buffer = ByteArray(PDF_READ_BUFFER_SIZE)
                // Carry-over buffer for text blocks that span chunk boundaries
                val carryOver = StringBuilder()
                var bytesRead: Int
                var totalBytesRead = 0L
                var inTextBlock = false

                while (stream.read(buffer).also { bytesRead = it } != -1) {
                    totalBytesRead += bytesRead
                    // Safety: abort if we've read beyond expected file size
                    if (totalBytesRead > MAX_FILE_SIZE_BYTES) break

                    val chunk = String(buffer, 0, bytesRead, Charsets.ISO_8859_1)
                    carryOver.append(chunk)

                    // Process all complete BT...ET blocks in the accumulated buffer
                    val content = carryOver.toString()
                    var searchFrom = 0

                    while (true) {
                        val btIndex = content.indexOf("BT", searchFrom)
                        if (btIndex == -1) break

                        val etIndex = content.indexOf("ET", btIndex + 2)
                        if (etIndex == -1) {
                            // Incomplete block — keep from btIndex onward for next iteration
                            break
                        }

                        val blockContent = content.substring(btIndex + 2, etIndex)

                        // Extract Tj (show text) operators
                        for (textMatch in textStringPattern.findAll(blockContent)) {
                            textBuilder.append(decodePdfText(textMatch.groupValues[1]))
                        }

                        // Extract TJ (show text with positioning) operators
                        for (arrayMatch in textArrayPattern.findAll(blockContent)) {
                            val arrayContent = arrayMatch.groupValues[1]
                            val stringPattern = Regex("""\((.*?)\)""")
                            for (stringMatch in stringPattern.findAll(arrayContent)) {
                                textBuilder.append(decodePdfText(stringMatch.groupValues[1]))
                            }
                        }

                        textBuilder.append("\n")
                        searchFrom = etIndex + 2
                    }

                    // Keep only unprocessed tail in carry-over to limit memory
                    val lastBtIndex = content.lastIndexOf("BT", content.length - 1)
                    if (lastBtIndex > 0 && content.indexOf("ET", lastBtIndex) == -1) {
                        // There's an incomplete BT block at the end
                        carryOver.clear()
                        carryOver.append(content.substring(lastBtIndex))
                    } else {
                        carryOver.clear()
                    }

                    // Limit extracted text size to prevent OOM in the builder
                    if (textBuilder.length > MAX_FILE_SIZE_BYTES / 2) break
                }
            }

            val extracted = textBuilder.toString().trim()
            extracted.replace(Regex("""\n{3,}"""), "\n\n")
        } catch (e: Exception) {
            ""
        }
    }

    /**
     * Decodes PDF text escape sequences (octal codes and standard escapes).
     */
    private fun decodePdfText(encoded: String): String {
        val builder = StringBuilder()
        var i = 0
        while (i < encoded.length) {
            if (encoded[i] == '\\' && i + 1 < encoded.length) {
                when (encoded[i + 1]) {
                    'n' -> { builder.append('\n'); i += 2 }
                    'r' -> { builder.append('\r'); i += 2 }
                    't' -> { builder.append('\t'); i += 2 }
                    '(' -> { builder.append('('); i += 2 }
                    ')' -> { builder.append(')'); i += 2 }
                    '\\' -> { builder.append('\\'); i += 2 }
                    in '0'..'7' -> {
                        // Octal escape
                        val octalEnd = minOf(i + 4, encoded.length)
                        var octalStr = ""
                        var j = i + 1
                        while (j < octalEnd && encoded[j] in '0'..'7') {
                            octalStr += encoded[j]
                            j++
                        }
                        val charCode = octalStr.toIntOrNull(8) ?: 0
                        builder.append(charCode.toChar())
                        i = j
                    }
                    else -> { builder.append(encoded[i + 1]); i += 2 }
                }
            } else {
                builder.append(encoded[i])
                i++
            }
        }
        return builder.toString()
    }

    override suspend fun importFromClipboard(): ImportResult {
        val clipboard = context?.getSystemService(Context.CLIPBOARD_SERVICE)
            as? android.content.ClipboardManager
            ?: return ImportResult.Error("Keine Daten in der Zwischenablage.")

        val clip = clipboard.primaryClip
        if (clip == null || clip.itemCount == 0) {
            return ImportResult.Error("Keine Daten in der Zwischenablage.")
        }

        val text = clip.getItemAt(0).coerceToText(context ?: return ImportResult.Error("Keine Daten in der Zwischenablage."))?.toString()
        if (text.isNullOrBlank()) {
            return ImportResult.Error("Keine Daten in der Zwischenablage.")
        }

        return importFromText(text)
    }

    override suspend fun importFromShareIntent(intent: Intent): ImportResult {
        val text = extractTextFromShareIntent(intent)
        if (text.isNullOrBlank()) {
            return ImportResult.Error(ERROR_EMPTY_CONTENT)
        }
        return importFromText(text)
    }

    /**
     * Extracts text content from a share intent.
     * Checks EXTRA_TEXT first, then EXTRA_HTML_TEXT (stripping tags),
     * then EXTRA_SUBJECT as a last resort.
     */
    private fun extractTextFromShareIntent(intent: Intent): String? {
        // Try EXTRA_TEXT first (most common for text shares)
        val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)
        if (!extraText.isNullOrBlank()) {
            return extraText
        }

        // Try EXTRA_HTML_TEXT for HTML shares
        val htmlText = intent.getStringExtra(Intent.EXTRA_HTML_TEXT)
        if (!htmlText.isNullOrBlank()) {
            return stripHtmlTags(htmlText)
        }

        // Try EXTRA_SUBJECT as last resort (some apps put title here)
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        if (!subject.isNullOrBlank()) {
            return subject
        }

        return null
    }

    override suspend fun importFromJson(content: String): ImportResult {
        if (content.length.toLong() > MAX_FILE_SIZE_BYTES) {
            return ImportResult.Error(ERROR_FILE_TOO_LARGE)
        }
        if (content.isBlank()) {
            return ImportResult.Error(ERROR_EMPTY_CONTENT)
        }

        val jsonElement: JsonElement = try {
            json.parseToJsonElement(content)
        } catch (e: Exception) {
            return ImportResult.Error("$ERROR_INVALID_JSON${e.message}")
        }

        if (jsonElement !is JsonObject) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Erwartet wird ein JSON-Objekt.")
        }

        return parseJsonToRecipe(jsonElement)
    }

    override suspend fun importFromMarkdown(content: String): ImportResult {
        if (content.length.toLong() > MAX_FILE_SIZE_BYTES) {
            return ImportResult.Error(ERROR_FILE_TOO_LARGE)
        }
        if (content.isBlank()) {
            return ImportResult.Error(ERROR_EMPTY_CONTENT)
        }

        return parseMarkdownToRecipe(content)
    }

    // endregion

    // region Validation

    /**
     * Validates a recognition result and builds a Recipe if valid.
     * Accepts the full [RecognitionResult] sealed class — errors are propagated,
     * and Success results are validated for minimum content.
     * Public for testability.
     *
     * @param result the recognition result to validate
     * @param source optional source URL or URI to store in the recipe
     */
    fun validateAndBuildRecipe(
        result: RecognitionResult,
        source: String? = null
    ): ImportResult {
        return when (result) {
            is RecognitionResult.Error -> ImportResult.Error(result.message)
            is RecognitionResult.Success -> {
                val title = result.title?.trim()
                if (title.isNullOrBlank() || (result.ingredients.isEmpty() && result.steps.isEmpty())) {
                    return ImportResult.Error(ERROR_INSUFFICIENT_DATA)
                }

                val now = Instant.now()
                val recipe = Recipe(
                    id = 0,
                    title = title,
                    description = result.description?.takeIf { it.isNotBlank() },
                    ingredients = result.ingredients,
                    steps = result.steps,
                    servings = result.servings ?: 1,
                    prepTimeMinutes = result.prepTimeMinutes,
                    cookTimeMinutes = result.cookTimeMinutes,
                    difficulty = result.difficulty,
                    nutrition = result.nutrition,
                    categories = result.suggestedCategories,
                    tags = result.suggestedTags,
                    notes = emptyList(),
                    imageRefs = emptyList(),
                    titleImageRef = null,
                    source = source,
                    isFavorite = false,
                    isArchived = false,
                    cookedCount = 0,
                    lastCookedAt = null,
                    createdAt = now,
                    updatedAt = now
                )
                ImportResult.Success(recipe)
            }
        }
    }

    // endregion

    // region JSON Import

    private fun parseJsonToRecipe(obj: JsonObject): ImportResult {
        // Validate required fields
        val title = obj["title"]?.asStringOrNull()
        if (title.isNullOrBlank()) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Feld 'title' ist erforderlich und darf nicht leer sein.")
        }
        if (title.length > 100) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Feld 'title' darf maximal 100 Zeichen lang sein.")
        }

        // Parse ingredients (required, at least 1)
        val ingredientsArray = obj["ingredients"]
        if (ingredientsArray == null || ingredientsArray is JsonNull) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Feld 'ingredients' ist erforderlich.")
        }
        if (ingredientsArray !is JsonArray) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Feld 'ingredients' muss ein Array sein.")
        }
        if (ingredientsArray.isEmpty()) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Mindestens eine Zutat ist erforderlich.")
        }
        if (ingredientsArray.size > 100) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Maximal 100 Zutaten erlaubt.")
        }

        val ingredients = mutableListOf<Ingredient>()
        for ((index, element) in ingredientsArray.withIndex()) {
            if (element !is JsonObject) {
                return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Zutat an Position $index muss ein Objekt sein.")
            }
            val ingResult = parseIngredient(element, index)
            if (ingResult == null) {
                return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Zutat an Position $index: Feld 'name' ist erforderlich.")
            }
            ingredients.add(ingResult)
        }

        // Parse optional fields
        val description = obj["description"]?.asStringOrNull()
        if (description != null && description.length > 2000) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Feld 'description' darf maximal 2000 Zeichen lang sein.")
        }

        val steps = parseStringArray(obj["steps"], maxItems = 100)
        val servings = obj["servings"]?.asIntOrNull() ?: 1
        if (servings < 1 || servings > 999) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Feld 'servings' muss zwischen 1 und 999 liegen.")
        }

        val prepTimeMinutes = obj["prepTimeMinutes"]?.asIntOrNull()
        if (prepTimeMinutes != null && (prepTimeMinutes < 0 || prepTimeMinutes > 6000)) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Feld 'prepTimeMinutes' muss zwischen 0 und 6000 liegen.")
        }

        val cookTimeMinutes = obj["cookTimeMinutes"]?.asIntOrNull()
        if (cookTimeMinutes != null && (cookTimeMinutes < 0 || cookTimeMinutes > 6000)) {
            return ImportResult.Error("${ERROR_SCHEMA_VALIDATION}Feld 'cookTimeMinutes' muss zwischen 0 und 6000 liegen.")
        }

        val difficulty = obj["difficulty"]?.asStringOrNull()?.let { parseDifficulty(it) }
        val nutrition = obj["nutrition"]?.let { parseNutrition(it) }
        val categories = parseStringArray(obj["categories"])
        val tags = parseStringArray(obj["tags"])
        val notes = parseNotes(obj["notes"])
        val imageRefs = parseStringArray(obj["imageRefs"])
        val titleImageRef = obj["titleImageRef"]?.asStringOrNull()
        val source = obj["source"]?.asStringOrNull()
        val isFavorite = obj["isFavorite"]?.asBooleanOrNull() ?: false
        val cookedCount = obj["cookedCount"]?.asIntOrNull() ?: 0
        val lastCookedAt = obj["lastCookedAt"]?.asStringOrNull()?.let { parseInstant(it) }
        val createdAt = obj["createdAt"]?.asStringOrNull()?.let { parseInstant(it) } ?: Instant.now()
        val updatedAt = obj["updatedAt"]?.asStringOrNull()?.let { parseInstant(it) } ?: Instant.now()

        val recipe = Recipe(
            id = 0,
            title = title,
            description = description,
            ingredients = ingredients,
            steps = steps,
            servings = servings,
            prepTimeMinutes = prepTimeMinutes,
            cookTimeMinutes = cookTimeMinutes,
            difficulty = difficulty,
            nutrition = nutrition,
            categories = categories,
            tags = tags,
            notes = notes,
            imageRefs = imageRefs,
            titleImageRef = titleImageRef,
            source = source,
            isFavorite = isFavorite,
            isArchived = false,
            cookedCount = cookedCount,
            lastCookedAt = lastCookedAt,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
        return ImportResult.Success(recipe)
    }

    private fun parseIngredient(obj: JsonObject, index: Int): Ingredient? {
        val name = obj["name"]?.asStringOrNull()
        if (name.isNullOrBlank()) return null
        val amount = obj["amount"]?.asDoubleOrNull()
        val unit = obj["unit"]?.asStringOrNull()
        return Ingredient(name = name, amount = amount, unit = unit)
    }

    private fun parseNutrition(element: JsonElement): NutritionValues? {
        if (element is JsonNull) return null
        if (element !is JsonObject) return null
        return NutritionValues(
            caloriesKcal = element["caloriesKcal"]?.asDoubleOrNull(),
            proteinGrams = element["proteinGrams"]?.asDoubleOrNull(),
            fatGrams = element["fatGrams"]?.asDoubleOrNull(),
            carbsGrams = element["carbsGrams"]?.asDoubleOrNull()
        )
    }

    private fun parseNotes(element: JsonElement?): List<Note> {
        if (element == null || element is JsonNull) return emptyList()
        if (element !is JsonArray) return emptyList()
        return element.mapNotNull { noteElement ->
            if (noteElement !is JsonObject) return@mapNotNull null
            val content = noteElement["content"]?.asStringOrNull() ?: return@mapNotNull null
            val createdAtStr = noteElement["createdAt"]?.asStringOrNull()
            val createdAt = createdAtStr?.let { parseInstant(it) } ?: Instant.now()
            Note(id = 0, content = content, createdAt = createdAt)
        }
    }

    private fun parseStringArray(element: JsonElement?, maxItems: Int = Int.MAX_VALUE): List<String> {
        if (element == null || element is JsonNull) return emptyList()
        if (element !is JsonArray) return emptyList()
        return element.take(maxItems).mapNotNull { it.asStringOrNull() }
    }

    private fun parseDifficulty(value: String): Difficulty? {
        return when (value.lowercase()) {
            "easy" -> Difficulty.EASY
            "medium" -> Difficulty.MEDIUM
            "hard" -> Difficulty.HARD
            else -> null
        }
    }

    private fun parseInstant(value: String): Instant? {
        return try {
            Instant.parse(value)
        } catch (e: Exception) {
            null
        }
    }

    // JSON extension helpers
    private fun JsonElement.asStringOrNull(): String? {
        if (this is JsonNull) return null
        return (this as? JsonPrimitive)?.takeIf { it.isString }?.content
    }

    private fun JsonElement.asIntOrNull(): Int? {
        if (this is JsonNull) return null
        return (this as? JsonPrimitive)?.intOrNull
    }

    private fun JsonElement.asDoubleOrNull(): Double? {
        if (this is JsonNull) return null
        return (this as? JsonPrimitive)?.doubleOrNull
    }

    private fun JsonElement.asBooleanOrNull(): Boolean? {
        if (this is JsonNull) return null
        return (this as? JsonPrimitive)?.booleanOrNull
    }

    // endregion

    // region Markdown Import

    private fun parseMarkdownToRecipe(content: String): ImportResult {
        val lines = content.lines()
        var title: String? = null
        var description: String? = null
        val ingredients = mutableListOf<Ingredient>()
        val steps = mutableListOf<String>()
        var servings: Int? = null
        var prepTimeMinutes: Int? = null
        var cookTimeMinutes: Int? = null
        var difficulty: Difficulty? = null
        var nutrition: NutritionValues? = null
        val categories = mutableListOf<String>()
        val tags = mutableListOf<String>()
        val notes = mutableListOf<Note>()

        var currentSection: String? = null
        val descriptionLines = mutableListOf<String>()
        var currentNoteDate: String? = null
        val currentNoteLines = mutableListOf<String>()

        // Nutrition parsing accumulators
        var caloriesKcal: Double? = null
        var proteinGrams: Double? = null
        var fatGrams: Double? = null
        var carbsGrams: Double? = null

        for (line in lines) {
            val trimmed = line.trim()

            // H1 title
            if (trimmed.startsWith("# ") && !trimmed.startsWith("## ")) {
                title = trimmed.removePrefix("# ").trim()
                currentSection = "header"
                continue
            }

            // H3 (note date)
            if (trimmed.startsWith("### ")) {
                if (currentSection == "notizen" && currentNoteDate != null && currentNoteLines.isNotEmpty()) {
                    notes.add(Note(
                        id = 0,
                        content = currentNoteLines.joinToString("\n").trim(),
                        createdAt = parseDateToInstant(currentNoteDate!!) ?: Instant.now()
                    ))
                    currentNoteLines.clear()
                }
                currentNoteDate = trimmed.removePrefix("### ").trim()
                continue
            }

            // H2 section headers
            if (trimmed.startsWith("## ")) {
                // Finalize previous note if any
                if (currentSection == "notizen" && currentNoteDate != null && currentNoteLines.isNotEmpty()) {
                    notes.add(Note(
                        id = 0,
                        content = currentNoteLines.joinToString("\n").trim(),
                        createdAt = parseDateToInstant(currentNoteDate!!) ?: Instant.now()
                    ))
                    currentNoteLines.clear()
                    currentNoteDate = null
                }
                // Save description from header section
                if (currentSection == "header" && descriptionLines.isNotEmpty()) {
                    description = descriptionLines.joinToString("\n").trim().takeIf { it.isNotBlank() }
                    descriptionLines.clear()
                }

                val sectionHeader = trimmed.removePrefix("## ").trim()
                currentSection = parseSectionName(sectionHeader)

                // Extract servings from "Zutaten (X Portionen)"
                if (currentSection == "zutaten") {
                    val portionMatch = Regex("\\((\\d+)\\s+Portionen?\\)").find(sectionHeader)
                    if (portionMatch != null) {
                        servings = portionMatch.groupValues[1].toIntOrNull()
                    }
                }
                continue
            }

            // Process content within sections
            when (currentSection) {
                "header" -> {
                    if (trimmed.isNotEmpty()) {
                        descriptionLines.add(trimmed)
                    }
                }
                "zutaten" -> {
                    if (trimmed.startsWith("- ")) {
                        val ingredientText = trimmed.removePrefix("- ").trim()
                        if (ingredientText.isNotBlank()) {
                            ingredients.add(parseMarkdownIngredient(ingredientText))
                        }
                    }
                }
                "zubereitung" -> {
                    val stepMatch = Regex("^\\d+\\.\\s+(.+)").find(trimmed)
                    if (stepMatch != null) {
                        steps.add(stepMatch.groupValues[1].trim())
                    }
                }
                "naehrwerte" -> {
                    if (trimmed.startsWith("- ")) {
                        val nutritionLine = trimmed.removePrefix("- ").trim()
                        when {
                            nutritionLine.startsWith("Kalorien:") -> {
                                caloriesKcal = extractNutritionValue(nutritionLine)
                            }
                            nutritionLine.startsWith("Protein:") -> {
                                proteinGrams = extractNutritionValue(nutritionLine)
                            }
                            nutritionLine.startsWith("Fett:") -> {
                                fatGrams = extractNutritionValue(nutritionLine)
                            }
                            nutritionLine.startsWith("Kohlenhydrate:") -> {
                                carbsGrams = extractNutritionValue(nutritionLine)
                            }
                        }
                    }
                }

                "informationen" -> {
                    if (trimmed.startsWith("- ")) {
                        val infoLine = trimmed.removePrefix("- ").trim()
                        when {
                            infoLine.startsWith("Zubereitungszeit:") -> {
                                prepTimeMinutes = extractMinutesValue(infoLine)
                            }
                            infoLine.startsWith("Kochzeit:") -> {
                                cookTimeMinutes = extractMinutesValue(infoLine)
                            }
                            infoLine.startsWith("Schwierigkeit:") -> {
                                val diffStr = infoLine.substringAfter(":").trim()
                                difficulty = parseGermanDifficulty(diffStr)
                            }
                        }
                    }
                }
                "kategorien" -> {
                    if (trimmed.isNotBlank()) {
                        categories.addAll(trimmed.split(",").map { it.trim() }.filter { it.isNotBlank() })
                    }
                }
                "tags" -> {
                    if (trimmed.isNotBlank()) {
                        tags.addAll(trimmed.split(",").map { it.trim() }.filter { it.isNotBlank() })
                    }
                }
                "notizen" -> {
                    if (trimmed.isNotEmpty()) {
                        currentNoteLines.add(trimmed)
                    }
                }
            }
        }

        // Finalize any remaining state
        if (currentSection == "header" && descriptionLines.isNotEmpty()) {
            description = descriptionLines.joinToString("\n").trim().takeIf { it.isNotBlank() }
        }
        if (currentSection == "notizen" && currentNoteDate != null && currentNoteLines.isNotEmpty()) {
            notes.add(Note(
                id = 0,
                content = currentNoteLines.joinToString("\n").trim(),
                createdAt = parseDateToInstant(currentNoteDate!!) ?: Instant.now()
            ))
        }

        // Build nutrition if any value was parsed
        if (caloriesKcal != null || proteinGrams != null || fatGrams != null || carbsGrams != null) {
            nutrition = NutritionValues(
                caloriesKcal = caloriesKcal,
                proteinGrams = proteinGrams,
                fatGrams = fatGrams,
                carbsGrams = carbsGrams
            )
        }

        // Validate
        if (title.isNullOrBlank()) {
            return ImportResult.Error(ERROR_MISSING_TITLE)
        }
        if (ingredients.isEmpty() && steps.isEmpty()) {
            return ImportResult.Error(ERROR_MISSING_CONTENT)
        }

        val now = Instant.now()
        val recipe = Recipe(
            id = 0,
            title = title,
            description = description,
            ingredients = ingredients,
            steps = steps,
            servings = servings ?: 1,
            prepTimeMinutes = prepTimeMinutes,
            cookTimeMinutes = cookTimeMinutes,
            difficulty = difficulty,
            nutrition = nutrition,
            categories = categories,
            tags = tags,
            notes = notes,
            imageRefs = emptyList(),
            titleImageRef = null,
            source = null,
            isFavorite = false,
            isArchived = false,
            cookedCount = 0,
            lastCookedAt = null,
            createdAt = now,
            updatedAt = now
        )
        return ImportResult.Success(recipe)
    }

    private fun parseSectionName(header: String): String {
        val lower = header.lowercase()
        return when {
            lower.startsWith("zutaten") -> "zutaten"
            lower.startsWith("zubereitung") -> "zubereitung"
            lower.startsWith("nährwerte") || lower.startsWith("naehrwerte") -> "naehrwerte"
            lower.startsWith("informationen") -> "informationen"
            lower.startsWith("kategorien") -> "kategorien"
            lower.startsWith("tags") -> "tags"
            lower.startsWith("notizen") -> "notizen"
            else -> "unknown"
        }
    }

    /**
     * Parses an ingredient line like "200 g Mehl" or "1.5 EL Olivenöl" or just "Salz".
     */
    private fun parseMarkdownIngredient(text: String): Ingredient {
        // Pattern: optional amount (number or decimal) + optional unit + name
        val pattern = Regex("^(\\d+(?:[.,]\\d+)?)\\s*(\\S+)?\\s+(.+)$")
        val match = pattern.find(text)
        if (match != null) {
            val amountStr = match.groupValues[1].replace(',', '.')
            val amount = amountStr.toDoubleOrNull()
            val possibleUnit = match.groupValues[2]
            val name = match.groupValues[3].trim()

            if (amount != null && name.isNotBlank()) {
                return Ingredient(
                    name = name,
                    amount = amount,
                    unit = possibleUnit.takeIf { it.isNotBlank() }
                )
            }
        }

        // Try simpler pattern: just amount + name (no unit)
        val simplePattern = Regex("^(\\d+(?:[.,]\\d+)?)\\s+(.+)$")
        val simpleMatch = simplePattern.find(text)
        if (simpleMatch != null) {
            val amountStr = simpleMatch.groupValues[1].replace(',', '.')
            val amount = amountStr.toDoubleOrNull()
            val name = simpleMatch.groupValues[2].trim()
            if (amount != null && name.isNotBlank()) {
                return Ingredient(name = name, amount = amount, unit = null)
            }
        }

        // Fallback: entire text is the ingredient name
        return Ingredient(name = text, amount = null, unit = null)
    }

    /**
     * Extracts a numeric value from a nutrition line like "Kalorien: 450 kcal"
     */
    private fun extractNutritionValue(line: String): Double? {
        val valueStr = line.substringAfter(":").trim()
        val numMatch = Regex("([\\d.,]+)").find(valueStr)
        return numMatch?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()
    }

    /**
     * Extracts minutes from a line like "Zubereitungszeit: 10 Min."
     */
    private fun extractMinutesValue(line: String): Int? {
        val valueStr = line.substringAfter(":").trim()
        val numMatch = Regex("(\\d+)").find(valueStr)
        return numMatch?.groupValues?.get(1)?.toIntOrNull()
    }

    private fun parseGermanDifficulty(value: String): Difficulty? {
        return when (value.lowercase()) {
            "einfach" -> Difficulty.EASY
            "mittel" -> Difficulty.MEDIUM
            "schwer" -> Difficulty.HARD
            else -> null
        }
    }

    /**
     * Parses a date string in format "dd.MM.yyyy" to Instant.
     */
    private fun parseDateToInstant(dateStr: String): Instant? {
        return try {
            val formatter = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")
            val localDate = java.time.LocalDate.parse(dateStr, formatter)
            localDate.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant()
        } catch (e: Exception) {
            null
        }
    }

    // endregion
}
