package com.rezeptbibliothek.app.property

import com.rezeptbibliothek.app.data.local.dao.IngredientDao
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.ShoppingItemDao
import com.rezeptbibliothek.app.data.local.entity.IngredientEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeCategoryEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeTagEntity
import com.rezeptbibliothek.app.data.local.entity.ShoppingItemEntity
import com.rezeptbibliothek.app.data.repository.ShoppingListManagerImpl
import com.rezeptbibliothek.app.domain.model.ShoppingItem
import io.kotest.core.spec.style.FunSpec
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.boolean
import io.kotest.property.arbitrary.double
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.of
import io.kotest.property.forAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first

/**
 * Property-based tests for shopping list ingredient merging and purchased ordering.
 *
 * **Validates: Requirements 13.2, 13.4, 13.5**
 */
class ShoppingListPropertyTest : FunSpec({

    // --- Generators ---

    val ingredientNameArb: Arb<String> = Arb.element(
        listOf(
            "Mehl", "Zucker", "Butter", "Milch", "Eier", "Salz", "Pfeffer",
            "Olivenöl", "Knoblauch", "Zwiebel", "Tomaten", "Kartoffeln",
            "Reis", "Nudeln", "Hähnchenbrust", "Hackfleisch", "Sahne",
            "Käse", "Paprika", "Karotten", "Brokkoli", "Spinat"
        )
    )

    val unitArb: Arb<String?> = Arb.of("g", "kg", "ml", "l", "EL", "TL", "Stück", "Prise", null)

    val amountArb: Arb<Double> = Arb.double(min = 0.1, max = 9999.0)
        .map { (it * 100).toLong() / 100.0 } // round to 2 decimal places

    val purchasedArb: Arb<Boolean> = Arb.boolean()

    // Generator for a single ingredient to be added (simulates a recipe ingredient)
    data class TestIngredient(val name: String, val amount: Double, val unit: String?)

    val testIngredientArb: Arb<TestIngredient> = arbitrary {
        TestIngredient(
            name = ingredientNameArb.bind(),
            amount = amountArb.bind(),
            unit = unitArb.bind()
        )
    }

    val ingredientListArb: Arb<List<TestIngredient>> = Arb.list(testIngredientArb, range = 1..10)

    // Generator for shopping items with purchased status
    data class TestShoppingItem(
        val name: String,
        val amount: Double,
        val unit: String?,
        val isPurchased: Boolean
    )

    val testShoppingItemArb: Arb<TestShoppingItem> = arbitrary {
        TestShoppingItem(
            name = ingredientNameArb.bind(),
            amount = amountArb.bind(),
            unit = unitArb.bind(),
            isPurchased = purchasedArb.bind()
        )
    }

    val shoppingItemListArb: Arb<List<TestShoppingItem>> = Arb.list(testShoppingItemArb, range = 2..15)

    // --- Property 12: Shopping List Ingredient Merging ---

    test("Property 12: Shopping List Ingredient Merging - same name+unit are summed, different unit remain separate") {
        /**
         * **Validates: Requirements 13.2, 13.5**
         *
         * Property: For any set of ingredients added to the shopping list, ingredients sharing
         * the same name AND same unit SHALL be merged into a single entry with summed amounts,
         * while ingredients sharing the same name but DIFFERENT units SHALL remain as separate entries.
         */
        forAll(ingredientListArb, Arb.int(1..10)) { ingredients, portionCount ->
            val fakeShoppingItemDao = FakeShoppingItemDao()
            val fakeRecipeDao = FakeRecipeDao()
            val fakeIngredientDao = FakeIngredientDao()
            val manager = ShoppingListManagerImpl(fakeShoppingItemDao, fakeRecipeDao, fakeIngredientDao)

            // Set up a recipe with the generated ingredients
            val recipeId = 1L
            val servings = 4
            val recipe = createTestRecipe(id = recipeId, servings = servings)
            fakeRecipeDao.recipes[recipeId] = recipe
            fakeIngredientDao.ingredientsByRecipe[recipeId] = ingredients.mapIndexed { index, ing ->
                IngredientEntity(
                    id = index.toLong() + 1,
                    recipeId = recipeId,
                    name = ing.name,
                    amount = ing.amount,
                    unit = ing.unit,
                    sortOrder = index
                )
            }

            // Execute the add
            kotlinx.coroutines.test.runTest {
                manager.addRecipeIngredients(recipeId, portionCount)
            }

            val resultItems = fakeShoppingItemDao.items

            // Group ingredients by (name case-insensitive, unit) to determine expected behavior
            val groupedByNameAndUnit = ingredients.groupBy { Pair(it.name.lowercase(), it.unit) }

            // For each unique (name, unit) pair, there should be exactly ONE entry
            val allGroupsHaveOneEntry = groupedByNameAndUnit.all { (key, _) ->
                val matchingItems = resultItems.filter {
                    it.ingredientName.lowercase() == key.first && it.unit == key.second
                }
                matchingItems.size == 1
            }

            // For each merged group, the amount should equal the sum of scaled amounts
            val allAmountsCorrect = groupedByNameAndUnit.all { (key, groupIngredients) ->
                val expectedSum = groupIngredients.sumOf { ing ->
                    ing.amount * portionCount / servings
                }
                val actualItem = resultItems.first {
                    it.ingredientName.lowercase() == key.first && it.unit == key.second
                }
                kotlin.math.abs(actualItem.amount - expectedSum) < 0.0001
            }

            // Same name but different unit should be separate entries
            val nameGroups = ingredients.groupBy { it.name.lowercase() }
            val differentUnitsAreSeparate = nameGroups.all { (name, ingredientsForName) ->
                val distinctUnits = ingredientsForName.map { it.unit }.distinct()
                val itemsForName = resultItems.filter { it.ingredientName.lowercase() == name }
                itemsForName.size == distinctUnits.size
            }

            allGroupsHaveOneEntry && allAmountsCorrect && differentUnitsAreSeparate
        }
    }

    test("Property 12b: Shopping List Ingredient Merging - adding to existing items merges correctly") {
        /**
         * **Validates: Requirements 13.2**
         *
         * Property: When adding ingredients that match existing shopping list items (same name + unit),
         * the amounts are summed rather than creating duplicate entries.
         */
        forAll(testIngredientArb, amountArb, Arb.int(1..8)) { ingredient, existingAmount, portionCount ->
            val fakeShoppingItemDao = FakeShoppingItemDao()
            val fakeRecipeDao = FakeRecipeDao()
            val fakeIngredientDao = FakeIngredientDao()
            val manager = ShoppingListManagerImpl(fakeShoppingItemDao, fakeRecipeDao, fakeIngredientDao)

            // Pre-populate with an existing item
            fakeShoppingItemDao.items.add(
                ShoppingItemEntity(
                    id = 1L,
                    ingredientName = ingredient.name,
                    amount = existingAmount,
                    unit = ingredient.unit,
                    isPurchased = false,
                    sourceRecipeId = 99L
                )
            )

            val recipeId = 2L
            val servings = 2
            val recipe = createTestRecipe(id = recipeId, servings = servings)
            fakeRecipeDao.recipes[recipeId] = recipe
            fakeIngredientDao.ingredientsByRecipe[recipeId] = listOf(
                IngredientEntity(
                    id = 10,
                    recipeId = recipeId,
                    name = ingredient.name,
                    amount = ingredient.amount,
                    unit = ingredient.unit,
                    sortOrder = 0
                )
            )

            kotlinx.coroutines.test.runTest {
                manager.addRecipeIngredients(recipeId, portionCount)
            }

            val resultItems = fakeShoppingItemDao.items.filter {
                it.ingredientName.lowercase() == ingredient.name.lowercase() && it.unit == ingredient.unit
            }

            val scaledAmount = ingredient.amount * portionCount / servings
            val expectedTotal = existingAmount + scaledAmount

            // Should be merged into one entry with summed amount
            resultItems.size == 1 && kotlin.math.abs(resultItems[0].amount - expectedTotal) < 0.0001
        }
    }

    // --- Property 13: Shopping List Purchased Ordering ---

    test("Property 13: Shopping List Purchased Ordering - all purchased items after all unpurchased items") {
        /**
         * **Validates: Requirements 13.4**
         *
         * Property: For any shopping list with items marked as purchased and items not yet purchased,
         * ALL purchased items SHALL appear after ALL unpurchased items in the displayed list.
         * The DAO orders by: isPurchased ASC (false=0 first), then ingredientName ASC.
         */
        forAll(shoppingItemListArb) { testItems ->
            val fakeShoppingItemDao = FakeShoppingItemDao()
            val fakeRecipeDao = FakeRecipeDao()
            val fakeIngredientDao = FakeIngredientDao()
            val manager = ShoppingListManagerImpl(fakeShoppingItemDao, fakeRecipeDao, fakeIngredientDao)

            // Populate the shopping list with items having various purchased states
            testItems.forEachIndexed { index, item ->
                fakeShoppingItemDao.items.add(
                    ShoppingItemEntity(
                        id = index.toLong() + 1,
                        ingredientName = item.name,
                        amount = item.amount,
                        unit = item.unit,
                        isPurchased = item.isPurchased,
                        sourceRecipeId = 1L
                    )
                )
            }
            fakeShoppingItemDao.emitItems()

            var result: List<ShoppingItem> = emptyList()
            kotlinx.coroutines.test.runTest {
                result = manager.observeShoppingList().first()
            }

            // Verify: all purchased items appear AFTER all unpurchased items
            val firstPurchasedIndex = result.indexOfFirst { it.isPurchased }
            val lastUnpurchasedIndex = result.indexOfLast { !it.isPurchased }

            if (firstPurchasedIndex == -1 || lastUnpurchasedIndex == -1) {
                // All items are either all purchased or all unpurchased — trivially valid
                true
            } else {
                // The first purchased item must come after the last unpurchased item
                firstPurchasedIndex > lastUnpurchasedIndex
            }
        }
    }

    test("Property 13b: Shopping List Purchased Ordering - within groups, items are alphabetically ordered") {
        /**
         * **Validates: Requirements 13.4**
         *
         * Property: Within the unpurchased group and within the purchased group,
         * items are ordered alphabetically by ingredient name (ASC).
         */
        forAll(shoppingItemListArb) { testItems ->
            val fakeShoppingItemDao = FakeShoppingItemDao()
            val fakeRecipeDao = FakeRecipeDao()
            val fakeIngredientDao = FakeIngredientDao()
            val manager = ShoppingListManagerImpl(fakeShoppingItemDao, fakeRecipeDao, fakeIngredientDao)

            // Populate the shopping list
            testItems.forEachIndexed { index, item ->
                fakeShoppingItemDao.items.add(
                    ShoppingItemEntity(
                        id = index.toLong() + 1,
                        ingredientName = item.name,
                        amount = item.amount,
                        unit = item.unit,
                        isPurchased = item.isPurchased,
                        sourceRecipeId = 1L
                    )
                )
            }
            fakeShoppingItemDao.emitItems()

            var result: List<ShoppingItem> = emptyList()
            kotlinx.coroutines.test.runTest {
                result = manager.observeShoppingList().first()
            }

            // Within the unpurchased group, names should be alphabetically sorted
            val unpurchased = result.filter { !it.isPurchased }
            val unpurchasedSorted = unpurchased.zipWithNext().all { (a, b) ->
                a.ingredientName <= b.ingredientName
            }

            // Within the purchased group, names should be alphabetically sorted
            val purchased = result.filter { it.isPurchased }
            val purchasedSorted = purchased.zipWithNext().all { (a, b) ->
                a.ingredientName <= b.ingredientName
            }

            unpurchasedSorted && purchasedSorted
        }
    }
}) {
    companion object {
        fun createTestRecipe(id: Long, servings: Int): RecipeEntity {
            return RecipeEntity(
                id = id,
                title = "Test Recipe",
                description = null,
                servings = servings,
                prepTimeMinutes = null,
                cookTimeMinutes = null,
                difficulty = null,
                caloriesKcal = null,
                proteinGrams = null,
                fatGrams = null,
                carbsGrams = null,
                titleImageRef = null,
                source = null,
                isFavorite = false,
                isArchived = false,
                cookedCount = 0,
                lastCookedAt = null,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        }
    }
}

// --- Fake DAOs (same pattern as ShoppingListManagerImplTest) ---

private class FakeShoppingItemDao : ShoppingItemDao {
    val items = mutableListOf<ShoppingItemEntity>()
    private val flow = MutableStateFlow<List<ShoppingItemEntity>>(emptyList())
    private var nextId = 100L

    fun emitItems() {
        flow.value = items.sortedWith(compareBy({ it.isPurchased }, { it.ingredientName }))
    }

    override suspend fun insert(item: ShoppingItemEntity): Long {
        val newItem = if (item.id == 0L) item.copy(id = nextId++) else item
        items.add(newItem)
        emitItems()
        return newItem.id
    }

    override suspend fun insertAll(items: List<ShoppingItemEntity>) {
        items.forEach { insert(it) }
    }

    override fun getAll(): Flow<List<ShoppingItemEntity>> {
        emitItems()
        return flow
    }

    override suspend fun getByNameAndUnit(name: String, unit: String?): ShoppingItemEntity? {
        return items.find {
            it.ingredientName.equals(name, ignoreCase = true) && it.unit == unit
        }
    }

    override suspend fun updateAmount(itemId: Long, newAmount: Double) {
        val index = items.indexOfFirst { it.id == itemId }
        if (index >= 0) {
            items[index] = items[index].copy(amount = newAmount)
        }
        emitItems()
    }

    override suspend fun delete(itemId: Long) {
        items.removeAll { it.id == itemId }
        emitItems()
    }

    override suspend fun clearAll() {
        items.clear()
        emitItems()
    }

    override suspend fun markPurchased(itemId: Long, purchased: Boolean) {
        val index = items.indexOfFirst { it.id == itemId }
        if (index >= 0) {
            items[index] = items[index].copy(isPurchased = purchased)
        }
        emitItems()
    }
}

private class FakeRecipeDao : RecipeDao {
    val recipes = mutableMapOf<Long, RecipeEntity>()

    override suspend fun insertRecipe(entity: RecipeEntity): Long {
        recipes[entity.id] = entity
        return entity.id
    }

    override suspend fun updateRecipe(entity: RecipeEntity) {
        recipes[entity.id] = entity
    }

    override suspend fun deleteRecipe(recipeId: Long) {
        recipes.remove(recipeId)
    }

    override suspend fun getRecipeById(recipeId: Long): RecipeEntity? = recipes[recipeId]

    override fun observeAllRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
    override fun observeFavoriteRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
    override fun observeArchivedRecipes(): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())

    override suspend fun setArchived(recipeId: Long, archived: Boolean, updatedAt: Long) {}
    override suspend fun setFavorite(recipeId: Long, favorite: Boolean, updatedAt: Long) {}
    override suspend fun updateTitleImageRef(recipeId: Long, titleImageRef: String?, updatedAt: Long) {}
    override suspend fun incrementCookedCount(recipeId: Long, updatedAt: Long) {}
    override suspend fun updateLastCookedAt(recipeId: Long, timestamp: Long, updatedAt: Long) {}

    override fun observeRecipesByCategory(categoryId: Long): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
    override fun getRecentlyAdded(limit: Int): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
    override fun getRecentlyCooked(limit: Int): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())
    override fun getMostCooked(limit: Int): Flow<List<RecipeEntity>> = MutableStateFlow(emptyList())

    override suspend fun insertRecipeCategory(entity: RecipeCategoryEntity) {}
    override suspend fun deleteRecipeCategories(recipeId: Long) {}
    override suspend fun deleteRecipesForCategory(categoryId: Long) {}
    override suspend fun insertRecipeTag(entity: RecipeTagEntity) {}
    override suspend fun deleteRecipeTags(recipeId: Long) {}
    override suspend fun deleteRecipesForTag(tagId: Long) {}

    override suspend fun insertRecipeWithCategories(recipe: RecipeEntity, categoryIds: List<Long>): Long = recipe.id
    override suspend fun insertRecipeWithTags(recipe: RecipeEntity, tagIds: List<Long>): Long = recipe.id
    override suspend fun replaceRecipeCategories(recipeId: Long, categoryIds: List<Long>) {}
    override suspend fun replaceRecipeTags(recipeId: Long, tagIds: List<Long>) {}
}

private class FakeIngredientDao : IngredientDao {
    val ingredientsByRecipe = mutableMapOf<Long, List<IngredientEntity>>()

    override suspend fun insertAll(ingredients: List<IngredientEntity>) {
        ingredients.groupBy { it.recipeId }.forEach { (recipeId, list) ->
            ingredientsByRecipe[recipeId] = (ingredientsByRecipe[recipeId] ?: emptyList()) + list
        }
    }

    override suspend fun getByRecipeId(recipeId: Long): List<IngredientEntity> {
        return ingredientsByRecipe[recipeId] ?: emptyList()
    }

    override suspend fun deleteByRecipeId(recipeId: Long) {
        ingredientsByRecipe.remove(recipeId)
    }
}
