package dev.justin.cinejoy.data

/**
 * Represents a user-configured media stream source.
 */
data class Source(
    val id: String,
    val name: String,
    val url: String,
    val addedAt: Long,
)
