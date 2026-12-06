package dev.justin.cinejoy.player

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * App-lifetime singleton for the Media3 [SimpleCache].
 *
 * The cache lives in `File(context.cacheDir, "media")` and is evicted with a
 * [LeastRecentlyUsedCacheEvictor] sized from [dev.justin.cinejoy.data.SettingsRepository].
 *
 * SimpleCache holds an exclusive folder lock, so two instances must never exist at
 * once. A cache-size change in Settings therefore releases the old instance and
 * rebuilds with the new evictor size the next time [get] is called (i.e. on the
 * next playback screen launch — settings are read in onCreate).
 *
 * When the user sets cache size to 0, [get] returns null and playback bypasses the
 * cache entirely with a plain upstream DataSource.
 */
object PlayerCache {

    private const val CACHE_DIR_NAME = "media"

    @Volatile
    private var instance: SimpleCache? = null

    /** The cache size (bytes) the current [instance] was built with; -1 when none. */
    @Volatile
    private var builtSizeBytes: Long = -1L

    /**
     * Returns the shared [SimpleCache], or null when caching is disabled
     * ([cacheSizeBytes] == 0). If the requested size differs from the size the
     * current instance was built with, the old instance is released and a new one
     * is created so the change takes effect without a process restart.
     * Thread-safe via locking on the object monitor.
     */
    @Synchronized
    fun get(context: Context, cacheSizeBytes: Long): SimpleCache? {
        if (cacheSizeBytes <= 0L) return null
        instance?.let { existing ->
            if (builtSizeBytes == cacheSizeBytes) return existing
            releaseLocked()
        }
        val appContext = context.applicationContext
        val dir = cacheDir(appContext)
        if (!dir.exists()) dir.mkdirs()
        val cache = SimpleCache(
            dir,
            LeastRecentlyUsedCacheEvictor(cacheSizeBytes),
            StandaloneDatabaseProvider(appContext),
        )
        instance = cache
        builtSizeBytes = cacheSizeBytes
        return cache
    }

    /**
     * Releases the shared cache (if any) and deletes its directory, returning the
     * number of bytes freed. Safe to call when no cache exists. Call this instead
     * of deleting the cache folder directly — SimpleCache holds an exclusive lock
     * and a database provider on that folder, so it must be released first.
     */
    @Synchronized
    fun releaseAndClear(context: Context): Long {
        val dir = cacheDir(context)
        val before = dirSize(dir)
        releaseLocked()
        if (dir.exists()) dir.deleteRecursively()
        return before
    }

    private fun releaseLocked() {
        instance?.release()
        instance = null
        builtSizeBytes = -1L
    }

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.cacheDir, CACHE_DIR_NAME)

    private fun dirSize(dir: File): Long =
        if (dir.exists()) dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
}
