package dev.hdytrfli.onigiri.models

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Items already loaded by a list (home rows, cards, search results) are kept here briefly so a
 * detail page can render its header immediately while the network revalidates in the background.
 * Values are overwritten on every navigation to the same id, so stale previews cannot linger.
 */
object ItemPreviewCache {
    private val items = ConcurrentHashMap<String, FindroidItem>()

    fun put(item: FindroidItem) {
        items[item.id.toString()] = item
    }

    fun get(id: UUID): FindroidItem? = items[id.toString()]

    inline fun <reified T : FindroidItem> getAs(id: UUID): T? = get(id) as? T
}
