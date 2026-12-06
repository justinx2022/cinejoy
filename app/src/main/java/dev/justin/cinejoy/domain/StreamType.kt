package dev.justin.cinejoy.domain

/**
 * Supported media stream container/manifest types for player source selection.
 */
enum class StreamType {
    HLS,
    DASH,
    PROGRESSIVE,
}

/**
 * Classifies a media [url] into [StreamType.HLS], [StreamType.DASH], or [StreamType.PROGRESSIVE].
 */
fun classifyStream(url: String): StreamType {
    val lower = url.lowercase()
    return when {
        ".m3u8" in lower || ".m3u" in lower -> StreamType.HLS
        ".mpd" in lower -> StreamType.DASH
        else -> StreamType.PROGRESSIVE
    }
}
