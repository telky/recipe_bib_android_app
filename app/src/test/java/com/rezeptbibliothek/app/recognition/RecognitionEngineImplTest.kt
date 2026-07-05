package com.rezeptbibliothek.app.recognition

import com.rezeptbibliothek.app.domain.ai.NoOpAIService
import com.rezeptbibliothek.app.domain.model.Difficulty
import com.rezeptbibliothek.app.domain.model.RecognitionResult
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class RecognitionEngineImplTest {

    private lateinit var engine: RecognitionEngineImpl

    @BeforeEach
    fun setup() {
        engine = RecognitionEngineImpl(NoOpAIService())
    }

    @Nested
    inner class MinimumContentCheck {
        @Test
        fun `rejects empty input`() = runTest {
            val result = engine.recognize("")
            assertTrue(result is RecognitionResult.Error)
        }

        @Test
        fun `rejects single word`() = runTest {
            val result = engine.recognize("Hallo")
            assertTrue(result is RecognitionResult.Error)
        }

        @Test
        fun `rejects two words`() = runTest {
            val result = engine.recognize("Hallo Welt")
            assertTrue(result is RecognitionResult.Error)
        }

        @Test
        fun `accepts three words`() = runTest {
            val result = engine.recognize("Einfacher Nudel Salat")
            assertTrue(result is RecognitionResult.Success)
        }

        @Test
        fun `rejects whitespace only`() = runTest {
            val result = engine.recognize("   \n\t  ")
            assertTrue(result is RecognitionResult.Error)
        }
    }

    @Nested
    inner class TitleExtraction {
        @Test
        fun `extracts first non-empty line as title`() = runTest {
            val result = engine.recognize("Protein Pancakes\n\nZutaten:\n200g Haferflocken")
            val success = result as RecognitionResult.Success
            assertEquals("Protein Pancakes", success.title)
        }

        @Test
        fun `skips leading blank lines`() = runTest {
            val result = engine.recognize("\n\nMein Rezept ist gut")
            val success = result as RecognitionResult.Success
            assertEquals("Mein Rezept ist gut", success.title)
        }

        @Test
        fun `truncates title to 200 characters`() = runTest {
            val longTitle = "A".repeat(250) + " extra words here"
            val result = engine.recognize(longTitle)
            val success = result as RecognitionResult.Success
            assertEquals(200, success.title?.length)
        }
    }

    @Nested
    inner class FractionHandling {
        @Test
        fun `parses simple fraction 1 over 2`() = runTest {
            val result = engine.recognize("""
                Salat Rezept
                
                Zutaten:
                1/2 TL Salz
                
                Zubereitung:
                Alles mischen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            val salt = success.ingredients.find { it.name == "Salz" }
            assertNotNull(salt)
            assertEquals(0.5, salt!!.amount)
            assertEquals("TL", salt.unit)
        }

        @Test
        fun `parses mixed number 1 and 1 over 2`() = runTest {
            val result = engine.recognize("""
                Kuchen Rezept
                
                Zutaten:
                1 1/2 EL Zucker
                
                Zubereitung:
                Alles mischen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            val sugar = success.ingredients.find { it.name == "Zucker" }
            assertNotNull(sugar)
            assertEquals(1.5, sugar!!.amount)
            assertEquals("EL", sugar.unit)
        }

        @Test
        fun `parses unicode fraction half`() = runTest {
            val result = engine.recognize("""
                Smoothie Rezept
                
                Zutaten:
                ½ l Milch
                
                Zubereitung:
                Alles mixen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            val milk = success.ingredients.find { it.name == "Milch" }
            assertNotNull(milk)
            assertEquals(0.5, milk!!.amount)
            assertEquals("l", milk.unit)
        }

        @Test
        fun `parses fraction 3 over 4`() = runTest {
            val result = engine.recognize("""
                Einfaches Rezept
                
                Zutaten:
                3/4 TL Pfeffer
                
                Zubereitung:
                Würzen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            val pepper = success.ingredients.find { it.name == "Pfeffer" }
            assertNotNull(pepper)
            assertEquals(0.75, pepper!!.amount)
        }
    }

    @Nested
    inner class SectionDetection {
        @Test
        fun `detects Zutaten section`() = runTest {
            val result = engine.recognize("""
                Pasta Carbonara
                
                Zutaten:
                200 g Spaghetti
                100 g Speck
                
                Zubereitung:
                Nudeln kochen
                Speck anbraten
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertEquals(2, success.ingredients.size)
            assertEquals(2, success.steps.size)
        }

        @Test
        fun `detects steps after Zubereitung header`() = runTest {
            val result = engine.recognize("""
                Rührei Rezept
                
                Zutaten:
                3 Stück Eier
                1 Prise Salz
                
                Zubereitung:
                Eier aufschlagen
                Mit Salz würzen
                In der Pfanne braten
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertEquals(3, success.steps.size)
            assertEquals("Eier aufschlagen", success.steps[0])
        }

        @Test
        fun `detects numbered steps without section header`() = runTest {
            val result = engine.recognize("""
                Einfacher Salat
                Ein frischer Sommersalat
                1. Salat waschen
                2. Tomaten schneiden
                3. Alles vermischen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertEquals(3, success.steps.size)
            assertEquals("Salat waschen", success.steps[0])
            assertEquals("Tomaten schneiden", success.steps[1])
        }
    }

    @Nested
    inner class IngredientFormats {
        @Test
        fun `parses amount unit name format`() = runTest {
            val result = engine.recognize("""
                Test Rezept
                
                Zutaten:
                250 g Mehl
                500 ml Wasser
                2 EL Olivenöl
                
                Zubereitung:
                Alles mischen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertEquals(3, success.ingredients.size)
            
            val mehl = success.ingredients[0]
            assertEquals("Mehl", mehl.name)
            assertEquals(250.0, mehl.amount)
            assertEquals("g", mehl.unit)

            val wasser = success.ingredients[1]
            assertEquals("Wasser", wasser.name)
            assertEquals(500.0, wasser.amount)
            assertEquals("ml", wasser.unit)
        }

        @Test
        fun `parses ingredient with decimal amount`() = runTest {
            val result = engine.recognize("""
                Fitness Bowl
                
                Zutaten:
                2,5 kg Kartoffeln
                
                Zubereitung:
                Kochen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            val kartoffeln = success.ingredients.find { it.name == "Kartoffeln" }
            assertNotNull(kartoffeln)
            assertEquals(2.5, kartoffeln!!.amount)
            assertEquals("kg", kartoffeln.unit)
        }

        @Test
        fun `parses ingredient with Prise unit`() = runTest {
            val result = engine.recognize("""
                Suppe Rezept
                
                Zutaten:
                1 Prise Muskatnuss
                
                Zubereitung:
                Kochen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            val muskat = success.ingredients.find { it.name == "Muskatnuss" }
            assertNotNull(muskat)
            assertEquals(1.0, muskat!!.amount)
            assertEquals("Prise", muskat.unit)
        }
    }

    @Nested
    inner class MetadataExtraction {
        @Test
        fun `extracts servings`() = runTest {
            val result = engine.recognize("""
                Nudelsalat
                für 4 Portionen
                Zutaten:
                500 g Nudeln
                Zubereitung:
                Nudeln kochen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertEquals(4, success.servings)
        }

        @Test
        fun `extracts prep time`() = runTest {
            val result = engine.recognize("""
                Schnelles Gericht
                Zubereitungszeit: 15 Min
                Zutaten:
                200 g Reis
                Zubereitung:
                Reis kochen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertEquals(15, success.prepTimeMinutes)
        }

        @Test
        fun `extracts cook time`() = runTest {
            val result = engine.recognize("""
                Braten Rezept
                Kochzeit: 45 Minuten
                Zutaten:
                1 kg Fleisch
                Zubereitung:
                Braten
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertEquals(45, success.cookTimeMinutes)
        }

        @Test
        fun `extracts difficulty easy`() = runTest {
            val result = engine.recognize("""
                Anfänger Rezept
                Schwierigkeit: einfach
                Zutaten:
                100 g Butter
                Zubereitung:
                Schmelzen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertEquals(Difficulty.EASY, success.difficulty)
        }

        @Test
        fun `extracts difficulty hard`() = runTest {
            val result = engine.recognize("""
                Profi Rezept
                Schwierigkeit: schwer
                Zutaten:
                500 g Mehl
                Zubereitung:
                Kneten
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertEquals(Difficulty.HARD, success.difficulty)
        }

        @Test
        fun `extracts nutrition values`() = runTest {
            val result = engine.recognize("""
                Fitness Shake
                Zutaten:
                300 ml Milch
                Zubereitung:
                Mixen
                Nährwerte:
                Kalorien: 350 kcal
                Protein: 25 g
                Fett: 12 g
                Kohlenhydrate: 30 g
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertNotNull(success.nutrition)
            assertEquals(350.0, success.nutrition!!.caloriesKcal)
            assertEquals(25.0, success.nutrition!!.proteinGrams)
            assertEquals(12.0, success.nutrition!!.fatGrams)
            assertEquals(30.0, success.nutrition!!.carbsGrams)
        }
    }

    @Nested
    inner class CategoryAndTagSuggestion {
        @Test
        fun `suggests High Protein for chicken recipe`() = runTest {
            val result = engine.recognize("""
                Hähnchen Bowl
                Zutaten:
                500 g Hähnchenbrust
                200 g Reis
                Zubereitung:
                Hähnchen grillen
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertTrue(success.suggestedCategories.contains("High Protein"))
        }

        @Test
        fun `suggests Vegan for tofu recipe`() = runTest {
            val result = engine.recognize("""
                Tofu Stir Fry
                Zutaten:
                400 g Tofu
                200 g Gemüse
                Zubereitung:
                Tofu anbraten
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertTrue(success.suggestedCategories.contains("Vegan"))
            assertTrue(success.suggestedCategories.contains("Vegetarisch"))
        }

        @Test
        fun `suggests schnell tag for short prep time`() = runTest {
            val result = engine.recognize("""
                Schneller Snack
                Zubereitungszeit: 10 Min
                Zutaten:
                100 g Quark
                Zubereitung:
                Anrühren
            """.trimIndent())
            val success = result as RecognitionResult.Success
            assertTrue(success.suggestedTags.contains("schnell"))
        }
    }

    @Nested
    inner class FullGermanRecipe {
        @Test
        fun `parses complete German recipe`() = runTest {
            val recipe = """
                Protein-Pfannkuchen
                Einfache, proteinreiche Pfannkuchen für nach dem Training.
                für 2 Portionen
                Zubereitungszeit: 15 Min
                Kochzeit: 10 Minuten
                Schwierigkeit: einfach
                
                Zutaten:
                200 g Haferflocken
                4 Stück Eier
                250 ml Milch
                1/2 TL Backpulver
                1 Prise Salz
                
                Zubereitung:
                Alle Zutaten in einen Mixer geben
                Zu einem glatten Teig mixen
                In einer Pfanne goldbraun backen
                
                Nährwerte:
                Kalorien: 450 kcal
                Protein: 35 g
                Fett: 15 g
                Kohlenhydrate: 45 g
            """.trimIndent()

            val result = engine.recognize(recipe)
            val success = result as RecognitionResult.Success

            assertEquals("Protein-Pfannkuchen", success.title)
            assertNotNull(success.description)
            assertTrue(success.description!!.contains("proteinreiche"))
            assertEquals(5, success.ingredients.size)
            assertEquals(3, success.steps.size)
            assertEquals(2, success.servings)
            assertEquals(15, success.prepTimeMinutes)
            assertEquals(10, success.cookTimeMinutes)
            assertEquals(Difficulty.EASY, success.difficulty)
            assertNotNull(success.nutrition)
            assertEquals(450.0, success.nutrition!!.caloriesKcal)
            assertEquals(35.0, success.nutrition!!.proteinGrams)
            assertTrue(success.suggestedCategories.contains("High Protein"))
            assertTrue(success.suggestedTags.contains("schnell"))
        }
    }
}
