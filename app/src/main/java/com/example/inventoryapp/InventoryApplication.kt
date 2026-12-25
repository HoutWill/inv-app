package com.example.inventoryapp

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

/**
 * Application entry point configured for smooth, low-jank performance on budget and mid-range phones:
 * - Caps Coil memory cache to 18% of available RAM to avoid GC thrashing / OOMs.
 * - Enables RGB_565 decoding where alpha is unneeded (50% less bitmap RAM).
 * - Disables crossfade globally to avoid extra GPU alpha-blend frames during fast scrolling.
 */
class InventoryApplication : Application(), ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.18)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizePercent(0.03)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .build()
    }
}
