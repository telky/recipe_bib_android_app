package com.rezeptbibliothek.app.property

import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.data.local.entity.TagEntity
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.filter
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map
import io.kotest.property.arbitrary.string
import io.kotest.property.forAll

/**
 * Property-based tests for category and tag management operations.
 *
 * **Validates: Requirements 4.4, 4.6, 5.4, 5.6**
 */
class CategoryTagPropertyTest : FunSpec({

    // --- Generators ---

    /** Generates valid category/tag names (1-30 chars, non-blank after trim). */
    val validNameArb: Arb<String> = Arb.string(minSize = 1, maxSize = 30)
        .filter { it.trim().isNotEmpty() && it.trim().length <= 30 }
        .map { it.trim() }

    /** Generates a pair of names that differ only in casing. */
    val caseDifferingPairArb: Arb<Pair<String, String>> = arbitrary {
        val baseName = validNameArb.bind()
        // Create a different-cased version by toggling the case of each character
        val altCased = baseName.map { c ->
            if (c.isUpperCase()) c.lowercaseChar()
            else if (c.isLowerCase()) c.uppercaseChar()
            else c
        }.joinToString("")
        // Ensure they actually differ in casing (at least have an alphabetic character)
        if (altCased.lowercase() == baseName.lowercase() && altCased != baseName) {
            Pair(baseName, altCased)
        } else {
            // Fallback: just use upper/lower of baseName
            Pair(baseName.lowercase(), baseName.uppercase())
        }
    }

    /** Generates a count of recipes to assign to a category (1-20). */
    val recipeCountArb: Arb<Int> = Arb.int(range = 1..20)

    /** Generates valid tag names for autocomplete testing (1-50 chars). */
    val validTagNameArb: Arb<String> = Arb.string(minSize = 1, maxSize = 50)
        .filter { it.trim().isNotEmpty() && it.trim().length <= 50 }
        .map { it.trim() }

    /** Generates a set of tag names (3-15 unique tags). */
    val tagSetArb: Arb<List<String>> = Arb.list(validTagNameArb, range = 3..15)
        .map { names -> names.distinctBy { it.lowercase() } }
        .filter { it.size >= 3 }

    // --- Property 14: Category Case-Insensitive Uniqueness ---

    test("Property 14: Category Case-Insensitive Uniqueness - duplicate name (case-insensitive) is rejected") {
        /**
         * **Validates: Requirements 4.4**
         *
         * Property: For any category name N, attempting to create a custom category with
         * a name that matches an existing category name when compared case-insensitively
         * SHALL be rejected.
         */
        forAll(caseDifferingPairArb) { (name1, name2) ->
            val fakeCategoryRepo = FakeCategoryRepository()

            // Create the first category - should succeed
            val result1 = fakeCategoryRepo.create(name1)
            result1.isSuccess shouldBe true

            // Attempt to create a second category with a name that differs only in casing
            val result2 = fakeCategoryRepo.create(name2)

            // The second creation should be rejected since it matches case-insensitively
            result2.isFailure
        }
    }

    test("Property 14b: Category Case-Insensitive Uniqueness - exact same name is also rejected") {
        /**
         * **Validates: Requirements 4.4**
         *
         * Property: Creating a category with the exact same name as an existing category
         * SHALL be rejected.
         */
        forAll(validNameArb) { name ->
            val fakeCategoryRepo = FakeCategoryRepository()

            val result1 = fakeCategoryRepo.create(name)
            result1.isSuccess shouldBe true

            val result2 = fakeCategoryRepo.create(name)
            result2.isFailure
        }
    }

    // --- Property 15: Category Deletion Cascade ---

    test("Property 15: Category Deletion Cascade - deleting category removes association from all recipes") {
        /**
         * **Validates: Requirements 4.6**
         *
         * Property: For any custom category C assigned to N recipes (1-20), deleting C
         * SHALL remove the category association from ALL N recipes that reference it,
         * without affecting any other category assignments on those recipes.
         */
        forAll(validNameArb, recipeCountArb) { categoryName, recipeCount ->
            val fakeCategoryRepo = FakeCategoryRepository()

            // Create the category
            val createResult = fakeCategoryRepo.create(categoryName)
            createResult.isSuccess shouldBe true
            val categoryId = createResult.getOrThrow()

            // Create a second category that should remain unaffected
            val otherResult = fakeCategoryRepo.create("Other_$categoryName".take(30))
            val otherCategoryId = if (otherResult.isSuccess) otherResult.getOrThrow() else null

            // Assign the category to N recipes
            val recipeIds = (1L..recipeCount.toLong()).toList()
            recipeIds.forEach { recipeId ->
                fakeCategoryRepo.assignCategoryToRecipe(recipeId, categoryId)
                // Also assign the other category to verify it's unaffected
                if (otherCategoryId != null) {
                    fakeCategoryRepo.assignCategoryToRecipe(recipeId, otherCategoryId)
                }
            }

            // Verify all recipes have the category before deletion
            val beforeDeletion = recipeIds.all { recipeId ->
                fakeCategoryRepo.getCategoriesForRecipe(recipeId).contains(categoryId)
            }
            beforeDeletion shouldBe true

            // Delete the category
            val deleteResult = fakeCategoryRepo.delete(categoryId)
            deleteResult.isSuccess shouldBe true

            // Verify ALL N associations are removed
            val allAssociationsRemoved = recipeIds.none { recipeId ->
                fakeCategoryRepo.getCategoriesForRecipe(recipeId).contains(categoryId)
            }

            // Verify other category assignments are unaffected
            val otherAssociationsPreserved = if (otherCategoryId != null) {
                recipeIds.all { recipeId ->
                    fakeCategoryRepo.getCategoriesForRecipe(recipeId).contains(otherCategoryId)
                }
            } else true

            allAssociationsRemoved && otherAssociationsPreserved
        }
    }

    // --- Property 16: Tag Case-Insensitive Uniqueness ---

    test("Property 16: Tag Case-Insensitive Uniqueness - same name different casing returns same tag") {
        /**
         * **Validates: Requirements 5.6**
         *
         * Property: For any tag name T, creating a tag with a name that differs only in
         * letter casing from an existing tag SHALL be treated as the same tag (no duplicate
         * created). Using getOrCreate with different casings returns the same ID.
         */
        forAll(caseDifferingPairArb) { (name1, name2) ->
            val fakeTagRepo = FakeTagRepository()

            // Create the first tag - should succeed
            val result1 = fakeTagRepo.create(name1)
            result1.isSuccess shouldBe true
            val firstTagId = result1.getOrThrow()

            // Attempt to create a second tag with different casing - should fail
            val result2 = fakeTagRepo.create(name2)
            result2.isFailure shouldBe true

            // Using getOrCreate should return the same tag ID
            val existingId = fakeTagRepo.getOrCreate(name2)

            // The same tag should be returned (same ID)
            existingId == firstTagId
        }
    }

    test("Property 16b: Tag Case-Insensitive Uniqueness - total tag count does not increase with casing variants") {
        /**
         * **Validates: Requirements 5.6**
         *
         * Property: After creating a tag and attempting to create variants with different
         * casing, the total number of distinct tags remains 1.
         */
        forAll(validNameArb) { name ->
            val fakeTagRepo = FakeTagRepository()

            // Create original tag
            fakeTagRepo.create(name)

            // Attempt various casing variants
            fakeTagRepo.create(name.uppercase())
            fakeTagRepo.create(name.lowercase())
            fakeTagRepo.create(name.replaceFirstChar { it.uppercaseChar() })

            // Total tag count should be exactly 1
            fakeTagRepo.getTotalTagCount() == 1
        }
    }

    // --- Property 17: Tag Autocomplete Correctness ---

    test("Property 17: Tag Autocomplete Correctness - results contain prefix as substring, max 10 results") {
        /**
         * **Validates: Requirements 5.4**
         *
         * Property: For any typed prefix P of at least 1 character and any set of existing
         * tags, the autocomplete results SHALL contain only tags whose names include P as a
         * case-insensitive substring, and SHALL return at most 10 results.
         */
        forAll(tagSetArb) { tagNames ->
            val fakeTagRepo = FakeTagRepository()

            // Create all tags
            tagNames.forEach { name ->
                fakeTagRepo.create(name)
            }

            // Use the first 1-3 characters of a random tag as the search prefix
            val randomTag = tagNames.first()
            val prefixLength = minOf(3, randomTag.length)
            val prefix = randomTag.take(prefixLength)

            // Run autocomplete search
            val results = fakeTagRepo.searchByName(prefix)

            // Use trimmed prefix for comparison (matching searchByName behavior)
            val trimmedPrefix = prefix.trim()
            if (trimmedPrefix.isEmpty()) {
                // searchByName returns empty for empty/whitespace queries
                results.isEmpty()
            } else {
                // Property 1: All results contain the prefix as a case-insensitive substring
                val allContainPrefix = results.all { tagName ->
                    tagName.lowercase().contains(trimmedPrefix.lowercase())
                }

                // Property 2: Max 10 results
                val maxTenResults = results.size <= 10

                // Property 3: No matching tag is excluded (up to the 10 limit)
                val allMatchingTags = tagNames.filter { it.lowercase().contains(trimmedPrefix.lowercase()) }
                val noFalseExclusions = if (allMatchingTags.size <= 10) {
                    results.size == allMatchingTags.size
                } else {
                    results.size == 10
                }

                allContainPrefix && maxTenResults && noFalseExclusions
            }
        }
    }

    test("Property 17b: Tag Autocomplete Correctness - empty prefix returns empty results") {
        /**
         * **Validates: Requirements 5.4**
         *
         * Property: An empty or whitespace-only prefix returns no autocomplete results.
         */
        val whitespaceArb: Arb<String> = Arb.string(minSize = 0, maxSize = 5)
            .filter { it.trim().isEmpty() }

        forAll(whitespaceArb, tagSetArb) { prefix, tagNames ->
            val fakeTagRepo = FakeTagRepository()
            tagNames.forEach { name -> fakeTagRepo.create(name) }

            val results = fakeTagRepo.searchByName(prefix)
            results.isEmpty()
        }
    }
})

