package dev.justin.cinejoy.tv

import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import dev.justin.cinejoy.R
import dev.justin.cinejoy.data.Source
import dev.justin.cinejoy.data.SourceRepository
import dev.justin.cinejoy.player.PlayerActivity
import dev.justin.cinejoy.settings.SettingsActivity

/**
 * Android TV 10-foot browse screen displaying saved media sources in a D-pad navigable grid.
 */
class TvMainActivity : AppCompatActivity() {

    private lateinit var recyclerSources: RecyclerView
    private lateinit var tvEmpty: TextView
    private lateinit var btnSettings: TextView
    private lateinit var adapter: TvSourceAdapter

    private var focusFirstOnLoad = false

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_CineJoy_Tv)
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        setContentView(R.layout.activity_tv_main)

        recyclerSources = findViewById(R.id.recyclerSources)
        tvEmpty = findViewById(R.id.tvEmpty)
        btnSettings = findViewById(R.id.btnSettings)

        setupSettingsButton()
        setupSourcesGrid()

        focusFirstOnLoad = savedInstanceState == null
    }

    override fun onResume() {
        super.onResume()
        reloadSources()
    }

    private fun setupSettingsButton() {
        applySettingsButtonVisual(hasFocus = false, animate = false)
        btnSettings.setOnFocusChangeListener { _, hasFocus ->
            applySettingsButtonVisual(hasFocus = hasFocus, animate = true)
        }
        btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun applySettingsButtonVisual(hasFocus: Boolean, animate: Boolean) {
        val density = resources.displayMetrics.density
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = resources.getDimension(R.dimen.card_radius)
            setColor(
                ContextCompat.getColor(
                    this@TvMainActivity,
                    if (hasFocus) R.color.tvSurfaceHigh else R.color.tvSurface
                )
            )
            setStroke(
                ((if (hasFocus) 2f else 1f) * density).toInt(),
                ContextCompat.getColor(
                    this@TvMainActivity,
                    if (hasFocus) R.color.tvAccentHi else R.color.tvSurfaceHigh
                )
            )
        }
        btnSettings.background = bg

        val targetScale = if (hasFocus) 1.06f else 1.0f
        btnSettings.animate().cancel()
        if (animate) {
            btnSettings.animate()
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(120L)
                .start()
        } else {
            btnSettings.scaleX = targetScale
            btnSettings.scaleY = targetScale
        }
    }

    private fun setupSourcesGrid() {
        val spanCount = if (resources.configuration.screenWidthDp >= 720) 3 else 2
        adapter = TvSourceAdapter(
            onPlay = { source -> PlayerActivity.start(this, source.name, source.url) },
            onConfirmDelete = { source -> confirmDelete(source) },
        )
        recyclerSources.layoutManager = GridLayoutManager(this, spanCount)
        recyclerSources.adapter = adapter
    }

    private fun reloadSources() {
        val sources = SourceRepository.load(this)
        adapter.submitList(sources)

        val isEmpty = sources.isEmpty()
        tvEmpty.visibility = if (isEmpty) View.VISIBLE else View.GONE
        recyclerSources.visibility = if (isEmpty) View.GONE else View.VISIBLE

        if (isEmpty) {
            if (focusFirstOnLoad || currentFocus == null) {
                btnSettings.requestFocus()
            }
            focusFirstOnLoad = false
            return
        }

        if (focusFirstOnLoad || currentFocus == null || currentFocus == tvEmpty) {
            focusFirstOnLoad = false
            focusFirstCard()
        }
    }

    private fun focusFirstCard() {
        recyclerSources.post {
            val firstHolder = recyclerSources.findViewHolderForAdapterPosition(0)
            if (firstHolder != null) {
                firstHolder.itemView.requestFocus()
            } else {
                recyclerSources.requestFocus()
            }
        }
    }

    private fun confirmDelete(source: Source) {
        AlertDialog.Builder(this)
            .setTitle("Remove source")
            .setMessage("Remove \"${source.name}\"?")
            .setPositiveButton("Remove") { _, _ ->
                SourceRepository.remove(this, source.id)
                focusFirstOnLoad = true
                reloadSources()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
