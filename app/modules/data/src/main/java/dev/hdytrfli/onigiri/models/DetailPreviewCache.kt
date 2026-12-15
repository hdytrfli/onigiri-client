package dev.hdytrfli.onigiri.models

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * The single preview cache for every detail page. List rows, cards and search results put their
 * item here before navigating, and detail ViewModels also write back the fully loaded item. A
 * detail page seeds its header from this cache and then revalidates silently, so every detail type
 * behaves the same on first open and on back/forward navigation.
 *
 * Values are keyed by item id and overwritten by the newest version of that item.
 */
object DetailPreviewCache {
    private val entries = ConcurrentHashMap<String, Any>()

    fun put(item: FindroidItem) {
        entries[item.id.toString()] = item
    }

    fun put(album: FindroidMusicAlbum) {
        entries[album.id.toString()] = album
    }

    fun put(artist: FindroidMusicArtist) {
        entries[artist.id.toString()] = artist
    }

    fun put(person: FindroidPerson) {
        entries[person.id.toString()] = person
    }

    fun get(id: UUID): Any? = entries[id.toString()]

    inline fun <reified T : Any> getAs(id: UUID): T? = get(id) as? T

    /** Display name of any cached detail item, used to prefill text fields before loading. */
    fun nameOf(id: UUID): String? =
        when (val entry = entries[id.toString()]) {
            is FindroidItem -> entry.name
            is FindroidMusicAlbum -> entry.name
            is FindroidMusicArtist -> entry.name
            is FindroidPerson -> entry.name
            else -> null
        }

    fun clear() {
        entries.clear()
    }
}