// --- Fake Repository Implementations ---

/**
 * Fake CategoryRepository implementation for property testing.
 * Mirrors the behavior of CategoryRepositoryImpl with case-insensitive uniqueness
 * checks and cascade deletion.
 */
private class FakeCategoryRepository {
    private val categories = mutableMapOf<Long, CategoryEntity>()
    private val recipeCategoryAssociations = mutableMapOf<Long, MutableSet<Long>>() // recipeId -> set of categoryIds
    private var nextId = 1L

    companion object {
        private const val MAX_CUSTOM_CATEGORIES = 50
        private const val MIN_NAME_LENGTH = 1
        private const val MAX_NAME_LENGTH = 30
    }

    fun create(name: String): Result<Long> {
        val trimmedName = name.trim()

        // Validate name length
        if (trimmedName.length < MIN_NAME_LENGTH || trimmedName.length > MAX_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Category name must be between $MIN_NAME_LENGTH and $MAX_NAME_LENGTH characters.")
            )
        }

        // Check case-insensitive uniqueness
        val existing = categories.values.find { it.name.lowercase() == trimmedName.lowercase() }
        if (existing != null) {
            return Result.failure(
                IllegalArgumentException("A category with this name already exists.")
            )
        }

        // Check max custom categories limit
        val customCount = categories.values.count { !it.isPredefined }
        if (customCount >= MAX_CUSTOM_CATEGORIES) {
            return Result.failure(
                IllegalStateException("Maximum of $MAX_CUSTOM_CATEGORIES custom categories reached.")
            )
        }

