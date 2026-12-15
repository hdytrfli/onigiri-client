package dev.hdytrfli.onigiri.feature.film.presentation.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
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
) : ViewModel() {
    private val _state = MutableStateFlow(CollectionState())
    val state = _state.asStateFlow()

    private val serializer = CollectionDetailCache.serializer()
    private var currentId: UUID? = null
    private var observeJob: Job? = null
    private var pullRefreshing = false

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
        seed(parentId)
        if (fromPull) pullRefreshing = true
        _state.update { s ->
            s.copy(
                displayFields =
                    ListDisplayField.fromKeys(
                        appPreferences.getValue(appPreferences.listDisplayFields)
                    ),
                isRefreshing = pullRefreshing && s.collection != null,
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
        val id = currentId ?: return
        _state.update { s -> s.copy(collection = s.collection?.copy(played = played)) }
        _state.value.collection?.let { DetailPreviewCache.put(it) }
        viewModelScope.launch {
            runCatching {
                if (played) repository.markAsPlayed(id) else repository.markAsUnplayed(id)
            }
            swrStore.invalidateMediaLists()
        }
    }

    fun setFavorite(favorite: Boolean) {
        val id = currentId ?: return
        _state.update { s -> s.copy(collection = s.collection?.copy(favorite = favorite)) }
        _state.value.collection?.let { DetailPreviewCache.put(it) }
        viewModelScope.launch {
            runCatching {
                if (favorite) repository.markAsFavorite(id) else repository.unmarkAsFavorite(id)
            }
            swrStore.invalidateMediaLists()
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
        val refreshing = entry.isRefreshing && pullRefreshing
        if (!entry.isRefreshing) pullRefreshing = false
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
