package dev.hdytrfli.onigiri.feature.film.presentation.book

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.models.ItemPreviewCache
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class BookDetailState(
    val item: FindroidBook? = null,
    val detailsLoaded: Boolean = false,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: Exception? = null,
    /** 0..1 progression stored by the in-app reader. */
    val readingProgress: Float = 0f,
    /** Approximate pages left, when the reader has recorded a page count. */
    val pagesLeft: Int = 0,
)

@HiltViewModel
class BookDetailViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val appPreferences: AppPreferences,
    private val swrStore: SwrStore,
    private val playerManager: MusicPlayerManager,
) : ViewModel() {
    private val _state = MutableStateFlow(BookDetailState())
    val state = _state.asStateFlow()

    private var loadedId: UUID? = null

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(bookId: UUID) {
        ItemPreviewCache.getAs<FindroidBook>(bookId)?.let { cached ->
            _state.value = _state.value.copy(item = cached)
        }
    }

    fun load(bookId: UUID, force: Boolean = false, fromPull: Boolean = false) {
        seed(bookId)
        if (!force && loadedId == bookId) return
        loadedId = bookId
        viewModelScope.launch {
            _state.value =
                _state.value.copy(
                    isLoading = _state.value.item == null,
                    isRefreshing = fromPull && _state.value.item != null,
                    error = null,
                )
            val result = withContext(Dispatchers.IO) { runCatching { repository.getItem(bookId) } }
            val book = result.getOrNull() as? FindroidBook
            _state.value =
                if (book != null) {
                    val progress = readerProgress(bookId)
                    BookDetailState(
                        item = book,
                        detailsLoaded = true,
                        isLoading = false,
                        isRefreshing = false,
                        readingProgress = progress,
                        pagesLeft = readerPagesLeft(bookId, progress),
                    )
                } else {
                    BookDetailState(
                        isLoading = false,
                        isRefreshing = false,
                        error = result.exceptionOrNull() as? Exception ?: Exception("Not a book"),
                    )
                }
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
        _state.value =
            _state.value.copy(
                item = _state.value.item?.copy(played = played, playbackPositionTicks = 0)
            )
        update {
            if (played) repository.markAsPlayed(bookId) else repository.markAsUnplayed(bookId)
            if (played) {
                appPreferences.sharedPreferences
                    .edit()
                    .remove("reader_locator_$bookId")
                    .remove("reader_page_count_$bookId")
                    .apply()
            }
        }
    }

    fun setFavorite(bookId: UUID, favorite: Boolean) {
        _state.value = _state.value.copy(item = _state.value.item?.copy(favorite = favorite))
        update {
            if (favorite) repository.markAsFavorite(bookId) else repository.unmarkAsFavorite(bookId)
        }
    }

    private fun update(block: suspend () -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { block() } }
            if (result.isSuccess) {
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
