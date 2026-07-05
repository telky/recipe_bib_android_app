package com.rezeptbibliothek.app.domain.usecase

import com.rezeptbibliothek.app.data.local.entity.TagEntity
import com.rezeptbibliothek.app.domain.TagRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test

class TagUseCasesTest {

    private lateinit var repository: FakeTagRepository
    private lateinit var createTagUseCase: CreateTagUseCase
    private lateinit var deleteTagUseCase: DeleteTagUseCase
    private lateinit var getTagsUseCase: GetTagsUseCase
    private lateinit var autocompleteTagsUseCase: AutocompleteTagsUseCase

    @BeforeEach
    fun setUp() {
        repository = FakeTagRepository()
        createTagUseCase = CreateTagUseCase(repository)
        deleteTagUseCase = DeleteTagUseCase(repository)
        getTagsUseCase = GetTagsUseCase(repository)
        autocompleteTagsUseCase = AutocompleteTagsUseCase(repository)
    }

    @Nested
    inner class CreateTagUseCaseTests {

        @Test
        fun `valid name creates tag successfully`() = runTest {
            val result = createTagUseCase("Vegetarisch")

            assertTrue(result.isSuccess)
            assertEquals(1L, result.getOrNull())
            assertEquals(1, repository.tags.size)
            assertEquals("Vegetarisch", repository.tags.first().name)
        }

        @Test
        fun `name with leading and trailing whitespace is trimmed`() = runTest {
            val result = createTagUseCase("  Vegan  ")

            assertTrue(result.isSuccess)
            assertEquals("Vegan", repository.tags.first().name)
        }

        @Test
        fun `empty name returns failure`() = runTest {
            val result = createTagUseCase("")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertTrue(result.exceptionOrNull()?.message?.contains("blank") == true)
            assertEquals(0, repository.tags.size)
        }

        @Test
        fun `whitespace-only name returns failure`() = runTest {
            val result = createTagUseCase("   ")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertTrue(result.exceptionOrNull()?.message?.contains("blank") == true)
            assertEquals(0, repository.tags.size)
        }

        @Test
        fun `tab-only name returns failure`() = runTest {
            val result = createTagUseCase("\t\t")

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertEquals(0, repository.tags.size)
        }

        @Test
        fun `name exceeding 50 chars returns failure`() = runTest {
            val longName = "A".repeat(51)
            val result = createTagUseCase(longName)

            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertTrue(result.exceptionOrNull()?.message?.contains("50") == true)
            assertEquals(0, repository.tags.size)
        }

        @Test
        fun `name exactly 50 chars succeeds`() = runTest {
            val exactName = "A".repeat(50)
            val result = createTagUseCase(exactName)

            assertTrue(result.isSuccess)
            assertEquals(1, repository.tags.size)
        }

        @Test
        fun `name exactly 1 char succeeds`() = runTest {
            val result = createTagUseCase("X")

            assertTrue(result.isSuccess)
            assertEquals(1, repository.tags.size)
        }

        @Test
        fun `case-insensitive duplicate returns existing tag ID`() = runTest {
            val firstResult = createTagUseCase("Vegetarisch")
            val firstId = firstResult.getOrNull()!!

            val secondResult = createTagUseCase("vegetarisch")

            assertTrue(secondResult.isSuccess)
            assertEquals(firstId, secondResult.getOrNull())
            // No duplicate created
            assertEquals(1, repository.tags.size)
        }

        @Test
        fun `mixed-case duplicate returns existing tag ID`() = runTest {
            createTagUseCase("Quick Meals")
            val secondResult = createTagUseCase("QUICK MEALS")

            assertTrue(secondResult.isSuccess)
            assertEquals(1, repository.tags.size)
        }

        @Test
        fun `whitespace padded name over 50 chars after trim succeeds if trimmed is within limit`() = runTest {
            val paddedName = " " + "A".repeat(50) + " "
            val result = createTagUseCase(paddedName)

            assertTrue(result.isSuccess)
            assertEquals("A".repeat(50), repository.tags.first().name)
        }

        @Test
        fun `whitespace padded name over 50 chars after trim fails if trimmed exceeds limit`() = runTest {
            val paddedName = " " + "A".repeat(51) + " "
            val result = createTagUseCase(paddedName)

            assertTrue(result.isFailure)
        }

        @Test
        fun `multiple different tags can be created`() = runTest {
            createTagUseCase("Vegan")
            createTagUseCase("Glutenfrei")
            createTagUseCase("Schnell")

            assertEquals(3, repository.tags.size)
        }
    }

    @Nested
    inner class DeleteTagUseCaseTests {

        @Test
        fun `tag can be deleted`() = runTest {
            createTagUseCase("ToDelete")
            val tagId = repository.tags.first().id

            deleteTagUseCase(tagId)

            assertEquals(0, repository.tags.size)
        }

        @Test
        fun `deleting tag removes recipe-tag associations`() = runTest {
            createTagUseCase("ToDelete")
            val tagId = repository.tags.first().id

            // Simulate recipe associations
            repository.addRecipeTagAssociation(recipeId = 10L, tagId = tagId)
            repository.addRecipeTagAssociation(recipeId = 20L, tagId = tagId)

            deleteTagUseCase(tagId)

            assertTrue(repository.deletedAssociationsForTag.contains(tagId))
            assertEquals(0, repository.tags.size)
        }

        @Test
        fun `deleting non-existent tag does nothing`() = runTest {
            // Should not throw
            deleteTagUseCase(999L)
            assertEquals(0, repository.tags.size)
        }
    }

