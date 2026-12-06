package dev.justin.cinejoy.domain

import java.util.Locale

private const val KIB = 1024L
private const val MIB = 1024L * KIB
private const val GIB = 1024L * MIB

/**
 * Formats a cache size in bytes for display in settings (e.g., "Off", "512 MB", "2 GB").
 */
fun formatBytes(b: Long): String {
    if (b <= 0L) return "Off"
    return when {
        b >= GIB -> formatUnit(b, GIB, "GB")
        b >= MIB -> formatUnit(b, MIB, "MB")
        b >= KIB -> formatUnit(b, KIB, "KB")
        else -> "$b B"
    }
}

private fun formatUnit(bytes: Long, unit: Long, label: String): String {
    return if (bytes % unit == 0L) {
        "${bytes / unit} $label"
    } else {
        String.format(Locale.US, "%.1f %s", bytes.toDouble() / unit, label)
    }
}

/**
 * Formats a buffer duration in minutes for display in settings (e.g., "Off", "15 min", "2 hr").
 */
fun formatMinutes(m: Int): String {
    if (m <= 0) return "Off"
    if (m < 60) return "$m min"
    val hours = m / 60
    val remMinutes = m % 60
    return if (remMinutes == 0) {
        "$hours hr"
    } else {
        "$hours hr $remMinutes min"
    }
}
