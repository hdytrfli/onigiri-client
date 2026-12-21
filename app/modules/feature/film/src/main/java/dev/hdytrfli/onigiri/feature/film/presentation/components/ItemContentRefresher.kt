package dev.hdytrfli.onigiri.feature.film.presentation.components

import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches an item's latest server copy after a content edit (images, identify, metadata) and
 * publishes it through [propagateItemUpdate]. Active detail pages, every cached SWR list and the
 * Home slider therefore update in place without waiting for a pull refresh or page reload.
 */
@Singleton
class ItemContentRefresher
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val swrStore: SwrStore,
    private val mediaStateSync: MediaStateSync,
) {
    suspend fun refresh(itemId: UUID) {
        val item = runCatching { repository.getItem(itemId) }.getOrNull()
        if (item != null) {
            publishItem(item)
            return
        }
        val album = runCatching { repository.getMusicAlbum(itemId) }.getOrNull()
        if (album != null) {
            propagateItemUpdate(
                swrStore,
                mediaStateSync,
                ItemPatch(itemId = itemId, albumReplacement = album),
            )
            return
        }
        val artist = runCatching { repository.getMusicArtist(itemId) }.getOrNull()
        if (artist != null) {
            propagateItemUpdate(
                swrStore,
                mediaStateSync,
                ItemPatch(itemId = itemId, artistReplacement = artist),
            )
        }
    }

    /**
     * Refreshes the changed item and the parents/children whose played badge and unplayed count
     * depend on it (season -> show, episode -> season + show, show -> seasons).
     */
    suspend fun refreshAfterPlayed(itemId: UUID) {
        val item = runCatching { repository.getItem(itemId) }.getOrNull() ?: return
        publishItem(item)
        when (item) {
            is FindroidSeason -> {
                runCatching { repository.getItem(item.seriesId) }.getOrNull()?.let(::publishItem)
            }
            is FindroidEpisode -> {
                runCatching { repository.getItem(item.seasonId) }.getOrNull()?.let(::publishItem)
                runCatching { repository.getItem(item.seriesId) }.getOrNull()?.let(::publishItem)
            }
            is FindroidShow -> {
                runCatching { repository.getSeasons(item.id) }.getOrNull()?.forEach(::publishItem)
            }
            else -> Unit
        }
    }

    private fun publishItem(item: FindroidItem) {
        propagateItemUpdate(
            swrStore,
            mediaStateSync,
            ItemPatch(itemId = item.id, replacement = item),
        )
    }
}
