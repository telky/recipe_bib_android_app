package com.rezeptbibliothek.app.data.repository

import androidx.room.withTransaction
import com.rezeptbibliothek.app.data.local.AppDatabase
import com.rezeptbibliothek.app.data.local.dao.CategoryDao
import com.rezeptbibliothek.app.data.local.dao.CookingRecordDao
import com.rezeptbibliothek.app.data.local.dao.IngredientDao
import com.rezeptbibliothek.app.data.local.dao.NoteDao
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.RecipeImageDao
import com.rezeptbibliothek.app.data.local.dao.SearchDao
import com.rezeptbibliothek.app.data.local.dao.StepDao
import com.rezeptbibliothek.app.data.local.dao.TagDao
import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.data.local.entity.CookingRecordEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeCategoryEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeTagEntity
import com.rezeptbibliothek.app.data.local.entity.StepEntity
import com.rezeptbibliothek.app.data.local.entity.TagEntity
import com.rezeptbibliothek.app.data.mapper.toDomain
import com.rezeptbibliothek.app.data.mapper.toEntity
import com.rezeptbibliothek.app.data.mapper.toSummary
import com.rezeptbibliothek.app.domain.RecipeRepository
import com.rezeptbibliothek.app.domain.model.Recipe
import com.rezeptbibliothek.app.domain.model.RecipeSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

/**
 * Implementation of [RecipeRepository] using Room DAOs.
 *
 * Handles transactional inserts/updates for recipes along with their related data
 * (ingredients, steps, categories, tags, notes) and maintains the FTS index in sync.
 * All multi-step write operations are wrapped in database transactions to ensure atomicity.
 */
class RecipeRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val recipeDao: RecipeDao,
    private val ingredientDao: IngredientDao,
    private val stepDao: StepDao,
    private val categoryDao: CategoryDao,
    private val tagDao: TagDao,
    private val noteDao: NoteDao,
    private val recipeImageDao: RecipeImageDao,
    private val cookingRecordDao: CookingRecordDao,
    private val searchDao: SearchDao
) : RecipeRepository {

    override suspend fun insert(recipe: Recipe): Long = database.withTransaction {
        val entity = recipe.toEntity()
        val recipeId = recipeDao.insertRecipe(entity)

        // Insert ingredients with sort order
        val ingredientEntities = recipe.ingredients.mapIndexed { index, ingredient ->
            ingredient.toEntity(recipeId = recipeId, sortOrder = index)
        }
        ingredientDao.insertAll(ingredientEntities)

        // Insert steps with sort order
        val stepEntities = recipe.steps.mapIndexed { index, content ->
            StepEntity(recipeId = recipeId, content = content, sortOrder = index)
        }
        stepDao.insertAll(stepEntities)

        // Resolve/create categories and link to recipe
        val categoryIds = resolveCategoryIds(recipe.categories)
        categoryIds.forEach { categoryId ->
            recipeDao.insertRecipeCategory(
                RecipeCategoryEntity(recipeId = recipeId, categoryId = categoryId)
            )
        }

        // Resolve/create tags and link to recipe
        val tagIds = resolveTagIds(recipe.tags)
        tagIds.forEach { tagId ->
            recipeDao.insertRecipeTag(
                RecipeTagEntity(recipeId = recipeId, tagId = tagId)
            )
        }

        // Insert notes
        recipe.notes.forEach { note ->
            noteDao.insert(note.toEntity(recipeId))
        }

        // Insert FTS entry
        searchDao.insertFtsEntry(
            recipeId = recipeId,
            title = recipe.title,
            description = recipe.description.orEmpty(),
            ingredientsText = recipe.ingredients.joinToString(" ") { it.name },
            categoriesText = recipe.categories.joinToString(" "),
            tagsText = recipe.tags.joinToString(" ")
        )

        recipeId
    }

    override suspend fun update(recipe: Recipe) = database.withTransaction {
        val entity = recipe.toEntity()
        recipeDao.updateRecipe(entity)

        // Delete old related data and re-insert (except notes, handled separately)
        ingredientDao.deleteByRecipeId(recipe.id)
        stepDao.deleteByRecipeId(recipe.id)
        recipeDao.deleteRecipeCategories(recipe.id)
        recipeDao.deleteRecipeTags(recipe.id)

        // Re-insert ingredients
        val ingredientEntities = recipe.ingredients.mapIndexed { index, ingredient ->
            ingredient.toEntity(recipeId = recipe.id, sortOrder = index)
        }
        ingredientDao.insertAll(ingredientEntities)

        // Re-insert steps
        val stepEntities = recipe.steps.mapIndexed { index, content ->
            StepEntity(recipeId = recipe.id, content = content, sortOrder = index)
        }
        stepDao.insertAll(stepEntities)

        // Resolve/create categories and re-link
        val categoryIds = resolveCategoryIds(recipe.categories)
        categoryIds.forEach { categoryId ->
            recipeDao.insertRecipeCategory(
                RecipeCategoryEntity(recipeId = recipe.id, categoryId = categoryId)
            )
        }

        // Resolve/create tags and re-link
        val tagIds = resolveTagIds(recipe.tags)
        tagIds.forEach { tagId ->
            recipeDao.insertRecipeTag(
                RecipeTagEntity(recipeId = recipe.id, tagId = tagId)
            )
        }

        // Sync notes: upsert existing, insert new, delete removed
        val existingNotes = noteDao.getByRecipeId(recipe.id)
        val existingNoteIds = existingNotes.map { it.id }.toSet()
        val updatedNoteIds = recipe.notes.filter { it.id != 0L }.map { it.id }.toSet()

        // Delete notes that were removed
        existingNoteIds.subtract(updatedNoteIds).forEach { noteId ->
            noteDao.delete(noteId)
        }

        // Upsert notes (insert new ones, update existing)
        recipe.notes.forEach { note ->
            noteDao.insert(note.toEntity(recipe.id))
        }

        // Update FTS entry
        searchDao.updateFtsEntry(
            recipeId = recipe.id,
            title = recipe.title,
            description = recipe.description.orEmpty(),
            ingredientsText = recipe.ingredients.joinToString(" ") { it.name },
            categoriesText = recipe.categories.joinToString(" "),
            tagsText = recipe.tags.joinToString(" ")
        )
    }

    override suspend fun delete(recipeId: Long) = database.withTransaction {
        // Delete FTS entry first (before cascade removes related data)
        searchDao.deleteFtsEntry(recipeId)
        // Delete recipe (cascades handle ingredients, steps, notes, images, cooking records)
        recipeDao.deleteRecipe(recipeId)
    }

    override suspend fun getById(recipeId: Long): Recipe? {
        val entity = recipeDao.getRecipeById(recipeId) ?: return null
        val ingredients = ingredientDao.getByRecipeId(recipeId)
        val steps = stepDao.getByRecipeId(recipeId)
        val categories = categoryDao.getCategoriesForRecipe(recipeId)
        val tags = tagDao.getTagsForRecipe(recipeId)
        val notes = noteDao.getByRecipeId(recipeId)
        val images = recipeImageDao.getByRecipeId(recipeId)
        return entity.toDomain(ingredients, steps, categories, tags, notes, images)
    }

    override fun observeAll(): Flow<List<RecipeSummary>> {
        return recipeDao.observeAllRecipes().map { entities ->
            mapEntitiesToSummaries(entities)
        }
    }

    override fun observeByCategory(categoryId: Long): Flow<List<RecipeSummary>> {
        return recipeDao.observeRecipesByCategory(categoryId).map { entities ->
            mapEntitiesToSummaries(entities)
        }
    }

    override fun observeFavorites(): Flow<List<RecipeSummary>> {
        return recipeDao.observeFavoriteRecipes().map { entities ->
            mapEntitiesToSummaries(entities)
        }
    }

    override fun observeArchived(): Flow<List<RecipeSummary>> {
        return recipeDao.observeArchivedRecipes().map { entities ->
            mapEntitiesToSummaries(entities)
        }
    }

    override suspend fun duplicate(recipeId: Long): Long {
        val original = getById(recipeId)
            ?: throw IllegalArgumentException("Recipe with id $recipeId not found")

        val now = Instant.now()
        val copy = original.copy(
            id = 0,
            title = "Copy of ${original.title}",
            isFavorite = false,
            cookedCount = 0,
            lastCookedAt = null,
            createdAt = now,
            updatedAt = now,
            notes = original.notes.map { it.copy(id = 0) }
        )
        return insert(copy) // insert() already runs in a transaction
    }

    override suspend fun setArchived(recipeId: Long, archived: Boolean) {
        recipeDao.setArchived(recipeId, archived)
    }

    override suspend fun setFavorite(recipeId: Long, favorite: Boolean) {
        recipeDao.setFavorite(recipeId, favorite)
    }

    override suspend fun markCooked(recipeId: Long, timestamp: Instant) = database.withTransaction {
        val epochMillis = timestamp.toEpochMilli()
        recipeDao.updateLastCookedAt(recipeId, epochMillis)
        recipeDao.incrementCookedCount(recipeId)
        cookingRecordDao.insert(
            CookingRecordEntity(
                recipeId = recipeId,
                cookedAt = epochMillis
            )
        )
    }

    // --- Private helpers ---

    /**
     * Batch-loads categories for a list of recipe entities in a single query,
     * then maps each entity to a [RecipeSummary]. Avoids N+1 query problem.
     */
    private suspend fun mapEntitiesToSummaries(
        entities: List<com.rezeptbibliothek.app.data.local.entity.RecipeEntity>
    ): List<RecipeSummary> {
        if (entities.isEmpty()) return emptyList()

        val recipeIds = entities.map { it.id }
        val allCategories = categoryDao.getCategoriesForRecipes(recipeIds)
        val categoriesByRecipeId = allCategories.groupBy(
            keySelector = { it.recipeId },
            valueTransform = { CategoryEntity(id = it.id, name = it.name, isPredefined = it.isPredefined) }
        )

        return entities.map { entity ->
            val categories = categoriesByRecipeId[entity.id].orEmpty()
            entity.toSummary(categories)
        }
    }

    /**
     * Resolves category names to their IDs. For each name:
     * - Looks up existing category by name (case-insensitive)
     * - If not found, creates a new custom category
     */
    private suspend fun resolveCategoryIds(categoryNames: List<String>): List<Long> {
        return categoryNames.map { name ->
            val existing = categoryDao.getByName(name)
            existing?.id ?: categoryDao.insert(
                CategoryEntity(name = name, isPredefined = false)
            )
        }
    }

    /**
     * Resolves tag names to their IDs. For each name:
     * - Looks up existing tag by normalizedName (lowercase)
     * - If not found, creates a new tag with normalizedName = name.lowercase()
     */
    private suspend fun resolveTagIds(tagNames: List<String>): List<Long> {
        return tagNames.map { name ->
            val normalizedName = name.lowercase()
            val existing = tagDao.getByNormalizedName(normalizedName)
            existing?.id ?: tagDao.insert(
                TagEntity(name = name, normalizedName = normalizedName)
            )
        }
    }
}
