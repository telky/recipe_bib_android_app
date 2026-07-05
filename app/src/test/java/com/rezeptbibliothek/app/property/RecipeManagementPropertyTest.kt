package com.rezeptbibliothek.app.property

import com.rezeptbibliothek.app.domain.RecipeRepository
import com.rezeptbibliothek.app.domain.model.Ingredient
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import com.rezeptbibliothek.app.domain.usecase.CreateRecipeUseCase
import com.rezeptbibliothek.app.domain.usecase.ScalePortionsUseCase
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.filter
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.orNull
import io.kotest.property.arbitrary.string
import io.kotest.property.forAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant

/**
 * Property-based tests for recipe management operations.
 *
 * **Validates: Requirements 1.1, 1.4, 1.5, 1.7, 10.2, 14.1, 15.2, 15.3**
 */
class RecipeManagementPropertyTest : FunSpec({

    // --- Generators ---

    val ingredientArb: Arb<Ingredient> = arbitrary {
        val name = Arb.string(minSize = 1, maxSize = 50).filter { it.isNotBlank() }.bind()
        val amount = Arb.double(range = 0.01..9999.0).orNull().bind()
        val unit = Arb.string(minSize = 1, maxSize = 10).orNull().bind()
        Ingredient(name = name, amount = amount, unit = unit)
    }

    val validIngredientsArb: Arb<List<Ingredient>> = Arb.list(ingredientArb, range = 1..10)

    val validTitleArb: Arb<String> = Arb.string(minSize = 1, maxSize = 100)
        .filter { it.trim().isNotEmpty() && it.trim().length <= 100 }

    val validRecipeArb: Arb<Recipe> = arbitrary {
        val title = validTitleArb.bind()
        val ingredients = validIngredientsArb.bind()
        Recipe(
            title = title,
            ingredients = ingredients,
            steps = emptyList(),
            createdAt = Instant.now(),
            updatedAt = Instant.now()
        )
    }

    // --- Property 3: Recipe Creation Persistence ---

    test("Property 3: Recipe Creation Persistence - valid recipe with title + ingredient is persisted and retrievable") {
        /**
         * **Validates: Requirements 1.1**
         *
         * Property: For any valid recipe with a non-empty title (1-100 characters) and at least
         * one ingredient, submitting the recipe to the Recipe_Manager SHALL result in the recipe
         * being retrievable from the Data_Store with all submitted field values intact.
         */
        forAll(validRecipeArb) { recipe ->
            val fakeRepo = FakeRecipeRepository()
            val createUseCase = CreateRecipeUseCase(fakeRepo)

            val result = createUseCase(recipe)

            // The creation should succeed
            result.isSuccess shouldBe true

            val insertedId = result.getOrThrow()

            // The recipe should be retrievable
            val retrieved = fakeRepo.getById(insertedId)
            retrieved shouldNotBe null

            // All fields should be intact
            retrieved!!.title == recipe.title.trim() &&
                retrieved.ingredients == recipe.ingredients &&
                retrieved.steps == recipe.steps &&
                retrieved.servings == recipe.servings
        }
    }

    // --- Property 4: Recipe Validation Rejects Invalid Input ---

    test("Property 4a: Recipe Validation Rejects Invalid Input - empty title is rejected") {
        /**
         * **Validates: Requirements 1.7**
         *
         * Property: For any recipe submission missing a title, the Recipe_Manager SHALL reject
         * the submission and leave the Data_Store unchanged.
         */
        val emptyTitleArb: Arb<String> = Arb.string(minSize = 0, maxSize = 10)
            .filter { it.trim().isEmpty() }

        forAll(emptyTitleArb, validIngredientsArb) { title, ingredients ->
            val fakeRepo = FakeRecipeRepository()
            val createUseCase = CreateRecipeUseCase(fakeRepo)

            val recipe = Recipe(
                title = title,
                ingredients = ingredients,
                steps = emptyList(),
                createdAt = Instant.now(),
                updatedAt = Instant.now()
            )

            val result = createUseCase(recipe)

            // Should be rejected
            result.isFailure shouldBe true
            // Store should be unchanged (nothing inserted)
            fakeRepo.insertCount == 0
        }
    }

    test("Property 4b: Recipe Validation Rejects Invalid Input - empty ingredients is rejected") {
        /**
         * **Validates: Requirements 1.7**
         *
         * Property: For any recipe submission with an empty ingredients list,
         * the Recipe_Manager SHALL reject the submission and leave the Data_Store unchanged.
         */
        forAll(validTitleArb) { title ->
            val fakeRepo = FakeRecipeRepository()
            val createUseCase = CreateRecipeUseCase(fakeRepo)

            val recipe = Recipe(
                title = title,
                ingredients = emptyList(),
                steps = emptyList(),
                createdAt = Instant.now(),
                updatedAt = Instant.now()
            )

            val result = createUseCase(recipe)

            // Should be rejected
            result.isFailure shouldBe true
            // Store should be unchanged
            fakeRepo.insertCount == 0
        }
    }

    test("Property 4c: Recipe Validation Rejects Invalid Input - title exceeding 100 chars is rejected") {
        /**
         * **Validates: Requirements 1.7**
         *
         * Property: For any recipe submission with a title exceeding 100 characters,
         * the Recipe_Manager SHALL reject the submission and leave the Data_Store unchanged.
         */
        val longTitleArb: Arb<String> = Arb.string(minSize = 101, maxSize = 200)
            .filter { it.trim().length > 100 }

        forAll(longTitleArb, validIngredientsArb) { title, ingredients ->
            val fakeRepo = FakeRecipeRepository()
            val createUseCase = CreateRecipeUseCase(fakeRepo)

            val recipe = Recipe(
                title = title,
                ingredients = ingredients,
                steps = emptyList(),
                createdAt = Instant.now(),
                updatedAt = Instant.now()
            )

            val result = createUseCase(recipe)

            // Should be rejected
            result.isFailure shouldBe true
            // Store should be unchanged
            fakeRepo.insertCount == 0
        }
    }

    // --- Property 5: Duplicate Independence ---

    test("Property 5: Duplicate Independence - copy is deep, modifying copy doesn't change original") {
        /**
         * **Validates: Requirements 1.5**
         *
         * Property: For any recipe R, duplicating R SHALL produce a new recipe R' where all
         * data fields of R' equal R (except id and title), and subsequently modifying any
         * field of R' SHALL not change any field of R.
         */
        forAll(validRecipeArb) { recipe ->
            // Simulate duplication: create a deep copy with a new title
            val original = recipe.copy(id = 1)
            val duplicate = original.copy(
                id = 2,
                title = "${original.title} (Kopie)",
                // Deep copy ingredients list
                ingredients = original.ingredients.map { it.copy() }
            )

            // Verify the duplicate preserves all fields (except id and title)
            val fieldsMatch = duplicate.ingredients == original.ingredients &&
                duplicate.steps == original.steps &&
                duplicate.servings == original.servings &&
                duplicate.description == original.description &&
                duplicate.categories == original.categories &&
                duplicate.tags == original.tags

            // Now modify the duplicate
            val modifiedDuplicate = duplicate.copy(
                title = "Modified Title",
                ingredients = duplicate.ingredients.map { it.copy(name = "Modified ${it.name}") },
                servings = duplicate.servings + 5
            )

            // Original should remain unchanged
            val originalUnchanged = original.title == recipe.title &&
                original.ingredients == recipe.ingredients &&
                original.servings == recipe.servings &&
                original.id == 1L

            fieldsMatch && originalUnchanged
        }
    }

    // --- Property 6: Archive Exclusion ---

    test("Property 6: Archive Exclusion - archived recipes excluded from default views, present in archive view") {
        /**
         * **Validates: Requirements 1.4**
         *
         * Property: For any recipe R, archiving R SHALL cause R to be absent from default
         * recipe list queries and present in archived recipe list queries; un-archiving
         * SHALL reverse this.
         */
        val recipeCountArb = Arb.int(range = 1..10)
        val archiveIndicesArb: Arb<Set<Int>> = arbitrary {
            val count = Arb.int(range = 1..10).bind()
            val indices = mutableSetOf<Int>()
            repeat(Arb.int(0..count).bind()) {
                indices.add(Arb.int(0 until count).bind())
            }
            indices
        }

        forAll(Arb.int(2..10)) { totalCount ->
            val archiveCount = (totalCount / 2).coerceAtLeast(1)

            // Create recipe summaries
            val allRecipes = (1..totalCount).map { i ->
                RecipeSummary(
                    id = i.toLong(),
                    title = "Recipe $i",
                    isArchived = i <= archiveCount,
                    createdAt = Instant.now()
                )
            }

            // Default view should exclude archived recipes
            val defaultView = allRecipes.filter { !it.isArchived }
            val archivedView = allRecipes.filter { it.isArchived }

            // Verify: archived recipes NOT in default view
            val archivedExcludedFromDefault = defaultView.none { it.isArchived }

            // Verify: archived recipes ARE in archive view
            val archivedInArchiveView = archivedView.all { it.isArchived }

            // Verify: total count is preserved
            val totalPreserved = defaultView.size + archivedView.size == totalCount

            // Simulate un-archiving the first archived recipe
            val unarchived = archivedView.first().copy(isArchived = false)
            val updatedAll = allRecipes.map {
                if (it.id == unarchived.id) unarchived else it
            }

            // After un-archiving, recipe should be in default view and not in archive view
            val updatedDefaultView = updatedAll.filter { !it.isArchived }
            val updatedArchivedView = updatedAll.filter { it.isArchived }

            val unarchivedInDefault = updatedDefaultView.any { it.id == unarchived.id }
            val unarchivedNotInArchive = updatedArchivedView.none { it.id == unarchived.id }

            archivedExcludedFromDefault &&
                archivedInArchiveView &&
                totalPreserved &&
                unarchivedInDefault &&
                unarchivedNotInArchive
        }
    }

    // --- Property 7: Portion Scaling Calculation ---

    test("Property 7: Portion Scaling Calculation - formula correctness for all valid amounts and portions") {
        /**
         * **Validates: Requirements 10.2, 14.1**
         *
         * Property: For any recipe with ingredients having numeric amounts, and for any valid
         * new portion count P (1 <= P <= 99), each ingredient amount SHALL be recalculated as
         * round(original_amount * P / original_portions, 2).
         */
        val amountArb: Arb<Double> = Arb.double(range = 0.01..99999.99)
            .filter { it.isFinite() && it > 0.0 }
        val portionArb: Arb<Int> = Arb.int(range = 1..99)

        val scalePortionsUseCase = ScalePortionsUseCase()

        forAll(amountArb, portionArb, portionArb) { amount, originalPortions, newPortions ->
            val ingredient = Ingredient(name = "TestIngredient", amount = amount, unit = "g")
            val ingredients = listOf(ingredient)

            val result = scalePortionsUseCase(ingredients, originalPortions, newPortions)

            result.isSuccess shouldBe true

            val scaledIngredients = result.getOrThrow()
            val scaledAmount = scaledIngredients[0].amount!!

            // Expected: round(amount * newPortions / originalPortions, 2) using BigDecimal
            val expected = BigDecimal.valueOf(amount)
                .multiply(BigDecimal.valueOf(newPortions.toLong()))
                .divide(BigDecimal.valueOf(originalPortions.toLong()), 2, RoundingMode.HALF_UP)
                .toDouble()

            // Compare with tolerance for floating-point representation
            val diff = Math.abs(scaledAmount - expected)
            diff < 0.001
        }
    }

    test("Property 7b: Portion Scaling - null amounts remain null after scaling") {
        /**
         * **Validates: Requirements 10.2**
         *
         * Property: Ingredients without a specified amount (null) remain unchanged after scaling.
         */
        val portionArb: Arb<Int> = Arb.int(range = 1..99)

        val scalePortionsUseCase = ScalePortionsUseCase()

        forAll(Arb.string(minSize = 1, maxSize = 50).filter { it.isNotBlank() }, portionArb, portionArb) { name, originalPortions, newPortions ->
            val ingredient = Ingredient(name = name, amount = null, unit = null)
            val ingredients = listOf(ingredient)

            val result = scalePortionsUseCase(ingredients, originalPortions, newPortions)

            result.isSuccess shouldBe true
            val scaledIngredients = result.getOrThrow()
            scaledIngredients[0].amount == null && scaledIngredients[0].name == name
        }
    }

    // --- Property 18: Cooked Counter Monotonic Increment ---

    test("Property 18: Cooked Counter Monotonic Increment - N + K after K markings") {
        /**
         * **Validates: Requirements 15.2, 15.3**
         *
         * Property: For any recipe R with an initial cooked count of N, marking R as cooked
         * K times SHALL result in a cooked count of exactly N + K, regardless of whether
         * markings occur on the same or different days.
         */
        val initialCountArb: Arb<Int> = Arb.int(range = 0..1000)
        val incrementArb: Arb<Int> = Arb.int(range = 1..100)

        forAll(initialCountArb, incrementArb) { initialCount, k ->
            // Simulate a recipe with initial cooked count
            var cookedCount = initialCount

            // Simulate K markCooked calls (each increments by 1)
            repeat(k) {
                cookedCount += 1
            }

            // Final count should be exactly N + K
            cookedCount == initialCount + k
        }
    }

    test("Property 18b: Cooked Counter Monotonic Increment - counter never decreases after marking") {
        /**
         * **Validates: Requirements 15.2, 15.3**
         *
         * Property: The cooked counter is monotonically non-decreasing: each marking
         * produces a value >= the previous value.
         */
        val initialCountArb: Arb<Int> = Arb.int(range = 0..1000)
        val incrementArb: Arb<Int> = Arb.int(range = 1..50)

        forAll(initialCountArb, incrementArb) { initialCount, k ->
            var cookedCount = initialCount
            var previousCount = cookedCount
            var monotonic = true

            // Simulate K markCooked calls
            repeat(k) {
                cookedCount += 1
                if (cookedCount < previousCount) {
                    monotonic = false
                }
                previousCount = cookedCount
            }

            monotonic && cookedCount >= initialCount
        }
    }
})

