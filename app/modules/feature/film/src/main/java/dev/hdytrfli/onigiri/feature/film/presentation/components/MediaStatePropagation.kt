package dev.hdytrfli.onigiri.feature.film.presentation.components

import dev.hdytrfli.onigiri.feature.film.presentation.books.BooksCache
import dev.hdytrfli.onigiri.feature.film.presentation.collection.CollectionDetailCache
import dev.hdytrfli.onigiri.feature.film.presentation.collection.CollectionsCache
import dev.hdytrfli.onigiri.feature.film.presentation.home.HomeCache
import dev.hdytrfli.onigiri.feature.film.presentation.media.MediaSection
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidBoxSet
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMusicAlbum
import dev.hdytrfli.onigiri.models.FindroidMusicArtist
import dev.hdytrfli.onigiri.models.FindroidMusicFavorite
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.models.GenreSection
import dev.hdytrfli.onigiri.models.MusicFavoriteKind
import dev.hdytrfli.onigiri.models.withPlaybackPosition
import dev.hdytrfli.onigiri.models.withUserData
import dev.hdytrfli.onigiri.swr.QueryKeys
import dev.hdytrfli.onigiri.swr.SwrKey
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * One optimistic user-data change. [item] is the latest known item copy so lists that do not
 * contain it yet (the Favorites cache) can add it immediately as well.
 */
data class ItemPatch(
    val itemId: UUID,
    val favorite: Boolean? = null,
    val played: Boolean? = null,
    val resetPlaybackPosition: Boolean = false,
    val item: FindroidItem? = null,
)

/**
 * App-wide in-memory update stream. Detail ViewModels keep their loaded lists in state instead of
 * observing SWR, so they subscribe to this to rewrite matching items in place: scroll position,
 * order and recommendation rows stay untouched while the card reflects the new state at once.
 */
@Singleton
class MediaStateSync @Inject constructor() {
    private val _patches = MutableSharedFlow<ItemPatch>(extraBufferCapacity = 64)
    val patches: SharedFlow<ItemPatch> = _patches.asSharedFlow()

    fun publish(patch: ItemPatch) {
        _patches.tryEmit(patch)
    }
}

/** Applies the optimistic user-data fields while preserving the concrete item type. */
fun FindroidItem.withPatch(patch: ItemPatch): FindroidItem {
    var updated = this
    if (patch.played != null) {
        updated = updated.withUserData(played = patch.played)
        if (patch.played && patch.resetPlaybackPosition) {
            updated = updated.withPlaybackPosition(0)
        }
    }
    if (patch.favorite != null) {
        updated = updated.withUserData(favorite = patch.favorite)
    }
    return updated
}

@Suppress("UNCHECKED_CAST")
fun <T : FindroidItem> T?.patched(patch: ItemPatch): T? {
    val current = this ?: return null
    if (current.id != patch.itemId) return current
    return current.withPatch(patch) as T
}

@Suppress("UNCHECKED_CAST")
fun <T : FindroidItem> List<T>.patched(patch: ItemPatch): List<T> {
    if (none { it.id == patch.itemId }) return this
    return map { item -> if (item.id == patch.itemId) item.withPatch(patch) as T else item }
}

/**
 * Updates the detail preview cache, every cached SWR payload containing the item, and publishes the
 * same patch to active detail ViewModels. Everything happens in place; no list is refetched.
 */
fun propagateItemUpdate(
    swrStore: SwrStore,
    mediaStateSync: MediaStateSync? = null,
    patch: ItemPatch,
) {
    when (val cached = DetailPreviewCache.get(patch.itemId)) {
        is FindroidItem -> DetailPreviewCache.put(cached.withPatch(patch))
        is FindroidMusicAlbum ->
            patch.favorite?.let { DetailPreviewCache.put(cached.copy(favorite = it)) }
        is FindroidMusicArtist ->
            patch.favorite?.let { DetailPreviewCache.put(cached.copy(favorite = it)) }
    }
    swrStore.mutateCachedPayloads { key, payload -> transformPayload(key, payload, patch) }
    mediaStateSync?.publish(patch)
}

