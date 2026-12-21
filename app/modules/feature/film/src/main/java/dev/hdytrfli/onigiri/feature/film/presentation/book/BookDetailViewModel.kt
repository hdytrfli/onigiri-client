package dev.hdytrfli.onigiri.feature.film.presentation.book

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemContentRefresher
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemPatch
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaStateSync
import dev.hdytrfli.onigiri.feature.film.presentation.components.patched
import dev.hdytrfli.onigiri.feature.film.presentation.components.propagateItemUpdate
import dev.hdytrfli.onigiri.feature.film.presentation.components.withPatch
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailLoadRunner
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailUiState
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.player.local.music.MusicPlayerManager
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlin.math.ceil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class BookDetailState(
    val item: FindroidBook? = null,
    override val detailsLoaded: Boolean = false,
    override val isRefreshing: Boolean = false,
    override val error: Exception? = null,
    /** 0..1 progression stored by the in-app reader. */
    val readingProgress: Float = 0f,
    /** Approximate pages left, when the reader has recorded a page count. */
    val pagesLeft: Int = 0,
) : DetailUiState

@HiltViewModel
class BookDetailViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val appPreferences: AppPreferences,
    private val swrStore: SwrStore,
    private val playerManager: MusicPlayerManager,
    private val mediaStateSync: MediaStateSync,
    private val refresher: ItemContentRefresher,
) : ViewModel() {
    private val _state = MutableStateFlow(BookDetailState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()
    private var loadStartedFor: UUID? = null

    /** Loads once when opened; returning from a child page keeps the existing state. */
    fun ensureLoaded(bookId: UUID) {
        if (loadStartedFor == bookId) return
        loadStartedFor = bookId
        load(bookId)
    }

    init {
        viewModelScope.launch {
            mediaStateSync.patches.collect { patch ->
                _state.update { s -> s.copy(item = s.item.patched(patch)) }
            }
        }
    }

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(bookId: UUID) {
        val existing = _state.value.item
        if (existing != null) {
            if (existing.id == bookId) return
            _state.update { BookDetailState() }
        }
        DetailPreviewCache.getAs<FindroidBook>(bookId)?.let { cached ->
            _state.update { it.copy(item = cached) }
        }
    }

    fun load(bookId: UUID, fromPull: Boolean = false) {
        seed(bookId)
        loader.launch(
            scope = viewModelScope,
            state = _state,
            fromPull = fromPull,
            hasContent = { it.item != null },
            start = { s, refreshing -> s.copy(error = null, isRefreshing = refreshing) },
            fail = { s, e -> s.copy(error = e, isRefreshing = false) },
        ) {
            val fetched = withContext(Dispatchers.IO) { repository.getItem(bookId) }
            val book = fetched as? FindroidBook ?: throw Exception("Not a book")
            val progress = readerProgress(bookId)
            val pagesLeft = readerPagesLeft(bookId, progress)
            _state.update { s ->
                s.copy(
                    item = book,
                    detailsLoaded = true,
                    isRefreshing = false,
                    error = null,
                    readingProgress = progress,
                    pagesLeft = pagesLeft,
                )
            }
            DetailPreviewCache.put(book)
        }
    }

    fun playAudiobook(item: FindroidBook) {
        val authors =
            item.people
                .filter { it.type == org.jellyfin.sdk.model.api.PersonKind.AUTHOR }
                .ifEmpty { item.people }
                .joinToString(", ") { it.name }
                .takeIf { it.isNotBlank() }
        val song =
            FindroidMusicSong(
                id = item.id,
                name = item.name,
                albumId = null,
                artistId = null,
                albumName = null,
                artistName = authors,
                artistImage = null,
                indexNumber = 1,
                productionYear = item.productionYear,
                runtimeTicks = item.runtimeTicks,
                favorite = item.favorite,
                images = item.images,
            )
        playerManager.playSongs(
            songs = listOf(song),
            isAudiobook = true,
            overview = item.overview,
        )
    }

    fun setPlayed(bookId: UUID, played: Boolean) {
        updateBook(bookId, played = played)
    }

    fun setFavorite(bookId: UUID, favorite: Boolean) {
        updateBook(bookId, favorite = favorite)
    }

    private fun updateBook(
        bookId: UUID,
        played: Boolean? = null,
        favorite: Boolean? = null,
    ) {
        val basePatch =
            ItemPatch(
                itemId = bookId,
                played = played,
                favorite = favorite,
                resetPlaybackPosition = played == true,
            )
        val updated = _state.value.item?.withPatch(basePatch) as? FindroidBook
        val patch = basePatch.copy(item = updated)
        _state.update { s -> s.copy(item = updated) }
        updated?.let { DetailPreviewCache.put(it) }
        propagateItemUpdate(swrStore, mediaStateSync, patch)
        update(refreshPlayedId = bookId.takeIf { played != null }) {
            if (played == true) repository.markAsPlayed(bookId)
            else if (played == false) repository.markAsUnplayed(bookId)
            else if (favorite == true) repository.markAsFavorite(bookId)
            else if (favorite == false) repository.unmarkAsFavorite(bookId)
            if (played == true) {
                appPreferences.sharedPreferences
                    .edit()
                    .remove("reader_locator_$bookId")
                    .remove("reader_page_count_$bookId")
                    .apply()
            }
        }
    }

    private fun update(refreshPlayedId: UUID? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { block() } }
            if (result.isSuccess) {
                refreshPlayedId?.let { refresher.refreshAfterPlayed(it) }
                swrStore.invalidateMediaLists()
            }
        }
    }

    private fun readerPagesLeft(bookId: UUID, progress: Float): Int {
        if (progress <= 0f) return 0
        val total = appPreferences.sharedPreferences.getInt("reader_page_count_$bookId", 0)
        if (total <= 0) return 0
        return ceil((1f - progress) * total).toInt().coerceAtLeast(1)
    }

    private fun readerProgress(bookId: UUID): Float {
        val json =
            appPreferences.sharedPreferences.getString("reader_locator_$bookId", null) ?: return 0f
        return runCatching {
                JSONObject(json)
                    .optJSONObject("locations")
                    ?.optDouble("totalProgression", 0.0)
                    ?.toFloat() ?: 0f
            }
            .getOrDefault(0f)
            .coerceIn(0f, 1f)
    }
}
