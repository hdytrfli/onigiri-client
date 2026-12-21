package dev.hdytrfli.onigiri.feature.film.presentation.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemContentRefresher
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemPatch
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaStateSync
import dev.hdytrfli.onigiri.feature.film.presentation.components.patched
import dev.hdytrfli.onigiri.feature.film.presentation.components.propagateItemUpdate
import dev.hdytrfli.onigiri.feature.film.presentation.components.withPatch
import dev.hdytrfli.onigiri.feature.film.presentation.library.ListDisplayField
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidBoxSet
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.SortBy
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.swr.QueryKeys
import dev.hdytrfli.onigiri.swr.SwrEntry
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data class CollectionDetailCache(
    val collection: FindroidBoxSet? = null,
    val items: List<FindroidItem> = emptyList(),
)

@HiltViewModel
class CollectionViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val appPreferences: AppPreferences,
    private val swrStore: SwrStore,
    private val mediaStateSync: MediaStateSync,
    private val refresher: ItemContentRefresher,
) : ViewModel() {
    private val _state = MutableStateFlow(CollectionState())
    val state = _state.asStateFlow()

    private val serializer = CollectionDetailCache.serializer()
    private var currentId: UUID? = null
    private var observeJob: Job? = null
    private var loadStartedFor: UUID? = null

    /** Loads once when opened; returning from a child page keeps the existing state. */
    fun ensureLoaded(parentId: UUID) {
        if (loadStartedFor == parentId) return
        loadStartedFor = parentId
        load(parentId)
    }

    init {
        viewModelScope.launch {
            mediaStateSync.patches.collect { patch ->
                _state.update { s ->
                    s.copy(
                        collection = s.collection.patched(patch),
                        items = s.items.patched(patch),
                    )
                }
            }
        }
    }

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(parentId: UUID) {
        val current = _state.value
        val existing = current.collection
        if (existing != null) {
            if (existing.id == parentId) return
            _state.update { CollectionState(displayFields = it.displayFields) }
        }
        DetailPreviewCache.getAs<FindroidBoxSet>(parentId)?.let { cached ->
            _state.update { it.copy(collection = cached) }
        }
    }

    fun load(parentId: UUID, fromPull: Boolean = false) {
        loadStartedFor = parentId
        seed(parentId)
        _state.update { s ->
            s.copy(
                displayFields =
                    ListDisplayField.fromKeys(
                        appPreferences.getValue(appPreferences.listDisplayFields)
                    ),
                error = null,
            )
        }
        observe(parentId)
        swrStore.refresh(QueryKeys.collection(parentId), serializer, force = fromPull) {
            fetchCollection(parentId)
        }
    }

    /** Toggles a card field (year/rating/age rating) for every list, like the library screens. */
    fun toggleDisplayField(field: ListDisplayField) {
        val fields = _state.value.displayFields.toMutableSet()
        if (!fields.add(field)) {
            fields.remove(field)
        }
        appPreferences.setValue(
            appPreferences.listDisplayFields,
            fields.map { it.key }.toSet(),
        )
        _state.update { it.copy(displayFields = fields) }
    }

    /** Toggles the whole collection's watched state without reloading the detail page. */
    fun setPlayed(played: Boolean) {
        updateCollection(played = played, resetPosition = played)
    }

    fun setFavorite(favorite: Boolean) {
        updateCollection(favorite = favorite)
    }

    private fun updateCollection(
        played: Boolean? = null,
        favorite: Boolean? = null,
        resetPosition: Boolean = false,
    ) {
        val id = currentId ?: return
        val basePatch =
            ItemPatch(
                itemId = id,
                played = played,
                favorite = favorite,
                resetPlaybackPosition = resetPosition,
            )
        val updated = _state.value.collection?.withPatch(basePatch) as? FindroidBoxSet
        val patch = basePatch.copy(item = updated)
        _state.update { s -> s.copy(collection = updated) }
        updated?.let { DetailPreviewCache.put(it) }
        propagateItemUpdate(swrStore, mediaStateSync, patch)
        viewModelScope.launch {
            val result = runCatching {
                when {
                    played == true -> repository.markAsPlayed(id)
                    played == false -> repository.markAsUnplayed(id)
                    favorite == true -> repository.markAsFavorite(id)
                    favorite == false -> repository.unmarkAsFavorite(id)
                }
            }
            if (result.isSuccess) {
                if (played != null) refresher.refreshAfterPlayed(id)
                swrStore.invalidateMediaLists()
            } else {
                val revert =
                    ItemPatch(
                        itemId = id,
                        replacement = updated,
                    )
                val reverted = updated?.withPatch(revert) as? FindroidBoxSet
                _state.update { s -> s.copy(collection = reverted) }
                reverted?.let { DetailPreviewCache.put(it) }
                propagateItemUpdate(swrStore, mediaStateSync, revert.copy(item = reverted))
            }
        }
    }

    private fun observe(parentId: UUID) {
        if (currentId == parentId) return
        currentId = parentId
        _state.update { s ->
            if (s.collection?.id == parentId) {
                s.copy(error = null)
            } else {
                s.copy(
                    collection = null,
                    items = emptyList(),
                    detailsLoaded = false,
                    error = null,
                )
            }
        }
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            swrStore.observe(QueryKeys.collection(parentId), serializer).collect(::applyEntry)
        }
    }

    private fun applyEntry(entry: SwrEntry<CollectionDetailCache>) {
        val refreshing = entry.isRefreshing
        val cache = entry.data
        if (cache != null) {
            cache.collection?.let { DetailPreviewCache.put(it) }
            _state.update { s ->
                val collection = cache.collection ?: s.collection
                s.copy(
                    collection = collection,
                    detailsLoaded = (cache.collection != null) || s.detailsLoaded,
                    items = cache.items,
                    isRefreshing = refreshing && collection != null,
                    error = entry.error as? Exception,
                )
            }
            return
        }
        _state.update { s ->
            s.copy(
                isRefreshing = refreshing,
                error = entry.error as? Exception,
            )
        }
    }

    private suspend fun fetchCollection(parentId: UUID): CollectionDetailCache {
        val collection =
            repository.getItem(parentId) as? FindroidBoxSet ?: error("Not a collection")
        val items = repository.getItems(parentId = parentId, sortBy = SortBy.RELEASE_DATE)
        DetailPreviewCache.put(collection)
        return CollectionDetailCache(collection = collection, items = items)
    }
}