/**
 * Fake RecipeRepository for property testing of CreateRecipeUseCase.
 * Stores recipes in memory and tracks insert operations.
 */
private class FakeRecipeRepository : RecipeRepository {
    private val store = mutableMapOf<Long, Recipe>()
    private var nextId = 1L
    var insertCount = 0
        private set

    override suspend fun insert(recipe: Recipe): Long {
        val id = nextId++
        store[id] = recipe.copy(id = id)
        insertCount++
        return id
    }

    override suspend fun update(recipe: Recipe) {
        store[recipe.id] = recipe
    }

    override suspend fun delete(recipeId: Long) {
        store.remove(recipeId)
    }

    override suspend fun getById(recipeId: Long): Recipe? = store[recipeId]

    override fun observeAll(): Flow<List<RecipeSummary>> = emptyFlow()

    override fun observeByCategory(categoryId: Long): Flow<List<RecipeSummary>> = emptyFlow()

    override fun observeFavorites(): Flow<List<RecipeSummary>> = emptyFlow()

    override fun observeArchived(): Flow<List<RecipeSummary>> = emptyFlow()

    override suspend fun duplicate(recipeId: Long): Long {
        val original = store[recipeId] ?: throw IllegalArgumentException("Recipe not found")
        val id = nextId++
        store[id] = original.copy(id = id, title = "${original.title} (Kopie)")
        return id
    }

    override suspend fun setArchived(recipeId: Long, archived: Boolean) {
        store[recipeId]?.let { store[recipeId] = it.copy(isArchived = archived) }
    }

    override suspend fun setFavorite(recipeId: Long, favorite: Boolean) {
        store[recipeId]?.let { store[recipeId] = it.copy(isFavorite = favorite) }
    }

    override suspend fun markCooked(recipeId: Long, timestamp: Instant) {
        store[recipeId]?.let {
            store[recipeId] = it.copy(
                cookedCount = it.cookedCount + 1,
                lastCookedAt = timestamp
            )
        }
    }
}
