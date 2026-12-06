package dev.justin.cinejoy.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import dev.justin.cinejoy.data.SettingsRepository
import dev.justin.cinejoy.domain.StreamType
import dev.justin.cinejoy.domain.classifyStream

/**
 * Builds the ExoPlayer instance and MediaSource pipeline from user settings.
 * Settings are read fresh on every build, so changes made in Settings are
 * picked up the next time a PlayerActivity is created.
 */
object PlaybackEngine {

    const val USER_AGENT = "CineJoy/1.0"

    private const val MS_PER_MINUTE = 60_000L
    private const val MIN_BUFFER_FLOOR_MS = 50_000L
    private const val MIN_BUFFER_CEILING_MS = 1_200_000L
    private const val MAX_BUFFER_CEILING_MS = 7_200_000L

    /** Holds the DefaultLoadControl buffer durations in ms. */
    data class BufferConfig(
        val minBufferMs: Int,
        val maxBufferMs: Int,
        val bufferForPlaybackMs: Int,
        val bufferForPlaybackAfterRebufferMs: Int,
    )

    /**
     * Maps the user's "buffer ahead" minutes onto DefaultLoadControl durations.
     *
     * 0 minutes -> snappy minimal buffering (500/1000/250/250).
     * N minutes -> target N*60_000 ms; minBuffer clamped to [50s, 1200s],
     * maxBuffer = min(minBuffer*2, 7_200_000) and never below minBuffer.
     * Invariant bufferForPlaybackMs <= minBufferMs and
     * bufferForPlaybackAfterRebufferMs <= maxBufferMs always holds.
     */
    fun bufferConfig(minutes: Int): BufferConfig {
        if (minutes <= 0) {
            return BufferConfig(
                minBufferMs = 500,
                maxBufferMs = 1000,
                bufferForPlaybackMs = 250,
                bufferForPlaybackAfterRebufferMs = 250,
            )
        }
        val target = minutes.toLong() * MS_PER_MINUTE
        val minBuffer = target.coerceIn(MIN_BUFFER_FLOOR_MS, MIN_BUFFER_CEILING_MS)
        val maxBuffer = (minBuffer * 2).coerceAtMost(MAX_BUFFER_CEILING_MS).coerceAtLeast(minBuffer)
        return BufferConfig(
            minBufferMs = minBuffer.toInt(),
            maxBufferMs = maxBuffer.toInt(),
            bufferForPlaybackMs = 1500,
            bufferForPlaybackAfterRebufferMs = 3000,
        )
    }

    /** Builds a configured ExoPlayer with audio focus + noisy-headset handling. */
    fun buildPlayer(context: Context): ExoPlayer {
        val appContext = context.applicationContext
        val cfg = bufferConfig(SettingsRepository.bufferMinutes(appContext))
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                cfg.minBufferMs,
                cfg.maxBufferMs,
                cfg.bufferForPlaybackMs,
                cfg.bufferForPlaybackAfterRebufferMs,
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        return ExoPlayer.Builder(appContext)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    /**
     * Builds the MediaSource for [url] based on [classifyStream]:
     * HLS -> HlsMediaSource, DASH -> DashMediaSource, else Progressive.
     * All go through the cache-aware DataSource factory.
     */
    fun buildMediaSource(context: Context, url: String): MediaSource {
        val factory = dataSourceFactory(context)
        val item = MediaItem.fromUri(Uri.parse(url))
        return when (classifyStream(url)) {
            StreamType.HLS -> HlsMediaSource.Factory(factory).createMediaSource(item)
            StreamType.DASH -> DashMediaSource.Factory(factory).createMediaSource(item)
            StreamType.PROGRESSIVE -> ProgressiveMediaSource.Factory(factory).createMediaSource(item)
        }
    }

    /**
     * DataSource chain: DefaultHttpDataSource (CineJoy/1.0 UA, cross-protocol
     * redirects) -> CacheDataSource (FLAG_IGNORE_CACHE_ON_ERROR) when caching
     * is enabled, wrapped in a DefaultDataSource so file:// and content://
     * URIs still resolve. cacheSizeBytes == 0 bypasses the cache entirely.
     */
    private fun dataSourceFactory(context: Context): DataSource.Factory {
        val appContext = context.applicationContext
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(USER_AGENT)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
        val cache = PlayerCache.get(appContext, SettingsRepository.cacheSizeBytes(appContext))
        val upstream: DataSource.Factory = if (cache != null) {
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(httpFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } else {
            httpFactory
        }
        return DefaultDataSource.Factory(appContext, upstream)
    }
}
