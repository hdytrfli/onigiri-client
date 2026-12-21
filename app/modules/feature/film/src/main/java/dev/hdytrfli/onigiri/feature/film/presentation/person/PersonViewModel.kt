package dev.hdytrfli.onigiri.feature.film.presentation.person

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaStateSync
import dev.hdytrfli.onigiri.feature.film.presentation.components.patched
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailLoadRunner
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidPerson
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.models.FindroidVideo
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemKind

@HiltViewModel
class PersonViewModel
@Inject
internal constructor(
    private val repository: JellyfinRepository,
    private val mediaStateSync: MediaStateSync,
) : ViewModel() {
    private val _state = MutableStateFlow(PersonState())
    val state = _state.asStateFlow()

    private val loader = DetailLoadRunner()
    private var loadStartedFor: UUID? = null

    /** Loads once when opened; returning from a child page keeps the existing state. */
    fun ensureLoaded(personId: UUID) {
        if (loadStartedFor == personId) return
        loadStartedFor = personId
        load(personId)
    }

    init {
        viewModelScope.launch {
            mediaStateSync.patches.collect { patch ->
                _state.update { s ->
                    s.copy(
                        starredInMovies = s.starredInMovies.patched(patch),
                        starredInShows = s.starredInShows.patched(patch),
                        starredInEpisodes = s.starredInEpisodes.patched(patch),
                        starredInTrailers = s.starredInTrailers.patched(patch),
                        starredInMusicVideos = s.starredInMusicVideos.patched(patch),
                        audiobooks = s.audiobooks.patched(patch),
                        books = s.books.patched(patch),
                    )
                }
            }
        }
    }

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(personId: UUID) {
        val existing = _state.value.person
        if (existing != null) {
            if (existing.id == personId) return
            _state.update { PersonState() }
        }
        DetailPreviewCache.getAs<FindroidPerson>(personId)?.let { cached ->
            _state.update { it.copy(person = cached) }
        }
    }

    fun load(personId: UUID, fromPull: Boolean = false) {
        seed(personId)
        loader.launch(
            scope = viewModelScope,
            state = _state,
            fromPull = fromPull,
            hasContent = { it.person != null },
            start = { s, refreshing -> s.copy(error = null, isRefreshing = refreshing) },
            fail = { s, e -> s.copy(error = e, isRefreshing = false) },
        ) {
            var itemsError: Exception? = null
            val (person, items) =
                coroutineScope {
                    val personDeferred = async { repository.getPerson(personId) }
                    val itemsDeferred = async {
                        try {
                            repository.getPersonItems(
                                personIds = listOf(personId),
                                includeTypes =
                                    listOf(
                                        BaseItemKind.MOVIE,
                                        BaseItemKind.SERIES,
                                        BaseItemKind.EPISODE,
                                        BaseItemKind.MUSIC_VIDEO,
                                        BaseItemKind.TRAILER,
                                        BaseItemKind.BOOK,
                                        BaseItemKind.AUDIO_BOOK,
                                    ),
                                recursive = true,
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            itemsError = e
                            null
                        }
                    }
                    personDeferred.await() to itemsDeferred.await()
                }

            DetailPreviewCache.put(person)
            _state.update { s ->
                if (items == null) {
                    s.copy(
                        person = person,
                        detailsLoaded = s.detailsLoaded,
                        isRefreshing = false,
                        error = itemsError,
                    )
                } else {
                    val movies = items.filterIsInstance<FindroidMovie>()
                    val shows = items.filterIsInstance<FindroidShow>()
                    val episodes = items.filterIsInstance<FindroidEpisode>()
                    val videos = items.filterIsInstance<FindroidVideo>()
                    val booksAndAudiobooks = items.filterIsInstance<FindroidBook>()
                    s.copy(
                        person = person,
                        detailsLoaded = true,
                        starredInMovies = movies,
                        starredInShows = shows,
                        starredInEpisodes = episodes,
                        starredInTrailers = videos.filter { it.kind == BaseItemKind.TRAILER },
                        starredInMusicVideos =
                            videos.filter { it.kind == BaseItemKind.MUSIC_VIDEO },
                        audiobooks = booksAndAudiobooks.filter { it.isAudiobook },
                        books = booksAndAudiobooks.filter { !it.isAudiobook },
                        isRefreshing = false,
                        error = null,
                    )
                }
            }
        }
    }
}