    @Nested
    inner class GetTagsUseCaseTests {

        @Test
        fun `observeAll returns all tags`() = runTest {
            createTagUseCase("Vegan")
            createTagUseCase("Glutenfrei")

            val tags = getTagsUseCase().first()

            assertEquals(2, tags.size)
        }

        @Test
        fun `getForRecipe returns tags assigned to recipe`() = runTest {
            createTagUseCase("Schnell")
            val tagId = repository.tags.first().id
            repository.addRecipeTagAssociation(recipeId = 5L, tagId = tagId)

            val recipeTags = getTagsUseCase.getForRecipe(5L)

            assertEquals(1, recipeTags.size)
            assertEquals("Schnell", recipeTags.first())
        }

        @Test
        fun `getForRecipe returns empty list for recipe with no tags`() = runTest {
            val recipeTags = getTagsUseCase.getForRecipe(99L)

            assertTrue(recipeTags.isEmpty())
        }
    }

    @Nested
    inner class AutocompleteTagsUseCaseTests {

        @Test
        fun `returns matching tags as case-insensitive substring`() = runTest {
            createTagUseCase("Vegetarisch")
            createTagUseCase("Vegan")
            createTagUseCase("Glutenfrei")

            val results = autocompleteTagsUseCase("veg")

            assertEquals(2, results.size)
            assertTrue(results.contains("Vegetarisch"))
            assertTrue(results.contains("Vegan"))
        }

        @Test
        fun `returns at most 10 results`() = runTest {
            repeat(15) { i ->
                createTagUseCase("Tag$i")
            }

            val results = autocompleteTagsUseCase("Tag")

            assertTrue(results.size <= 10)
        }

        @Test
        fun `empty query returns empty list`() = runTest {
            createTagUseCase("Vegan")

            val results = autocompleteTagsUseCase("")

            assertTrue(results.isEmpty())
        }

        @Test
        fun `whitespace-only query returns empty list`() = runTest {
            createTagUseCase("Vegan")

            val results = autocompleteTagsUseCase("   ")

            assertTrue(results.isEmpty())
        }

        @Test
        fun `case-insensitive matching works`() = runTest {
            createTagUseCase("QuickMeals")

            val results = autocompleteTagsUseCase("QUICK")

            assertEquals(1, results.size)
            assertEquals("QuickMeals", results.first())
        }

        @Test
        fun `substring match in middle of name works`() = runTest {
            createTagUseCase("Glutenfrei")

            val results = autocompleteTagsUseCase("enfr")

            assertEquals(1, results.size)
            assertEquals("Glutenfrei", results.first())
        }

        @Test
        fun `no match returns empty list`() = runTest {
            createTagUseCase("Vegan")
            createTagUseCase("Vegetarisch")

            val results = autocompleteTagsUseCase("Fleisch")

            assertTrue(results.isEmpty())
        }

        @Test
        fun `query is trimmed before search`() = runTest {
            createTagUseCase("Schnell")

            val results = autocompleteTagsUseCase("  Schnell  ")

            assertEquals(1, results.size)
            assertEquals("Schnell", results.first())
        }
    }
}

/**
 * Fake implementation of TagRepository for testing use cases in isolation.
 */
private class FakeTagRepository : TagRepository {
    val tags = mutableListOf<TagEntity>()
    val recipeTagAssociations = mutableListOf<Pair<Long, Long>>() // (recipeId, tagId)
    val deletedAssociationsForTag = mutableListOf<Long>()
    private var nextId = 1L

    private val tagsFlow = MutableStateFlow<List<TagEntity>>(emptyList())

    fun addRecipeTagAssociation(recipeId: Long, tagId: Long) {
        recipeTagAssociations.add(recipeId to tagId)
    }

    override fun observeAll(): Flow<List<TagEntity>> = tagsFlow

    override suspend fun create(name: String): Result<Long> {
        val normalizedName = name.trim().lowercase()
        val existing = tags.find { it.normalizedName == normalizedName }
        if (existing != null) {
            return Result.failure(
                IllegalArgumentException("A tag with this name already exists.")
            )
        }

        val entity = TagEntity(id = nextId++, name = name, normalizedName = normalizedName)
        tags.add(entity)
        tagsFlow.value = tags.toList()
        return Result.success(entity.id)
    }

    override suspend fun delete(tagId: Long) {
        deletedAssociationsForTag.add(tagId)
        recipeTagAssociations.removeAll { it.second == tagId }
        tags.removeAll { it.id == tagId }
        tagsFlow.value = tags.toList()
    }

    override suspend fun searchByName(query: String): List<String> {
        val lowerQuery = query.lowercase()
        return tags
            .filter { it.normalizedName.contains(lowerQuery) }
            .take(10)
            .map { it.name }
    }

    override suspend fun getTagsForRecipe(recipeId: Long): List<String> {
        val tagIds = recipeTagAssociations
            .filter { it.first == recipeId }
            .map { it.second }
        return tags.filter { it.id in tagIds }.map { it.name }
    }

    override suspend fun getOrCreate(name: String): Long {
        val normalizedName = name.trim().lowercase()
        val existing = tags.find { it.normalizedName == normalizedName }
        if (existing != null) {
            return existing.id
        }

        val entity = TagEntity(id = nextId++, name = name, normalizedName = normalizedName)
        tags.add(entity)
        tagsFlow.value = tags.toList()
        return entity.id
    }
}
