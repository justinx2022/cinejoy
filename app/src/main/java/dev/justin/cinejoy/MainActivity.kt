package dev.justin.cinejoy

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import dev.justin.cinejoy.data.Source
import dev.justin.cinejoy.data.SourceRepository
import dev.justin.cinejoy.player.PlayerActivity
import dev.justin.cinejoy.settings.SettingsActivity

class MainActivity : AppCompatActivity() {

    private lateinit var rvSources: RecyclerView
    private lateinit var tvEmptyState: TextView
    private lateinit var btnAddSource: Button
    private lateinit var btnSettings: View
    private lateinit var adapter: SourceAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        val root = findViewById<View>(R.id.rootContainer)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        rvSources = findViewById(R.id.rvSources)
        tvEmptyState = findViewById(R.id.tvEmptyState)
        btnAddSource = findViewById(R.id.btnAddSource)
        btnSettings = findViewById(R.id.btnSettings)

        btnAddSource.background = buildAddButtonBackground()
        btnAddSource.setOnClickListener { showAddSourceDialog() }

        btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        adapter = SourceAdapter(
            onTap = { source -> PlayerActivity.start(this, source.name, source.url) },
            onLongPress = { source -> confirmDeleteSource(source) }
        )
        rvSources.layoutManager = LinearLayoutManager(this)
        rvSources.adapter = adapter

