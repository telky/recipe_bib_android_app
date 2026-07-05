package com.rezeptbibliothek.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rezeptbibliothek.app.data.local.converter.Converters
import com.rezeptbibliothek.app.data.local.dao.CategoryDao
import com.rezeptbibliothek.app.data.local.dao.CookingRecordDao
import com.rezeptbibliothek.app.data.local.dao.FilterDao
import com.rezeptbibliothek.app.data.local.dao.IngredientDao
import com.rezeptbibliothek.app.data.local.dao.NoteDao
import com.rezeptbibliothek.app.data.local.dao.RecipeDao
import com.rezeptbibliothek.app.data.local.dao.RecipeImageDao
import com.rezeptbibliothek.app.data.local.dao.SearchDao
import com.rezeptbibliothek.app.data.local.dao.ShoppingItemDao
import com.rezeptbibliothek.app.data.local.dao.StepDao
import com.rezeptbibliothek.app.data.local.dao.TagDao
import com.rezeptbibliothek.app.data.local.entity.CategoryEntity
import com.rezeptbibliothek.app.data.local.entity.CookingRecordEntity
import com.rezeptbibliothek.app.data.local.entity.IngredientEntity
import com.rezeptbibliothek.app.data.local.entity.NoteEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeCategoryEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeFtsEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeImageEntity
import com.rezeptbibliothek.app.data.local.entity.RecipeTagEntity
import com.rezeptbibliothek.app.data.local.entity.ShoppingItemEntity
import com.rezeptbibliothek.app.data.local.entity.StepEntity
import com.rezeptbibliothek.app.data.local.entity.TagEntity

/**
 * Room database for Meine Rezeptbibliothek.
 *
 * Includes all entities and DAOs for recipe management, search, shopping list,
 * and cooking records. Prepopulates predefined categories on first creation.
 */
@Database(
    entities = [
        RecipeEntity::class,
        IngredientEntity::class,
        StepEntity::class,
        CategoryEntity::class,
        TagEntity::class,
        RecipeCategoryEntity::class,
        RecipeTagEntity::class,
        NoteEntity::class,
        RecipeImageEntity::class,
        ShoppingItemEntity::class,
        CookingRecordEntity::class,
        RecipeFtsEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun recipeDao(): RecipeDao
    abstract fun ingredientDao(): IngredientDao
    abstract fun stepDao(): StepDao
    abstract fun categoryDao(): CategoryDao
    abstract fun tagDao(): TagDao
    abstract fun noteDao(): NoteDao
    abstract fun recipeImageDao(): RecipeImageDao
    abstract fun shoppingItemDao(): ShoppingItemDao
    abstract fun cookingRecordDao(): CookingRecordDao
    abstract fun searchDao(): SearchDao
    abstract fun filterDao(): FilterDao

    companion object {

        private const val DATABASE_NAME = "rezeptbibliothek.db"

        /**
         * Predefined categories inserted on first database creation (Requirement 4.1).
         */
        val PREDEFINED_CATEGORIES = listOf(
            "Frühstück",
            "Mittagessen",
            "Abendessen",
            "Snack",
            "Dessert",
            "Meal Prep",
            "High Protein",
            "Low Carb",
            "Muskelaufbau",
            "Abnehmen",
            "Vegetarisch",
            "Vegan",
            "Glutenfrei",
            "Laktosefrei"
        )

        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Build or retrieve the singleton AppDatabase instance.
         *
         * @param context Application context (used for database file path)
         * @return The singleton [AppDatabase] instance
         */
        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                DATABASE_NAME
            )
                .addCallback(PrepopulateCallback())
                .build()
        }
    }

    /**
     * Database callback that prepopulates predefined categories on first creation.
     * Executes on a background thread to avoid blocking the main thread.
     */
    private class PrepopulateCallback : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            PREDEFINED_CATEGORIES.forEach { categoryName ->
                db.execSQL(
                    "INSERT OR IGNORE INTO category (name, isPredefined) VALUES (?, 1)",
                    arrayOf(categoryName)
                )
            }
        }
    }
}