        val id = nextId++
        val entity = CategoryEntity(id = id, name = trimmedName, isPredefined = false)
        categories[id] = entity
        return Result.success(id)
    }

    fun delete(categoryId: Long): Result<Unit> {
        val category = categories[categoryId]
            ?: return Result.failure(NoSuchElementException("Category not found."))

        if (category.isPredefined) {
            return Result.failure(IllegalStateException("Predefined categories cannot be deleted."))
        }

        // Cascade: remove category associations from all recipes
        recipeCategoryAssociations.values.forEach { categoryIds ->
            categoryIds.remove(categoryId)
        }

        // Delete the category itself
        categories.remove(categoryId)
        return Result.success(Unit)
    }

    fun assignCategoryToRecipe(recipeId: Long, categoryId: Long) {
        recipeCategoryAssociations.getOrPut(recipeId) { mutableSetOf() }.add(categoryId)
    }

    fun getCategoriesForRecipe(recipeId: Long): Set<Long> {
        return recipeCategoryAssociations[recipeId] ?: emptySet()
    }
}

/**
 * Fake TagRepository implementation for property testing.
 * Mirrors the behavior of TagRepositoryImpl with normalized name (lowercase)
 * for case-insensitive uniqueness and autocomplete with max 10 results.
 */
private class FakeTagRepository {
    private val tags = mutableMapOf<Long, TagEntity>()
    private var nextId = 1L

    companion object {
        private const val MIN_NAME_LENGTH = 1
        private const val MAX_NAME_LENGTH = 50
    }

    fun create(name: String): Result<Long> {
        val trimmedName = name.trim()

        // Validate not whitespace-only
        if (trimmedName.length < MIN_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Tag name must not be empty or whitespace-only.")
            )
        }

        // Validate max length
        if (trimmedName.length > MAX_NAME_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Tag name must not exceed $MAX_NAME_LENGTH characters.")
            )
        }

        val normalizedName = trimmedName.lowercase()

        // Check case-insensitive uniqueness via normalizedName
        val existing = tags.values.find { it.normalizedName == normalizedName }
        if (existing != null) {
            return Result.failure(
                IllegalArgumentException("A tag with this name already exists.")
            )
        }

        val id = nextId++
        val entity = TagEntity(id = id, name = trimmedName, normalizedName = normalizedName)
        tags[id] = entity
        return Result.success(id)
    }

    fun getOrCreate(name: String): Long {
        val trimmedName = name.trim()
        val normalizedName = trimmedName.lowercase()

        // Try to find existing tag by normalizedName
        val existing = tags.values.find { it.normalizedName == normalizedName }
        if (existing != null) {
            return existing.id
        }

        // Create new tag
        val id = nextId++
        val entity = TagEntity(id = id, name = trimmedName, normalizedName = normalizedName)
        tags[id] = entity
        return id
    }

    fun searchByName(query: String): List<String> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return emptyList()

        return tags.values
            .filter { it.name.lowercase().contains(trimmedQuery.lowercase()) }
            .sortedBy { it.name }
            .take(10)
            .map { it.name }
    }

    fun getTotalTagCount(): Int = tags.size
}
