package com.rezeptbibliothek.app.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent

/**
 * Hilt module scoped to ViewModelComponent for use case bindings.
 *
 * Use cases in this project use @Inject constructor, so they are automatically
 * provided by Hilt without explicit @Provides or @Binds declarations.
 * This module serves as a placeholder for any coordinator classes or
 * complex use case configurations that may be added in tasks 6.x.
 */
@Module
@InstallIn(ViewModelComponent::class)
object UseCaseModule
