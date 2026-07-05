package com.rezeptbibliothek.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import dagger.hilt.android.HiltAndroidApp

/**
 * Application class for Meine Rezeptbibliothek.
 *
 * Configures:
 * - Hilt dependency injection via @HiltAndroidApp
 * - Coil singleton ImageLoader with memory and disk caching for recipe images
 *
 * Requirements: 17.1, 17.2
 */
@HiltAndroidApp
class MeineRezeptbibliothekApp : Application(), ImageLoaderFactory {

    /**
     * Creates the singleton Coil ImageLoader used throughout the app.
     * Configures:
     * - Memory cache: 25% of available RAM
     * - Disk cache: 50 MB for offline image access
     * - Crossfade animation for smooth image loading
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(50L * 1024 * 1024) // 50 MB
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