private fun transformPayload(key: SwrKey, payload: Any?, patch: ItemPatch): Any? =
    when (payload) {
        is HomeCache -> {
            val suggestions = payload.suggestions.patched(patch)
            val resume = payload.resume.patched(patch)
            val nextUp = payload.nextUp.patched(patch)
            val latestBooks = payload.latestBooks.patched(patch)
            val latestAudiobooks = payload.latestAudiobooks.patched(patch)
            var viewsChanged = false
            val views =
                payload.views.map { view ->
                    val items = view.items.patched(patch)
                    if (items === view.items) {
                        view
                    } else {
                        viewsChanged = true
                        view.copy(items = items)
                    }
                }
            if (
                suggestions === payload.suggestions &&
                    resume === payload.resume &&
                    nextUp === payload.nextUp &&
                    latestBooks === payload.latestBooks &&
                    latestAudiobooks === payload.latestAudiobooks &&
                    !viewsChanged
            ) {
                payload
            } else {
                payload.copy(
                    suggestions = suggestions,
                    resume = resume,
                    nextUp = nextUp,
                    latestBooks = latestBooks,
                    latestAudiobooks = latestAudiobooks,
                    views = views,
                )
            }
        }
        is BooksCache -> {
            val books = payload.books.patched(patch)
            if (books === payload.books) payload else payload.copy(books = books)
        }
        is CollectionsCache -> {
            val items = payload.items.patched(patch)
            if (items === payload.items) payload else payload.copy(items = items)
        }
        is CollectionDetailCache -> {
            val items = payload.items.patched(patch)
            val collection =
                payload.collection?.let { collection ->
                    if (collection.id == patch.itemId) {
                        (collection as FindroidItem).withPatch(patch) as? FindroidBoxSet
                            ?: collection
                    } else {
                        collection
                    }
                }
            if (items === payload.items && collection === payload.collection) {
                payload
            } else {
                payload.copy(collection = collection, items = items)
            }
        }
        is List<*> ->
            if (key == QueryKeys.Favorites) {
                transformFavoritesPayload(payload, patch)
            } else {
                transformListPayload(payload, patch)
            }
        else -> payload
    }

private fun transformListPayload(payload: List<*>, patch: ItemPatch): List<*> {
    val first = payload.firstOrNull() ?: return payload
    return when (first) {
        is GenreSection -> {
            var changed = false
            val result = payload.map { entry ->
                if (entry is GenreSection) {
                    val items = entry.items.patched(patch)
                    if (items === entry.items) {
                        entry
                    } else {
                        changed = true
                        entry.copy(items = items)
                    }
                } else {
                    entry
                }
            }
            if (changed) result else payload
        }
        is MediaSection -> {
            var changed = false
            val result = payload.map { entry ->
                if (entry is MediaSection) {
                    val items = entry.items.patched(patch)
                    if (items === entry.items) {
                        entry
                    } else {
                        changed = true
                        entry.copy(items = items)
                    }
                } else {
                    entry
                }
            }
            if (changed) result else payload
        }
        else -> {
            var changed = false
            val result = payload.map { entry ->
                if (entry is FindroidItem && entry.id == patch.itemId) {
                    changed = true
                    entry.withPatch(patch)
                } else {
                    entry
                }
            }
            if (changed) result else payload
        }
    }
}

/**
 * Favorites are a membership list rather than only a state list: removing a favorite drops it from
 * the cached page, and favoriting adds the item so the page reflects it before the server answers.
 * A later refresh replaces the list with the server ordering.
 */
private fun transformFavoritesPayload(payload: List<*>, patch: ItemPatch): List<*> {
    val items = payload.filterIsInstance<FindroidItem>()
    if (items.size != payload.size) return payload
    return when (patch.favorite) {
        false -> {
            val filtered = items.filterNot { it.id == patch.itemId }
            if (filtered.size == items.size) payload else filtered
        }
        true -> {
            if (items.any { it.id == patch.itemId }) {
                val updated = items.patched(patch)
                if (updated === items) payload else updated
            } else {
                val candidate =
                    patch.item?.let { item ->
                        if (item.id == patch.itemId) item.withPatch(patch) else null
                    }
                if (candidate == null) payload else items + candidate
            }
        }
        null -> {
            val updated = items.patched(patch)
            if (updated === items) payload else updated
        }
    }
}

fun FindroidMusicSong.toFindroidMusicFavorite(): FindroidMusicFavorite =
    FindroidMusicFavorite(
        id = id,
        name = name,
        kind = MusicFavoriteKind.Song,
        subtitle = listOfNotNull(artistName, albumName).joinToString(" · "),
        albumId = albumId,
        artistId = artistId,
        overview = "",
        runtimeTicks = runtimeTicks,
        favorite = favorite,
        images = images,
    )

fun FindroidMusicAlbum.toFindroidMusicFavorite(): FindroidMusicFavorite =
    FindroidMusicFavorite(
        id = id,
        name = name,
        kind = MusicFavoriteKind.Album,
        subtitle =
            listOfNotNull(artistName, productionYear?.toString()).joinToString(" · ").ifBlank {
                null
            },
        albumId = id,
        artistId = artistId,
        overview = overview,
        runtimeTicks = runtimeTicks,
        favorite = favorite,
        images = images,
    )

fun FindroidMusicArtist.toFindroidMusicFavorite(): FindroidMusicFavorite =
    FindroidMusicFavorite(
        id = id,
        name = name,
        kind = MusicFavoriteKind.Artist,
        artistId = id,
        overview = overview,
        favorite = favorite,
        images = images.copy(primary = images.primary ?: images.logo),
    )
