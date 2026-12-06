package dev.justin.cinejoy.data

import android.content.Context

/**
 * Persists playback cache and buffer settings in SharedPreferences.
 */
object SettingsRepository {
    private const val PREFS_NAME = "cinejoy_settings"
    private const val KEY_CACHE_SIZE_BYTES = "cache_size_bytes"
    private const val KEY_BUFFER_MINUTES = "buffer_minutes"

    const val MIN_CACHE_SIZE_BYTES = 0L
    const val MAX_CACHE_SIZE_BYTES = 6_442_450_944L // 6 GiB
    const val DEFAULT_CACHE_SIZE_BYTES = 2_147_483_648L // 2 GiB

    const val MIN_BUFFER_MINUTES = 0
    const val MAX_BUFFER_MINUTES = 120 // 2 hrs
    const val DEFAULT_BUFFER_MINUTES = 15

    fun cacheSizeBytes(ctx: Context): Long {
        val prefs = ctx.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_CACHE_SIZE_BYTES, DEFAULT_CACHE_SIZE_BYTES)
            .coerceIn(MIN_CACHE_SIZE_BYTES, MAX_CACHE_SIZE_BYTES)
    }

    fun setCacheSizeBytes(ctx: Context, bytes: Long) {
        ctx.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_CACHE_SIZE_BYTES, bytes.coerceIn(MIN_CACHE_SIZE_BYTES, MAX_CACHE_SIZE_BYTES))
            .apply()
    }

    fun bufferMinutes(ctx: Context): Int {
        val prefs = ctx.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_BUFFER_MINUTES, DEFAULT_BUFFER_MINUTES)
            .coerceIn(MIN_BUFFER_MINUTES, MAX_BUFFER_MINUTES)
    }

    fun setBufferMinutes(ctx: Context, minutes: Int) {
        ctx.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BUFFER_MINUTES, minutes.coerceIn(MIN_BUFFER_MINUTES, MAX_BUFFER_MINUTES))
            .apply()
    }
}
