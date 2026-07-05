package com.rezeptbibliothek.app.export

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.Recipe
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates PDF documents from Recipe objects using Android's PdfDocument API.
 * Produces A4-sized pages with labeled sections for title, ingredients, steps,
 * servings, nutrition, information, and image references.
 */
@Singleton
class PdfGenerator @Inject constructor() {

    private companion object {
        const val PAGE_WIDTH = 595   // A4 width in points (72 DPI)
        const val PAGE_HEIGHT = 842  // A4 height in points (72 DPI)
        const val MARGIN_LEFT = 50f
        const val MARGIN_TOP = 60f
        const val MARGIN_RIGHT = 50f
        const val MARGIN_BOTTOM = 60f
        const val LINE_HEIGHT = 16f
        const val SECTION_SPACING = 24f
        const val INDENT = 12f
    }

    /**
     * Generates a multi-page PDF containing multiple recipes with page breaks between them.
     */
    fun generateBatch(recipes: List<Recipe>): ByteArray {
        val document = PdfDocument()
        val contentWidth = PAGE_WIDTH - MARGIN_LEFT - MARGIN_RIGHT

        val titlePaint = Paint().apply {
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            textSize = 11f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        var currentPage: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var yPos = 0f
        var pageNumber = 0

        fun startNewPage() {
            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            currentPage = document.startPage(pageInfo)
            canvas = currentPage?.canvas
            yPos = MARGIN_TOP
        }

        fun finishCurrentPage() {
            currentPage?.let { document.finishPage(it) }
        }

        fun ensureSpace(needed: Float) {
            if (yPos + needed > PAGE_HEIGHT - MARGIN_BOTTOM) {
                finishCurrentPage()
                startNewPage()
            }
        }

        fun drawWrappedText(text: String, paint: Paint, indent: Float = 0f) {
            val maxWidth = contentWidth - indent
            val words = text.split(" ")
            val currentLine = StringBuilder()

            for (word in words) {
                val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (paint.measureText(testLine) > maxWidth && currentLine.isNotEmpty()) {
                    ensureSpace(LINE_HEIGHT)
                    canvas?.drawText(currentLine.toString(), MARGIN_LEFT + indent, yPos, paint)
                    yPos += LINE_HEIGHT
                    currentLine.clear()
                    currentLine.append(word)
                } else {
                    currentLine.clear()
                    currentLine.append(testLine)
                }
            }
            if (currentLine.isNotEmpty()) {
                ensureSpace(LINE_HEIGHT)
                canvas?.drawText(currentLine.toString(), MARGIN_LEFT + indent, yPos, paint)
                yPos += LINE_HEIGHT
            }
        }

        fun drawSectionHeader(title: String) {
            yPos += SECTION_SPACING
            ensureSpace(LINE_HEIGHT * 2)
            canvas?.drawText(title, MARGIN_LEFT, yPos, sectionPaint)
            yPos += LINE_HEIGHT + 4f
        }

        fun drawBodyLine(text: String, indent: Float = INDENT) {
            ensureSpace(LINE_HEIGHT)
            canvas?.drawText(text, MARGIN_LEFT + indent, yPos, bodyPaint)
            yPos += LINE_HEIGHT
        }

        fun renderRecipe(recipe: Recipe) {
            // Title
            drawWrappedText(recipe.title, titlePaint)
            yPos += 8f

            // Description
            if (!recipe.description.isNullOrBlank()) {
                yPos += 8f
                drawWrappedText(recipe.description, bodyPaint)
            }

            // Servings
            drawSectionHeader("Portionen: ${recipe.servings}")

            // Ingredients
            if (recipe.ingredients.isNotEmpty()) {
                drawSectionHeader("Zutaten")
                recipe.ingredients.forEach { ingredient ->
                    val text = "\u2022 ${formatIngredient(ingredient)}"
                    drawWrappedText(text, bodyPaint, indent = INDENT)
                }
            }

            // Steps
            if (recipe.steps.isNotEmpty()) {
                drawSectionHeader("Zubereitung")
                recipe.steps.forEachIndexed { index, step ->
                    ensureSpace(LINE_HEIGHT)
                    drawWrappedText("${index + 1}. $step", bodyPaint, indent = INDENT)
                    yPos += 4f
                }
            }

            // Nutrition
            recipe.nutrition?.let { nutrition ->
                if (hasAnyNutritionValue(nutrition)) {
                    drawSectionHeader("Nährwerte (pro Portion)")
                    nutrition.caloriesKcal?.let { drawBodyLine("Kalorien: ${formatAmount(it)} kcal") }
                    nutrition.proteinGrams?.let { drawBodyLine("Protein: ${formatAmount(it)} g") }
                    nutrition.fatGrams?.let { drawBodyLine("Fett: ${formatAmount(it)} g") }
                    nutrition.carbsGrams?.let { drawBodyLine("Kohlenhydrate: ${formatAmount(it)} g") }
                }
            }

            // Information
            if (recipe.prepTimeMinutes != null || recipe.cookTimeMinutes != null || recipe.difficulty != null) {
                drawSectionHeader("Informationen")
                recipe.prepTimeMinutes?.let { drawBodyLine("Zubereitungszeit: $it Min.") }
                recipe.cookTimeMinutes?.let { drawBodyLine("Kochzeit: $it Min.") }
                recipe.difficulty?.let { drawBodyLine("Schwierigkeit: ${formatDifficulty(it)}") }
            }

            // Image references
            if (recipe.titleImageRef != null || recipe.imageRefs.isNotEmpty()) {
                drawSectionHeader("Bilder")
                recipe.titleImageRef?.let { drawBodyLine("Titelbild: $it") }
                recipe.imageRefs.filter { it != recipe.titleImageRef }.forEach { ref ->
                    drawBodyLine("Bild: $ref")
                }
            }
        }

        for ((index, recipe) in recipes.withIndex()) {
            // Start each recipe on a new page
            if (index == 0) {
                startNewPage()
            } else {
                finishCurrentPage()
                startNewPage()
            }
            renderRecipe(recipe)
        }

        if (recipes.isNotEmpty()) {
            finishCurrentPage()
        }

        val outputStream = ByteArrayOutputStream()
        document.writeTo(outputStream)
        document.close()

        return outputStream.toByteArray()
    }

    fun generate(recipe: Recipe): ByteArray {
        val document = PdfDocument()
        val contentWidth = PAGE_WIDTH - MARGIN_LEFT - MARGIN_RIGHT

        val titlePaint = Paint().apply {
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            textSize = 11f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        var currentPage: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var yPos = 0f
        var pageNumber = 0

        fun startNewPage() {
            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            currentPage = document.startPage(pageInfo)
            canvas = currentPage?.canvas
            yPos = MARGIN_TOP
        }

        fun finishCurrentPage() {
            currentPage?.let { document.finishPage(it) }
        }

        fun ensureSpace(needed: Float) {
            if (yPos + needed > PAGE_HEIGHT - MARGIN_BOTTOM) {
                finishCurrentPage()
                startNewPage()
            }
        }

        fun drawWrappedText(text: String, paint: Paint, indent: Float = 0f) {
            val maxWidth = contentWidth - indent
            val words = text.split(" ")
            val currentLine = StringBuilder()

            for (word in words) {
                val testLine = if (currentLine.isEmpty()) word else "$currentLine $word"
                if (paint.measureText(testLine) > maxWidth && currentLine.isNotEmpty()) {
                    ensureSpace(LINE_HEIGHT)
                    canvas?.drawText(currentLine.toString(), MARGIN_LEFT + indent, yPos, paint)
                    yPos += LINE_HEIGHT
                    currentLine.clear()
                    currentLine.append(word)
                } else {
                    currentLine.clear()
                    currentLine.append(testLine)
                }
            }
            if (currentLine.isNotEmpty()) {
                ensureSpace(LINE_HEIGHT)
                canvas?.drawText(currentLine.toString(), MARGIN_LEFT + indent, yPos, paint)
                yPos += LINE_HEIGHT
            }
        }

        fun drawSectionHeader(title: String) {
            yPos += SECTION_SPACING
            ensureSpace(LINE_HEIGHT * 2)
            canvas?.drawText(title, MARGIN_LEFT, yPos, sectionPaint)
            yPos += LINE_HEIGHT + 4f
        }

        fun drawBodyLine(text: String, indent: Float = INDENT) {
            ensureSpace(LINE_HEIGHT)
            canvas?.drawText(text, MARGIN_LEFT + indent, yPos, bodyPaint)
            yPos += LINE_HEIGHT
        }

        // Start first page
        startNewPage()

        // Title
        drawWrappedText(recipe.title, titlePaint)
        yPos += 8f

        // Description
        if (!recipe.description.isNullOrBlank()) {
            yPos += 8f
            drawWrappedText(recipe.description, bodyPaint)
        }

        // Servings
        drawSectionHeader("Portionen: ${recipe.servings}")

        // Ingredients
        if (recipe.ingredients.isNotEmpty()) {
            drawSectionHeader("Zutaten")
            recipe.ingredients.forEach { ingredient ->
                val text = "\u2022 ${formatIngredient(ingredient)}"
                drawWrappedText(text, bodyPaint, indent = INDENT)
            }
        }

        // Steps
        if (recipe.steps.isNotEmpty()) {
            drawSectionHeader("Zubereitung")
            recipe.steps.forEachIndexed { index, step ->
                ensureSpace(LINE_HEIGHT)
                drawWrappedText("${index + 1}. $step", bodyPaint, indent = INDENT)
                yPos += 4f
            }
        }

        // Nutrition
        recipe.nutrition?.let { nutrition ->
            if (hasAnyNutritionValue(nutrition)) {
                drawSectionHeader("Nährwerte (pro Portion)")
                nutrition.caloriesKcal?.let { drawBodyLine("Kalorien: ${formatAmount(it)} kcal") }
                nutrition.proteinGrams?.let { drawBodyLine("Protein: ${formatAmount(it)} g") }
                nutrition.fatGrams?.let { drawBodyLine("Fett: ${formatAmount(it)} g") }
                nutrition.carbsGrams?.let { drawBodyLine("Kohlenhydrate: ${formatAmount(it)} g") }
            }
        }

        // Information
        if (recipe.prepTimeMinutes != null || recipe.cookTimeMinutes != null || recipe.difficulty != null) {
            drawSectionHeader("Informationen")
            recipe.prepTimeMinutes?.let { drawBodyLine("Zubereitungszeit: $it Min.") }
            recipe.cookTimeMinutes?.let { drawBodyLine("Kochzeit: $it Min.") }
            recipe.difficulty?.let { drawBodyLine("Schwierigkeit: ${formatDifficulty(it)}") }
        }

        // Image references
        if (recipe.titleImageRef != null || recipe.imageRefs.isNotEmpty()) {
            drawSectionHeader("Bilder")
            recipe.titleImageRef?.let { drawBodyLine("Titelbild: $it") }
            recipe.imageRefs.filter { it != recipe.titleImageRef }.forEach { ref ->
                drawBodyLine("Bild: $ref")
            }
        }

        finishCurrentPage()

        // Write to byte array
        val outputStream = ByteArrayOutputStream()
        document.writeTo(outputStream)
        document.close()

        return outputStream.toByteArray()
    }

    private fun formatIngredient(ingredient: Ingredient): String {
        return buildString {
            if (ingredient.amount != null) {
                append(formatAmount(ingredient.amount))
                if (ingredient.unit != null) {
                    append(" ${ingredient.unit}")
                }
                append(" ")
            }
            append(ingredient.name)
        }
    }

    private fun formatAmount(value: Double): String {
        return if (value == value.toLong().toDouble()) {
            value.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }

    private fun formatDifficulty(difficulty: Difficulty): String {
        return when (difficulty) {
            Difficulty.EASY -> "Einfach"
            Difficulty.MEDIUM -> "Mittel"
            Difficulty.HARD -> "Schwer"
        }
    }

    private fun hasAnyNutritionValue(nutrition: NutritionValues): Boolean {
        return nutrition.caloriesKcal != null ||
            nutrition.proteinGrams != null ||
            nutrition.fatGrams != null ||
            nutrition.carbsGrams != null
    }
}
