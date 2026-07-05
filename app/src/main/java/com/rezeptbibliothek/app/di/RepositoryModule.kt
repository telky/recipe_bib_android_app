package com.rezeptbibliothek.app.di

import com.rezeptbibliothek.app.data.repository.CategoryRepositoryImpl
import com.rezeptbibliothek.app.data.repository.FilterEngineImpl
import com.rezeptbibliothek.app.data.repository.ImageRepositoryImpl
import com.rezeptbibliothek.app.data.repository.RecipeRepositoryImpl
import com.rezeptbibliothek.app.data.repository.SearchEngineImpl
import com.rezeptbibliothek.app.data.repository.ShoppingListManagerImpl
import com.rezeptbibliothek.app.data.repository.TagRepositoryImpl
import com.rezeptbibliothek.app.domain.CategoryRepository
import com.rezeptbibliothek.app.domain.ExportEngine
import com.rezeptbibliothek.app.domain.FilterEngine
import com.rezeptbibliothek.app.domain.ImageRepository
import com.rezeptbibliothek.app.domain.ImportEngine
import com.rezeptbibliothek.app.domain.RecipeRepository
import com.rezeptbibliothek.app.domain.RecognitionEngine
import com.rezeptbibliothek.app.domain.SearchEngine
import com.rezeptbibliothek.app.domain.ShoppingListManager
import com.rezeptbibliothek.app.domain.TagRepository
import com.rezeptbibliothek.app.export.ExportEngineImpl
import com.rezeptbibliothek.app.import_engine.ImportEngineImpl
import com.rezeptbibliothek.app.recognition.RecognitionEngineImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module binding repository interfaces to their implementations.
 * Uses @Binds for zero-cost binding since all implementations use @Inject constructor.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindRecipeRepository(impl: RecipeRepositoryImpl): RecipeRepository

    @Binds
    @Singleton
    abstract fun bindShoppingListManager(impl: ShoppingListManagerImpl): ShoppingListManager

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindTagRepository(impl: TagRepositoryImpl): TagRepository

    @Binds
    @Singleton
    abstract fun bindImageRepository(impl: ImageRepositoryImpl): ImageRepository

    @Binds
    @Singleton
    abstract fun bindFilterEngine(impl: FilterEngineImpl): FilterEngine

    @Binds
    @Singleton
    abstract fun bindSearchEngine(impl: SearchEngineImpl): SearchEngine

    @Binds
    @Singleton
    abstract fun bindExportEngine(impl: ExportEngineImpl): ExportEngine

    @Binds
    @Singleton
    abstract fun bindRecognitionEngine(impl: RecognitionEngineImpl): RecognitionEngine

    @Binds
    @Singleton
    abstract fun bindImportEngine(impl: ImportEngineImpl): ImportEngine
}
