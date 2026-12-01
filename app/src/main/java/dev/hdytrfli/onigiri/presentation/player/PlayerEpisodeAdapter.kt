package dev.hdytrfli.onigiri.presentation.player

import android.content.Context
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.TextView
import coil3.load
import dev.hdytrfli.onigiri.R
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.player.local.domain.PlayerQueueEntry
import java.util.UUID

/** A single row in the player's content sheet (episodes, parts, or collection items). */
class PlayerEpisodeAdapter(
    private val context: Context,
    private val onClick: (PlayerQueueEntry) -> Unit,
) : BaseAdapter() {
    private val items = mutableListOf<PlayerQueueEntry>()
    private var currentId: UUID? = null

    fun submit(newItems: List<PlayerQueueEntry>, currentItemId: UUID?) {
        items.clear()
        items.addAll(newItems)
        currentId = currentItemId
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size

    override fun getItem(position: Int): PlayerQueueEntry = items[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view =
            convertView
                ?: LayoutInflater.from(context).inflate(R.layout.item_player_episode, parent, false)

        val entry = items[position]
        val isCurrent = entry.itemId == currentId

        view.findViewById<ImageView>(R.id.episode_current_play).visibility =
            if (isCurrent) View.VISIBLE else View.GONE

        val titleView = view.findViewById<TextView>(R.id.episode_title)
        titleView.text =
            when {
                entry.partNumber != null ->
                    context.getString(R.string.player_part_name, entry.partNumber)
                entry.episodeNumber != null ->
                    context.getString(CoreR.string.episode_name, entry.episodeNumber, entry.name)
                else -> entry.name
            }

        val overviewView = view.findViewById<TextView>(R.id.episode_overview)
        if (entry.subtitle.isNullOrBlank()) {
            overviewView.visibility = View.GONE
        } else {
            overviewView.visibility = View.VISIBLE
            overviewView.text = entry.subtitle
        }

        view.findViewById<ImageView>(R.id.episode_played).visibility =
            if (entry.played) View.VISIBLE else View.GONE

        val thumbnail = view.findViewById<ImageView>(R.id.episode_thumbnail)
        var imageUri = entry.thumbnailUri?.let(Uri::parse)

        // Ugly workaround to append the files directory when loading local images
        if (imageUri?.scheme == null) {
            imageUri =
                Uri.Builder()
                    .appendEncodedPath("${context.filesDir}")
                    .appendEncodedPath(imageUri?.path)
                    .build()
        }
        thumbnail.load(imageUri)

        view.setOnClickListener { onClick(entry) }

        return view
    }
}
