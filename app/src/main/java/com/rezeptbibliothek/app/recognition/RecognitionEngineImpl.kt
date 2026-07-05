package com.rezeptbibliothek.app.recognition

import com.rezeptbibliothek.app.domain.RecognitionEngine
import com.rezeptbibliothek.app.domain.ai.AIService
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.NutritionValues
import com.rezeptbibliothek.app.domain.model.RecognitionResult
import javax.inject.Inject

/**
 * Rule-based implementation of [RecognitionEngine].
 * Parses unstructured recipe text offline without ML dependencies.
 * Supports German locale units, fractions, and section detection.
 *
 * If an [AIService] is provided, attempts AI-based structuring first.
 * Falls back to rule-based parsing if AI returns null or is unavailable.
 */
class RecognitionEngineImpl @Inject constructor(
    private val aiService: AIService
) : RecognitionEngine {

    companion object {
        private const val MIN_WORDS = 3
        private const val MAX_TITLE_LENGTH = 200
        private const val MAX_DESCRIPTION_LENGTH = 2000
    }

    private val germanUnits = setOf(
        "el", "tl", "ml", "l", "g", "kg", "stück", "prise",
        "messerspitze", "bund", "packung", "dose", "becher",
        "scheibe", "scheiben", "zehe", "zehen", "blatt", "blätter",
        "tropfen", "spritzer", "handvoll", "tasse", "tassen"
    )

    private val ingredientSectionHeaders = setOf(
        "zutaten", "ingredients"
    )

    private val stepSectionHeaders = setOf(
        "zubereitung", "anleitung", "schritte",
        "steps", "instructions", "preparation"
    )

    private val servingsPatterns = listOf(
        Regex("""(?:für\s+)?(\d+)\s*(?:Portionen|Personen|Servings|portions)""", RegexOption.IGNORE_CASE),
        Regex("""(?:Portionen|Personen|Servings)\s*[:.]?\s*(\d+)""", RegexOption.IGNORE_CASE)
    )

    private val prepTimePatterns = listOf(
        Regex("""(?:Zubereitungszeit|Vorbereitungszeit|Prep\s*[Tt]ime|Vorbereitung)\s*[:.]?\s*(\d+)\s*(?:Min\.?|Minuten|minutes|min)""", RegexOption.IGNORE_CASE),
        Regex("""(\d+)\s*(?:Min\.?|Minuten|minutes|min)\s*(?:Zubereitungszeit|Vorbereitungszeit|Vorbereitung)""", RegexOption.IGNORE_CASE)
    )

    private val cookTimePatterns = listOf(
        Regex("""(?:Kochzeit|Koch[Zz]eit|Cook\s*[Tt]ime|Garzeit)\s*[:.]?\s*(\d+)\s*(?:Min\.?|Minuten|minutes|min)""", RegexOption.IGNORE_CASE),
        Regex("""(\d+)\s*(?:Min\.?|Minuten|minutes|min)\s*(?:Kochzeit|Garzeit)""", RegexOption.IGNORE_CASE)
    )

    private val difficultyEasy = setOf("einfach", "leicht", "easy", "simple")
    private val difficultyMedium = setOf("mittel", "medium", "moderate")
    private val difficultyHard = setOf("schwer", "aufwändig", "aufwendig", "hard", "difficult")

    private val nutritionPatterns = mapOf(
        "calories" to Regex("""(?:Kalorien|Calories|Energie|kcal)\s*[:.]?\s*(\d+(?:[.,]\d+)?)\s*(?:kcal)?""", RegexOption.IGNORE_CASE),
        "protein" to Regex("""(?:Protein|Eiweiß|Eiweiss)\s*[:.]?\s*(\d+(?:[.,]\d+)?)\s*g?""", RegexOption.IGNORE_CASE),
        "fat" to Regex("""(?:Fett|Fat)\s*[:.]?\s*(\d+(?:[.,]\d+)?)\s*g?""", RegexOption.IGNORE_CASE),
        "carbs" to Regex("""(?:Kohlenhydrate|Carbs|Carbohydrates|KH)\s*[:.]?\s*(\d+(?:[.,]\d+)?)\s*g?""", RegexOption.IGNORE_CASE)
    )

    private val fractionMap = mapOf(
        "½" to 0.5, "¼" to 0.25, "¾" to 0.75,
        "⅓" to 1.0 / 3.0, "⅔" to 2.0 / 3.0,
        "⅛" to 0.125, "⅜" to 0.375, "⅝" to 0.625, "⅞" to 0.875
    )

    private val fractionRegex = Regex("""(\d+)\s*/\s*(\d+)""")
    private val mixedNumberRegex = Regex("""(\d+)\s+(\d+)\s*/\s*(\d+)""")
    private val unicodeFractionRegex = Regex("""(\d+)?\s*([½¼¾⅓⅔⅛⅜⅝⅞])""")

    override suspend fun recognize(rawContent: String): RecognitionResult {
        val trimmed = rawContent.trim()
        if (!hasMinimumContent(trimmed)) {
            return RecognitionResult.Error(
                "Inhalt zu kurz: Mindestens 3 erkennbare Wörter erforderlich."
            )
        }

        // Attempt AI-based structuring first; fall back to rule-based parsing
        val aiResult = aiService.structureRecipe(trimmed)
        if (aiResult != null) {
            return aiResult
        }

        val lines = trimmed.lines()
        val title = extractTitle(lines)
        val sections = detectSections(lines)
        val description = extractDescription(lines, sections)
        val ingredients = extractIngredients(lines, sections)
        val steps = extractSteps(lines, sections)
        val servings = extractServings(trimmed)
        val prepTime = extractTime(trimmed, prepTimePatterns)
        val cookTime = extractTime(trimmed, cookTimePatterns)
        val difficulty = extractDifficulty(trimmed)
        val nutrition = extractNutrition(trimmed)
        val categories = suggestCategories(ingredients, trimmed, prepTime)
        val tags = suggestTags(ingredients, trimmed, prepTime)

        return RecognitionResult.Success(
            title = title?.take(MAX_TITLE_LENGTH),
            description = description?.take(MAX_DESCRIPTION_LENGTH),
            ingredients = ingredients,
            steps = steps,
            servings = servings,
            prepTimeMinutes = prepTime,
            cookTimeMinutes = cookTime,
            difficulty = difficulty,
            nutrition = nutrition,
            suggestedCategories = categories,
            suggestedTags = tags
        )
    }

    private fun hasMinimumContent(text: String): Boolean {
        val words = text.split(Regex("""\s+""")).filter { it.length >= 2 }
        return words.size >= MIN_WORDS
    }

    private fun extractTitle(lines: List<String>): String? {
        return lines.firstOrNull { it.isNotBlank() }?.trim()
    }

    private data class SectionInfo(
        val type: SectionType,
        val lineIndex: Int
    )

    private enum class SectionType {
        INGREDIENTS, STEPS
    }

    private fun detectSections(lines: List<String>): List<SectionInfo> {
        val sections = mutableListOf<SectionInfo>()
        for ((index, line) in lines.withIndex()) {
            val normalized = line.trim().lowercase()
                .removeSuffix(":").removeSuffix(":")
                .trim()
            when {
                ingredientSectionHeaders.any { normalized == it || normalized.startsWith("$it ") } ->
                    sections.add(SectionInfo(SectionType.INGREDIENTS, index))
                stepSectionHeaders.any { normalized == it || normalized.startsWith("$it ") } ->
                    sections.add(SectionInfo(SectionType.STEPS, index))
            }
        }
        return sections
    }

    private fun extractDescription(lines: List<String>, sections: List<SectionInfo>): String? {
        if (lines.isEmpty()) return null
        val titleIndex = lines.indexOfFirst { it.isNotBlank() }
        if (titleIndex < 0) return null

        // Find the start of the first section
        val firstSectionLine = sections.minByOrNull { it.lineIndex }?.lineIndex ?: lines.size

        // Description is between title and first section
        val descStart = titleIndex + 1
        if (descStart >= firstSectionLine) return null

        val descLines = lines.subList(descStart, firstSectionLine)
            .dropWhile { it.isBlank() }
            .dropLastWhile { it.isBlank() }

        if (descLines.isEmpty()) return null

        val description = descLines.joinToString("\n").trim()
        return description.ifBlank { null }
    }

    private fun extractIngredients(
        lines: List<String>,
        sections: List<SectionInfo>
    ): List<Ingredient> {
        val ingredientSection = sections.firstOrNull { it.type == SectionType.INGREDIENTS }
        val stepsSection = sections.firstOrNull { it.type == SectionType.STEPS }

        val ingredientLines = if (ingredientSection != null) {
            val start = ingredientSection.lineIndex + 1
            val end = stepsSection?.lineIndex ?: lines.size
            lines.subList(start, end)
                .filter { it.isNotBlank() }
                .takeWhile { line ->
                    val trimmed = line.trim().lowercase()
                    !stepSectionHeaders.any { trimmed == it || trimmed.startsWith("$it ") }
                }
        } else {
            // Try to detect ingredient-like lines without section header
            lines.filter { isIngredientLine(it) }
        }

        return ingredientLines.mapNotNull { parseIngredientLine(it.trim()) }
    }

    private fun isIngredientLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isBlank()) return false
        // Line starts with bullet, dash, or number followed by unit
        val bulletPattern = Regex("""^[-•*]\s+""")
        val amountUnitPattern = Regex("""^\d+[\s/.,\d]*\s*(${germanUnits.joinToString("|")})""", RegexOption.IGNORE_CASE)
        return bulletPattern.containsMatchIn(trimmed) &&
            amountUnitPattern.containsMatchIn(trimmed.replace(Regex("""^[-•*]\s+"""), ""))
    }

    internal fun parseIngredientLine(line: String): Ingredient? {
        if (line.isBlank()) return null

        // Remove bullet points and list markers
        val cleaned = line
            .replace(Regex("""^[-•*]\s+"""), "")
            .replace(Regex("""^\d+\.\s+"""), "")
            .trim()

        if (cleaned.isBlank()) return null

        // Try parsing: [amount] [unit] name
        val amountUnitNameResult = parseAmountUnitName(cleaned)
        if (amountUnitNameResult != null) return amountUnitNameResult

        // If no amount/unit detected, treat the whole line as an ingredient name
        return Ingredient(name = cleaned)
    }

    private fun parseAmountUnitName(text: String): Ingredient? {
        var remaining = text
        var amount: Double? = null

        // Try mixed number: "1 1/2"
        val mixedMatch = mixedNumberRegex.find(remaining)
        if (mixedMatch != null && mixedMatch.range.first == 0) {
            val whole = mixedMatch.groupValues[1].toDouble()
            val num = mixedMatch.groupValues[2].toDouble()
            val den = mixedMatch.groupValues[3].toDouble()
            amount = whole + (if (den != 0.0) num / den else 0.0)
            remaining = remaining.substring(mixedMatch.range.last + 1).trim()
        }

        // Try unicode fraction: "½" or "1½"
        if (amount == null) {
            val unicodeMatch = unicodeFractionRegex.find(remaining)
            if (unicodeMatch != null && unicodeMatch.range.first == 0) {
                val whole = unicodeMatch.groupValues[1].toDoubleOrNull() ?: 0.0
                val frac = fractionMap[unicodeMatch.groupValues[2]] ?: 0.0
                amount = whole + frac
                remaining = remaining.substring(unicodeMatch.range.last + 1).trim()
            }
        }

        // Try fraction: "1/2"
        if (amount == null) {
            val fracMatch = fractionRegex.find(remaining)
            if (fracMatch != null && fracMatch.range.first == 0) {
                val num = fracMatch.groupValues[1].toDouble()
                val den = fracMatch.groupValues[2].toDouble()
                amount = if (den != 0.0) num / den else 0.0
                remaining = remaining.substring(fracMatch.range.last + 1).trim()
            }
        }

        // Try decimal number: "250" or "2.5" or "2,5"
        if (amount == null) {
            val numberMatch = Regex("""^(\d+(?:[.,]\d+)?)""").find(remaining)
            if (numberMatch != null) {
                amount = numberMatch.groupValues[1].replace(",", ".").toDoubleOrNull()
                remaining = remaining.substring(numberMatch.range.last + 1).trim()
            }
        }

        if (amount == null && remaining == text) {
            // No amount found, return null to let caller handle as name-only
            return null
        }

        // Try to match a unit
        var unit: String? = null
        val unitMatch = Regex("""^(${germanUnits.joinToString("|")})\.?\b""", RegexOption.IGNORE_CASE)
            .find(remaining)
        if (unitMatch != null) {
            unit = unitMatch.groupValues[1]
            remaining = remaining.substring(unitMatch.range.last + 1).trim()
        }

        // Remaining text is the ingredient name
        val name = remaining.trim().trimStart(',').trim()
        if (name.isBlank()) return null

        return Ingredient(name = name, amount = amount, unit = unit)
    }

    private fun extractSteps(lines: List<String>, sections: List<SectionInfo>): List<String> {
        val stepsSection = sections.firstOrNull { it.type == SectionType.STEPS }

        val stepLines = if (stepsSection != null) {
            val start = stepsSection.lineIndex + 1
            lines.subList(start, lines.size)
                .filter { it.isNotBlank() }
                .takeWhile { line ->
                    val normalized = line.trim().lowercase()
                    // Stop at next section header-like keyword
                    !isNonStepSectionHeader(normalized)
                }
        } else {
            // Try to detect numbered lines as steps
            lines.filter { line ->
                val trimmed = line.trim()
                Regex("""^\d+\.\s+.+""").matches(trimmed) ||
                    Regex("""^(?:Schritt|Step)\s+\d+""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
            }
        }

        return stepLines.map { line ->
            line.trim()
                .replace(Regex("""^\d+\.\s+"""), "")
                .replace(Regex("""^(?:Schritt|Step)\s+\d+\s*[:.]?\s*""", RegexOption.IGNORE_CASE), "")
                .trim()
        }.filter { it.isNotBlank() }
    }

    private fun isNonStepSectionHeader(normalizedLine: String): Boolean {
        val headers = setOf(
            "nährwerte", "nährwert", "nutrition", "nutritional",
            "tipps", "tips", "hinweise", "notizen", "notes",
            "varianten", "variations"
        )
        return headers.any { normalizedLine == it || normalizedLine.startsWith("$it:") }
    }

    private fun extractServings(text: String): Int? {
        for (pattern in servingsPatterns) {
            val match = pattern.find(text)
            if (match != null) {
                val value = match.groupValues[1].toIntOrNull()
                if (value != null && value in 1..999) return value
            }
        }
        return null
    }

    private fun extractTime(text: String, patterns: List<Regex>): Int? {
        for (pattern in patterns) {
            val match = pattern.find(text)
            if (match != null) {
                val value = match.groupValues[1].toIntOrNull()
                if (value != null && value in 0..6000) return value
            }
        }
        return null
    }

    private fun extractDifficulty(text: String): Difficulty? {
        val difficultyPattern = Regex(
            """(?:Schwierigkeit|Schwierigkeitsgrad|Difficulty)\s*[:.]?\s*(\S+)""",
            RegexOption.IGNORE_CASE
        )
        val match = difficultyPattern.find(text)
        if (match != null) {
            val word = match.groupValues[1].lowercase()
            return when {
                difficultyEasy.contains(word) -> Difficulty.EASY
                difficultyMedium.contains(word) -> Difficulty.MEDIUM
                difficultyHard.contains(word) -> Difficulty.HARD
                else -> null
            }
        }
        // Also check for standalone difficulty words in the text
        val words = text.lowercase().split(Regex("""\s+"""))
        return when {
            words.any { it in difficultyEasy } &&
                text.contains(Regex("""(?:Schwierigkeit|Difficulty)""", RegexOption.IGNORE_CASE)) -> Difficulty.EASY
            words.any { it in difficultyMedium } &&
                text.contains(Regex("""(?:Schwierigkeit|Difficulty)""", RegexOption.IGNORE_CASE)) -> Difficulty.MEDIUM
            words.any { it in difficultyHard } &&
                text.contains(Regex("""(?:Schwierigkeit|Difficulty)""", RegexOption.IGNORE_CASE)) -> Difficulty.HARD
            else -> null
        }
    }

    private fun extractNutrition(text: String): NutritionValues? {
        val calories = nutritionPatterns["calories"]?.find(text)
            ?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()
        val protein = nutritionPatterns["protein"]?.find(text)
            ?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()
        val fat = nutritionPatterns["fat"]?.find(text)
            ?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()
        val carbs = nutritionPatterns["carbs"]?.find(text)
            ?.groupValues?.get(1)?.replace(",", ".")?.toDoubleOrNull()

        return if (calories != null || protein != null || fat != null || carbs != null) {
            NutritionValues(
                caloriesKcal = calories,
                proteinGrams = protein,
                fatGrams = fat,
                carbsGrams = carbs
            )
        } else {
            null
        }
    }

    private fun suggestCategories(
        ingredients: List<Ingredient>,
        text: String,
        prepTime: Int?
    ): List<String> {
        val categories = mutableSetOf<String>()
        val lowerText = text.lowercase()
        val ingredientNames = ingredients.map { it.name.lowercase() }

        // Protein-based categories
        val highProteinKeywords = setOf(
            "hähnchen", "huhn", "chicken", "pute", "truthahn",
            "thunfisch", "lachs", "quark", "skyr", "protein",
            "magerquark", "hüttenkäse", "eiweiß"
        )
        if (ingredientNames.any { name -> highProteinKeywords.any { name.contains(it) } } ||
            highProteinKeywords.any { lowerText.contains(it) }
        ) {
            categories.add("High Protein")
        }

        // Vegan/Vegetarian detection
        val veganKeywords = setOf("tofu", "tempeh", "seitan", "sojamilch", "hafermilch")
        if (ingredientNames.any { name -> veganKeywords.any { name.contains(it) } }) {
            categories.add("Vegetarisch")
            categories.add("Vegan")
        }

        // Low Carb detection
        val lowCarbKeywords = setOf("low carb", "kohlenhydratarm", "keto")
        if (lowCarbKeywords.any { lowerText.contains(it) }) {
            categories.add("Low Carb")
        }

        // Meal type detection
        val breakfastKeywords = setOf("frühstück", "breakfast", "müsli", "porridge", "oatmeal")
        if (breakfastKeywords.any { lowerText.contains(it) }) {
            categories.add("Frühstück")
        }

        val dessertKeywords = setOf("dessert", "nachtisch", "kuchen", "torte", "süß")
        if (dessertKeywords.any { lowerText.contains(it) }) {
            categories.add("Dessert")
        }

        val snackKeywords = setOf("snack", "riegel", "energy ball", "energieball")
        if (snackKeywords.any { lowerText.contains(it) }) {
            categories.add("Snack")
        }

        // Meal prep detection
        if (lowerText.contains("meal prep") || lowerText.contains("mealprep") ||
            lowerText.contains("vorkochen")
        ) {
            categories.add("Meal Prep")
        }

        // Muscle building
        val muscleKeywords = setOf("muskelaufbau", "muscle", "bulking", "mass")
        if (muscleKeywords.any { lowerText.contains(it) }) {
            categories.add("Muskelaufbau")
        }

        // Weight loss
        val weightLossKeywords = setOf("abnehmen", "diät", "kalorienarm", "weight loss")
        if (weightLossKeywords.any { lowerText.contains(it) }) {
            categories.add("Abnehmen")
        }

        return categories.take(10).toList()
    }

    private fun suggestTags(
        ingredients: List<Ingredient>,
        text: String,
        prepTime: Int?
    ): List<String> {
        val tags = mutableSetOf<String>()
        val lowerText = text.lowercase()

        // Time-based tags
        if (prepTime != null && prepTime < 20) {
            tags.add("schnell")
        }
        if (prepTime != null && prepTime <= 30) {
            tags.add("unter 30 Minuten")
        }

        // Fitness-related tags
        if (lowerText.contains("fitness") || lowerText.contains("sport")) {
            tags.add("Fitness")
        }
        if (lowerText.contains("post-workout") || lowerText.contains("nach dem training")) {
            tags.add("Post-Workout")
        }
        if (lowerText.contains("pre-workout") || lowerText.contains("vor dem training")) {
            tags.add("Pre-Workout")
        }

        // Preparation method tags
        if (lowerText.contains("grillen") || lowerText.contains("gegrillt") || lowerText.contains("grill")) {
            tags.add("Grillen")
        }
        if (lowerText.contains("backen") || lowerText.contains("gebacken")) {
            tags.add("Backen")
        }
        if (lowerText.contains("roh") || lowerText.contains("raw")) {
            tags.add("Rohkost")
        }

        return tags.take(10).toList()
    }
}
