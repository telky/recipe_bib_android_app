package com.rezeptbibliothek.app.di

import android.content.Context
import com.rezeptbibliothek.app.domain.ShoppingListTransfer
import com.rezeptbibliothek.app.domain.ai.AIService
import com.rezeptbibliothek.app.domain.ai.AIServiceWrapper
import com.rezeptbibliothek.app.domain.ai.NoOpAIService
import com.rezeptbibliothek.app.integration.BringTransferImpl
import com.rezeptbibliothek.app.integration.ShareFallbackTransfer
import com.rezeptbibliothek.app.domain.model.TransferItem
import com.rezeptbibliothek.app.domain.model.TransferResult
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton

/**
 * Hilt module providing integration-level bindings:
 * - AIService: NoOpAIService fallback (Requirement 16.2)
 * - ShoppingListTransfer: Bring! integration with share fallback (Requirements 14.1–14.6)
 */
@Module
@InstallIn(SingletonComponent::class)
object IntegrationModule {

    /**
     * Provides the raw AI delegate. Currently a no-op fallback;
     * replace with a real implementation when an AI service is connected.
     */
    @Provides
    @Singleton
    @Named("aiDelegate")
    fun provideAIDelegate(): AIService = NoOpAIService()

    /**
     * Provides the wrapped AI service with 10-second timeout and no-op fallback.
     * Ensures the app functions fully without any AI service connected,
     * and degrades gracefully on timeout or error (Requirements 16.2, 16.3, 16.4).
     */
    @Provides
    @Singleton
    fun provideAIService(@Named("aiDelegate") delegate: AIService): AIService =
        AIServiceWrapper(delegate)

    /**
     * Provides the Bring! transfer implementation.
     * Uses intent-based communication to add items to the Bring! shopping app.
     * (Requirements 14.1, 14.2, 14.3, 14.5)
     */
    @Provides
    @Singleton
    @Named("bring")
    fun provideBringTransfer(@ApplicationContext context: Context): ShoppingListTransfer {
        return BringTransferImpl(context)
    }

    /**
     * Provides the share fallback transfer implementation.
     * Used when Bring! is not installed on the device. (Requirement 14.4)
     */
    @Provides
    @Singleton
    @Named("shareFallback")
    fun provideShareFallbackTransfer(@ApplicationContext context: Context): ShoppingListTransfer {
        return ShareFallbackTransfer(context)
    }

    /**
     * Provides the primary ShoppingListTransfer binding.
     * Delegates to BringTransferImpl when available, otherwise falls back to ShareFallbackTransfer.
     * The availability check happens at transfer time (not injection time), so it responds
     * correctly if the user installs or uninstalls Bring! during the app session.
     *
     * This satisfies:
     * - Requirement 14.4: Fallback to share when Bring! is not installed
     * - Requirement 14.5: Modular interface independent of Bring!-specific logic
     */
    @Provides
    @Singleton
    fun provideShoppingListTransfer(
        @Named("bring") bringTransfer: ShoppingListTransfer,
        @Named("shareFallback") shareFallback: ShoppingListTransfer
    ): ShoppingListTransfer {
        return object : ShoppingListTransfer {
            override fun isAvailable(): Boolean = bringTransfer.isAvailable()

            override suspend fun transfer(items: List<TransferItem>): TransferResult {
                return if (bringTransfer.isAvailable()) {
                    val result = bringTransfer.transfer(items)
                    // If Bring! transfer returns Unavailable, fall back to share
                    if (result is TransferResult.Unavailable) {
                        shareFallback.transfer(items)
                    } else {
                        result
                    }
                } else {
                    shareFallback.transfer(items)
                }
            }
        }
    }
}
