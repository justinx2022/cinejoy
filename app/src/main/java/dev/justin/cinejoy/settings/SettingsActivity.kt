package dev.justin.cinejoy.settings

import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import dev.justin.cinejoy.R
import dev.justin.cinejoy.data.SettingsRepository
import dev.justin.cinejoy.domain.formatBytes
import dev.justin.cinejoy.domain.formatMinutes
import dev.justin.cinejoy.player.PlayerCache
import java.io.File

class SettingsActivity : AppCompatActivity() {

    private val cacheOptionBytes = longArrayOf(
        0L,
        256L * 1024L * 1024L,
        512L * 1024L * 1024L,
        1024L * 1024L * 1024L,
        2L * 1024L * 1024L * 1024L,
        3L * 1024L * 1024L * 1024L,
        4L * 1024L * 1024L * 1024L,
        6L * 1024L * 1024L * 1024L
    )

    private val bufferOptionMinutes = intArrayOf(0, 2, 5, 10, 15, 30, 45, 60, 90, 120)

    private lateinit var valueCache: TextView
    private lateinit var valueBuffer: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        valueCache = findViewById(R.id.value_cache)
        valueBuffer = findViewById(R.id.value_buffer)

        findViewById<View>(R.id.row_cache).setOnClickListener { showCacheDialog() }
        findViewById<View>(R.id.row_buffer).setOnClickListener { showBufferDialog() }
        findViewById<View>(R.id.row_clear_cache).setOnClickListener { clearCache() }

        refreshValues()
    }

    private fun refreshValues() {
        valueCache.text = formatBytes(SettingsRepository.cacheSizeBytes(this))
        valueBuffer.text = formatMinutes(SettingsRepository.bufferMinutes(this))
    }

    private fun showCacheDialog() {
        val labels = cacheOptionBytes.map { formatBytes(it) }.toTypedArray()
        val current = SettingsRepository.cacheSizeBytes(this)
        val checked = cacheOptionBytes.indexOfFirst { it == current }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Cache size")
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                SettingsRepository.setCacheSizeBytes(this, cacheOptionBytes[which])
                refreshValues()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showBufferDialog() {
        val labels = bufferOptionMinutes.map { m ->
            "${formatMinutes(m)} — ${bufferDescription(m)}"
        }.toTypedArray()
        val current = SettingsRepository.bufferMinutes(this)
        val checked = bufferOptionMinutes.indexOfFirst { it == current }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("Buffer ahead")
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                SettingsRepository.setBufferMinutes(this, bufferOptionMinutes[which])
                refreshValues()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun bufferDescription(minutes: Int): String = when {
        minutes <= 5 -> "Fast start, lower memory"
        minutes <= 30 -> "Resilient, smooth seeking"
        else -> "Deep buffer (long stream caching)"
    }

    private fun clearCache() {
        // Release SimpleCache first (it holds an exclusive folder lock), then delete.
        val before = PlayerCache.releaseAndClear(this)
        val message = if (before > 0) "Freed ${formatBytes(before)}" else "Nothing to clear"
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
