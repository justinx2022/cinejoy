package dev.justin.cinejoy.tv

import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import dev.justin.cinejoy.R
import dev.justin.cinejoy.data.Source

/**
 * RecyclerView adapter rendering 10-foot TV source cards with 1.06x focus scaling
 * and a LayerList accent border on focus. List updates go through [DiffUtil].
 */
class TvSourceAdapter(
    private val onPlay: (Source) -> Unit,
    private val onConfirmDelete: (Source) -> Unit,
) : RecyclerView.Adapter<TvSourceAdapter.ViewHolder>() {

    private val items = mutableListOf<Source>()

    fun submitList(sources: List<Source>) {
        val diffResult = DiffUtil.calculateDiff(DiffCallback(items, sources))
        items.clear()
        items.addAll(sources)
        diffResult.dispatchUpdatesTo(this)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_source_tv, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    private class DiffCallback(
        private val oldList: List<Source>,
        private val newList: List<Source>,
    ) : DiffUtil.Callback() {
        override fun getOldListSize(): Int = oldList.size
        override fun getNewListSize(): Int = newList.size
        override fun areItemsTheSame(oldPos: Int, newPos: Int): Boolean =
            oldList[oldPos].id == newList[newPos].id

        override fun areContentsTheSame(oldPos: Int, newPos: Int): Boolean =
            oldList[oldPos] == newList[newPos]
    }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val titleView: TextView = itemView.findViewById(R.id.tvSourceTitle)
        private val urlView: TextView = itemView.findViewById(R.id.tvSourceUrl)
        private val focusedElevationPx: Float =
            8f * itemView.resources.displayMetrics.density

        private var currentSource: Source? = null

        init {
            itemView.setOnFocusChangeListener { _, hasFocus ->
                applyFocusVisual(hasFocus, animate = true)
            }
            itemView.setOnClickListener {
                currentSource?.let(onPlay)
            }
            itemView.setOnLongClickListener {
                currentSource?.let(onConfirmDelete)
                true
            }
            itemView.setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_UP && keyCode == KeyEvent.KEYCODE_MENU) {
                    currentSource?.let(onConfirmDelete)
                    true
                } else {
                    false
                }
            }
        }

        fun bind(source: Source) {
            currentSource = source
            titleView.text = source.name
            urlView.text = source.url
            applyFocusVisual(itemView.hasFocus(), animate = false)
        }

        private fun applyFocusVisual(hasFocus: Boolean, animate: Boolean) {
            itemView.setBackgroundResource(
                if (hasFocus) R.drawable.tv_card_focus else R.drawable.tv_card_normal
            )
            itemView.elevation = if (hasFocus) focusedElevationPx else 0f

            val targetScale = if (hasFocus) FOCUS_SCALE else 1.0f
            itemView.animate().cancel()
            if (animate) {
                itemView.animate()
                    .scaleX(targetScale)
                    .scaleY(targetScale)
                    .setDuration(FOCUS_ANIM_MS)
                    .start()
            } else {
                itemView.scaleX = targetScale
                itemView.scaleY = targetScale
            }
        }
    }

    private companion object {
        const val FOCUS_SCALE = 1.06f
        const val FOCUS_ANIM_MS = 120L
    }
}
