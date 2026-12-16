package com.ghonem.iptv

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache

/**
 * One image loader for the whole app, configured once at start.
 *
 * respectCacheHeaders(false) matters here: IPTV panels very often send no-cache headers on
 * their poster images, and respecting them would refetch every poster on every scroll.
 * With it off, a poster is fetched once and then served from memory or disk.
 */
class GhonemApp : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.20)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("posters"))
                .maxSizeBytes(200L * 1024L * 1024L)
                .build()
        }
        .respectCacheHeaders(false)
        .crossfade(false)
        .build()
}
