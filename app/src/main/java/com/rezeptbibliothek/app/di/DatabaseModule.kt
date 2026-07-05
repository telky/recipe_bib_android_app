package com.rezeptbibliothek.app.di

import android.content.Context
import com.rezeptbibliothek.app.data.local.AppDatabase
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module providing the Room database instance and all DAOs.
 * Installed in SingletonComponent to ensure a single database instance across the app.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        return AppDatabase.getInstance(context)
    }

    @Provides
    fun provideRecipeDao(db: AppDatabase): RecipeDao = db.recipeDao()

    @Provides
    fun provideIngredientDao(db: AppDatabase): IngredientDao = db.ingredientDao()

    @Provides
    fun provideStepDao(db: AppDatabase): StepDao = db.stepDao()

    @Provides
    fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideTagDao(db: AppDatabase): TagDao = db.tagDao()

    @Provides
    fun provideNoteDao(db: AppDatabase): NoteDao = db.noteDao()

    @Provides
    fun provideRecipeImageDao(db: AppDatabase): RecipeImageDao = db.recipeImageDao()

    @Provides
    fun provideShoppingItemDao(db: AppDatabase): ShoppingItemDao = db.shoppingItemDao()

    @Provides
    fun provideCookingRecordDao(db: AppDatabase): CookingRecordDao = db.cookingRecordDao()

    @Provides
    fun provideSearchDao(db: AppDatabase): SearchDao = db.searchDao()

    @Provides
    fun provideFilterDao(db: AppDatabase): FilterDao = db.filterDao()
}
