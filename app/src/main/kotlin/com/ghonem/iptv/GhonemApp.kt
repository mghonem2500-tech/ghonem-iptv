package com.ghonem.iptv

import android.app.Application
import android.util.Log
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

    /**
     * Nothing here can bring a dead thread back, so this only makes sure the reason is in
     * logcat under our own tag before the system dialog appears. Coroutine failures, which
     * are the ones this app actually produced, never reach this: AppState has its own
     * handler that turns them into a message.
     */
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            Log.e("GhonemIPTV", "uncaught on " + thread.name, error)
            previous?.uncaughtException(thread, error)
        }
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        // Artwork sockets are not kept alive either: a poster request that finishes must not
        // leave a socket open on the provider's line, where it counts as a connection.
        .okHttpClient {
            okhttp3.OkHttpClient.Builder()
                .connectionPool(okhttp3.ConnectionPool(0, 1, java.util.concurrent.TimeUnit.SECONDS))
                .build()
        }
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.12)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("posters"))
                .maxSizeBytes(64L * 1024L * 1024L)
                .build()
        }
        .respectCacheHeaders(false)
        .crossfade(false)
        .build()
}
