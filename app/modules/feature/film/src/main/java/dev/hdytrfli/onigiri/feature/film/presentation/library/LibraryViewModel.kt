package dev.hdytrfli.onigiri.feature.film.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.models.CollectionType
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.SortBy
import dev.hdytrfli.onigiri.models.SortOrder
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.swr.QueryKeys
import dev.hdytrfli.onigiri.swr.SwrEntry
import dev.hdytrfli.onigiri.swr.SwrKey
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import org.jellyfin.sdk.model.api.BaseItemKind

@HiltViewModel
class LibraryViewModel
@Inject
constructor(
    private val jellyfinRepository: JellyfinRepository,
    private val appPreferences: AppPreferences,
    private val swrStore: SwrStore,
) : ViewModel() {
    private val _state = MutableStateFlow(LibraryState())
    val state = _state.asStateFlow()

    var parentId: UUID? = null
    lateinit var libraryType: CollectionType
    var genreIds: List<UUID> = emptyList()

    lateinit var sortBy: SortBy
    lateinit var sortOrder: SortOrder

    private var searchQuery: String = ""
    private var searchJob: Job? = null
    private var observeJob: Job? = null
    private var observedKey: SwrKey? = null

    private val serializer = ListSerializer(FindroidItem.serializer())

    fun setup(
        parentId: UUID?,
        libraryType: CollectionType,
        genreIds: List<UUID> = emptyList(),
    ) {
        this.parentId = parentId
        this.libraryType = libraryType
        this.genreIds = genreIds
        sortBy = SortBy.fromString(appPreferences.getValue(appPreferences.sortBy))
        sortOrder = SortOrder.fromString(appPreferences.getValue(appPreferences.sortOrder))
        _state.value =
            _state.value.copy(
                displayFields =
                    ListDisplayField.fromKeys(
                        appPreferences.getValue(appPreferences.listDisplayFields)
                    ),
                sortBy = sortBy,
                sortOrder = sortOrder,
            )
    }

    fun loadItems(force: Boolean = false) {
        val key = currentKey()
        if (key != observedKey) {
            observedKey = key
            observeJob?.cancel()
            observeJob = viewModelScope.launch {
                swrStore.observe(key, serializer).collect(::applyEntry)
            }
        }
        swrStore.refresh(key, serializer, force = force) { fetchItems() }
    }

    /** Loads on entry; the SWR entry supplies cached data and decides whether to revalidate. */
    fun loadItemsIfNeeded() {
        loadItems()
    }

    /** The item whose detail page was last opened; refreshed once when this page resumes. */
    private var openedItemId: UUID? = null

    private fun refreshOpenedItem() {
        val itemId = openedItemId ?: return
        openedItemId = null
        viewModelScope.launch {
            val item =
                try {
                    jellyfinRepository.getItem(itemId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The item is gone, typically deleted from its detail page.
                    null
                }
            if (item == null) {
                // Drop the row instead of keeping an entry the server no longer has.
                loadItems(force = true)
                return@launch
            }
            val key = currentKey()
            swrStore.mutate(key, serializer) { items ->
                items?.map { cached -> if (cached.id == item.id) item else cached }
            }
            _state.value =
                _state.value.copy(
                    items =
                        _state.value.items.map { cached ->
                            if (cached.id == item.id) item else cached
                        }
                )
        }
    }

    private fun applyEntry(entry: SwrEntry<List<FindroidItem>>) {
        val items =
            entry.data
                ?: if (entry.isRefreshing || entry.error != null) {
                    _state.value.items
                } else {
                    emptyList()
                }
        _state.value =
            _state.value.copy(
                items = items,
                isLoading = entry.isRefreshing || (entry.data == null && entry.error == null),
                error = entry.error as? Exception,
            )
    }

    private fun currentKey(): SwrKey =
        QueryKeys.library(
            parentId = parentId,
            libraryType = libraryType,
            sortBy = sortBy,
            sortOrder = sortOrder,
            query = searchQuery,
            genreIds = genreIds,
        )

    private suspend fun fetchItems(): List<FindroidItem> {
        val itemType =
            when (libraryType) {
                CollectionType.Movies -> listOf(BaseItemKind.MOVIE)
                CollectionType.TvShows -> listOf(BaseItemKind.SERIES)
                CollectionType.BoxSets -> listOf(BaseItemKind.BOX_SET)
                CollectionType.Mixed,
                CollectionType.Folders ->
                    listOf(BaseItemKind.FOLDER, BaseItemKind.MOVIE, BaseItemKind.SERIES)
                else -> null
            }

        val recursive = itemType == null || !itemType.contains(BaseItemKind.FOLDER)

        return jellyfinRepository.getItems(
            parentId = parentId,
            includeTypes = itemType,
            recursive = recursive,
            sortBy =
                if (libraryType == CollectionType.TvShows && sortBy == SortBy.DATE_PLAYED) {
                    SortBy.SERIES_DATE_PLAYED
                } else {
                    // Jellyfin uses a different enum for sorting series by date played.
                    sortBy
                },
            sortOrder = sortOrder,
            searchTerm = searchQuery.ifBlank { null },
            genreIds = genreIds.takeIf { it.isNotEmpty() },
        )
    }

    private fun setSorting(sortBy: SortBy, sortOrder: SortOrder) {
        this.sortBy = sortBy
        this.sortOrder = sortOrder
        viewModelScope.launch {
            _state.emit(_state.value.copy(sortBy = sortBy, sortOrder = sortOrder))
            appPreferences.setValue(appPreferences.sortBy, sortBy.toString())
            appPreferences.setValue(appPreferences.sortOrder, sortOrder.toString())
        }
    }

    fun onAction(action: LibraryAction) {
        when (action) {
            is LibraryAction.OnItemClick -> openedItemId = action.item.id
            is LibraryAction.RefreshOpenedItem -> refreshOpenedItem()
            is LibraryAction.RefreshItems -> loadItems(force = true)
            is LibraryAction.ChangeSorting -> {
                if (action.sortBy != this.sortBy || action.sortOrder != this.sortOrder) {
                    setSorting(sortBy = action.sortBy, sortOrder = action.sortOrder)
                    loadItems()
                }
            }
            is LibraryAction.ToggleDisplayField -> {
                val fields = _state.value.displayFields.toMutableSet()
                if (!fields.add(action.field)) {
                    fields.remove(action.field)
                }
                appPreferences.setValue(
                    appPreferences.listDisplayFields,
                    fields.map { it.key }.toSet(),
                )
                _state.value = _state.value.copy(displayFields = fields)
            }
            is LibraryAction.SetSearchQuery -> {
                searchQuery = action.query
                _state.value = _state.value.copy(searchQuery = action.query)
                searchJob?.cancel()
                searchJob = viewModelScope.launch {
                    delay(SEARCH_DEBOUNCE_MS)
                    loadItems()
                }
            }
            is LibraryAction.ToggleSearch -> {
                val expanded = !_state.value.searchExpanded
                if (!expanded) {
                    searchQuery = ""
                    searchJob?.cancel()
                    loadItems()
                }
                _state.value =
                    _state.value.copy(
                        searchExpanded = expanded,
                        searchQuery = if (expanded) _state.value.searchQuery else "",
                    )
            }
            else -> Unit
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
