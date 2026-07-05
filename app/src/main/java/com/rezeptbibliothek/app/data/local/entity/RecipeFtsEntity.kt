package com.rezeptbibliothek.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4

/**
 * FTS4 virtual table for full-text search across recipes.
 *
 * This is a standalone FTS4 entity (not linked via contentEntity) because
 * we index computed columns (ingredients_text, categories_text, tags_text)
 * that don't exist directly in RecipeEntity. The FTS table is manually
 * synced when recipes are inserted, updated, or deleted.
 *
 * The implicit rowid column maps to RecipeEntity.id for joining results
 * back to the main recipe table. Inserts specify rowid explicitly via
 * raw queries in SearchDao.
 */
@Fts4
@Entity(tableName = "recipe_fts")
data class RecipeFtsEntity(
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "ingredients_text")
    val ingredientsText: String,
    @ColumnInfo(name = "categories_text")
    val categoriesText: String,
    @ColumnInfo(name = "tags_text")
    val tagsText: String
)