        refreshSources()
    }

    override fun onResume() {
        super.onResume()
        refreshSources()
    }

    private fun refreshSources() {
        val sources = SourceRepository.load(this)
        adapter.submitList(sources)
        val isEmpty = sources.isEmpty()
        rvSources.visibility = if (isEmpty) View.GONE else View.VISIBLE
        tvEmptyState.visibility = if (isEmpty) View.VISIBLE else View.GONE
    }

    private fun showAddSourceDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_add_source, null)
        val etName = view.findViewById<EditText>(R.id.etSourceName)
        val etUrl = view.findViewById<EditText>(R.id.etSourceUrl)

        styleInput(etName)
        styleInput(etUrl)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Add source")
            .setView(view)
            .setPositiveButton("Add", null)
            .setNegativeButton("Cancel", null)
            .create()

        fun submit() {
            val rawUrl = etUrl.text.toString().trim()
            if (rawUrl.isEmpty()) {
                etUrl.error = "Enter a stream URL"
                etUrl.requestFocus()
                return
            }
            val normalizedUrl = normalizeUrl(rawUrl)
            val rawName = etName.text.toString().trim()
            val name = rawName.ifEmpty { deriveNameFromUrl(normalizedUrl) }
            SourceRepository.add(this, name, normalizedUrl)
            refreshSources()
            dialog.dismiss()
        }

        etUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else {
                false
            }
        }

        dialog.show()
        dialog.window?.setBackgroundDrawable(buildDialogBackground())
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            ?.setTextColor(ContextCompat.getColor(this, R.color.accent))
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
            ?.setTextColor(ContextCompat.getColor(this, R.color.textSecondary))
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener { submit() }
    }

    private fun confirmDeleteSource(source: Source) {
        val dialog = AlertDialog.Builder(this)
            .setTitle("Delete source")
            .setMessage("Remove \"${source.name}\"?")
            .setPositiveButton("Delete") { _, _ ->
                SourceRepository.remove(this, source.id)
                refreshSources()
            }
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()
        dialog.window?.setBackgroundDrawable(buildDialogBackground())
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            ?.setTextColor(ContextCompat.getColor(this, R.color.accent))
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
            ?.setTextColor(ContextCompat.getColor(this, R.color.textSecondary))
    }

    private fun normalizeUrl(raw: String): String {
        val hasScheme = SCHEME_REGEX.matches(raw)
        return if (hasScheme) raw else "http://$raw"
    }

    private fun deriveNameFromUrl(url: String): String {
        val uri = Uri.parse(url)
        val lastSegment = uri.lastPathSegment?.takeIf { it.isNotBlank() }
        val host = uri.host?.takeIf { it.isNotBlank() }
        return lastSegment ?: host ?: url
    }

    private fun styleInput(editText: EditText) {
        val radius = resources.getDimension(R.dimen.card_radius)
        val padH = resources.getDimensionPixelSize(R.dimen.space_md)
        val padV = (10 * resources.displayMetrics.density).toInt()
        val fill = ContextCompat.getColor(this, R.color.surfaceHigh)
        val strokeNormal = ContextCompat.getColor(this, R.color.divider)
        val strokeFocused = ContextCompat.getColor(this, R.color.accent)
        val density = resources.displayMetrics.density

        val states = StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_focused),
                roundedBox(fill, strokeFocused, (1.5f * density).toInt(), radius)
            )
            addState(
                intArrayOf(),
                roundedBox(fill, strokeNormal, (1f * density).toInt(), radius)
            )
        }
        editText.background = states
        editText.setPadding(padH, padV, padH, padV)
    }

    private fun buildDialogBackground(): Drawable {
        val radius = resources.getDimension(R.dimen.card_radius)
        val fill = ContextCompat.getColor(this, R.color.surface)
        val stroke = ContextCompat.getColor(this, R.color.divider)
        val strokeW = (1f * resources.displayMetrics.density).toInt().coerceAtLeast(1)
        return roundedBox(fill, stroke, strokeW, radius)
    }

    private fun buildAddButtonBackground(): Drawable {
        val radius = resources.getDimension(R.dimen.card_radius)
        val accent = ContextCompat.getColor(this, R.color.accent)
        val focusStroke = ContextCompat.getColor(this, R.color.textPrimary)
        val strokeW = (2f * resources.displayMetrics.density).toInt().coerceAtLeast(1)

        val states = StateListDrawable().apply {
            addState(
                intArrayOf(android.R.attr.state_focused),
                roundedBox(accent, focusStroke, strokeW, radius)
            )
            addState(
                intArrayOf(),
                roundedBox(accent, Color.TRANSPARENT, 0, radius)
            )
        }
        val mask = roundedBox(Color.WHITE, Color.TRANSPARENT, 0, radius)
        return RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), states, mask)
    }

    private class SourceAdapter(
        private val onTap: (Source) -> Unit,
        private val onLongPress: (Source) -> Unit
    ) : RecyclerView.Adapter<SourceAdapter.SourceViewHolder>() {

        private var items: List<Source> = emptyList()

        fun submitList(newItems: List<Source>) {
            val oldItems = items
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize(): Int = oldItems.size
                override fun getNewListSize(): Int = newItems.size
                override fun areItemsTheSame(oldPos: Int, newPos: Int): Boolean =
                    oldItems[oldPos].id == newItems[newPos].id

                override fun areContentsTheSame(oldPos: Int, newPos: Int): Boolean =
                    oldItems[oldPos] == newItems[newPos]
            })
            items = newItems
            diff.dispatchUpdatesTo(this)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SourceViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_source, parent, false)
            return SourceViewHolder(view, onTap, onLongPress)
        }

        override fun onBindViewHolder(holder: SourceViewHolder, position: Int) {
            holder.bind(items[position])
        }

        override fun getItemCount(): Int = items.size

        class SourceViewHolder(
            itemView: View,
            private val onTap: (Source) -> Unit,
            private val onLongPress: (Source) -> Unit
        ) : RecyclerView.ViewHolder(itemView) {

            private val tvName: TextView = itemView.findViewById(R.id.tvSourceName)
            private val tvUrl: TextView = itemView.findViewById(R.id.tvSourceUrl)
            private var currentSource: Source? = null

            init {
                val ctx = itemView.context
                val radius = ctx.resources.getDimension(R.dimen.card_radius)
                val density = ctx.resources.displayMetrics.density
                val surface = ContextCompat.getColor(ctx, R.color.surface)
                val surfaceHigh = ContextCompat.getColor(ctx, R.color.surfaceHigh)
                val divider = ContextCompat.getColor(ctx, R.color.divider)
                val accent = ContextCompat.getColor(ctx, R.color.accent)

                itemView.background = StateListDrawable().apply {
                    addState(
                        intArrayOf(android.R.attr.state_focused),
                        roundedBox(surfaceHigh, accent, (2f * density).toInt().coerceAtLeast(1), radius)
                    )
                    addState(
                        intArrayOf(),
                        roundedBox(surface, divider, (1f * density).toInt().coerceAtLeast(1), radius)
                    )
                }

                itemView.setOnClickListener {
                    currentSource?.let(onTap)
                }
                itemView.setOnLongClickListener {
                    currentSource?.let(onLongPress)
                    true
                }
            }

            fun bind(source: Source) {
                currentSource = source
                tvName.text = source.name
                tvUrl.text = source.url
            }
        }
    }

    companion object {
        private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.*")

        private fun roundedBox(
            fillColor: Int,
            strokeColor: Int,
            strokeWidthPx: Int,
            radiusPx: Float
        ): GradientDrawable {
            return GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(fillColor)
                cornerRadius = radiusPx
                if (strokeWidthPx > 0) {
                    setStroke(strokeWidthPx, strokeColor)
                }
            }
        }
    }
}
