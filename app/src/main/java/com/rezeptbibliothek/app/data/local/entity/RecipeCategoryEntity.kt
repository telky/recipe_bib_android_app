package com.rezeptbibliothek.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Junction table linking recipes to categories (many-to-many).
 */
@Entity(
    tableName = "recipe_category",
    primaryKeys = ["recipeId", "categoryId"],
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["recipeId"]),
        Index(value = ["categoryId"])
    ]
)
data class RecipeCategoryEntity(
    val recipeId: Long,
    val categoryId: Long
)
