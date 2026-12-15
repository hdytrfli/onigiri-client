package dev.hdytrfli.onigiri.feature.film.presentation.person

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidMovie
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
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemKind

@HiltViewModel
class PersonViewModel @Inject internal constructor(private val repository: JellyfinRepository) :
    ViewModel() {
    private val _state = MutableStateFlow(PersonState())
    val state = _state.asStateFlow()

    fun loadPerson(personId: UUID, fromPull: Boolean = false) {
        viewModelScope.launch {
            _state.emit(
                _state.value.copy(
                    error = null,
                    isRefreshing = fromPull && _state.value.person != null,
                )
            )
            try {
                val (person, items) =
                    coroutineScope {
                        val personDeferred = async { repository.getPerson(personId) }
                        val itemsDeferred = async {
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
                        }
                        personDeferred.await() to itemsDeferred.await()
                    }

                val movies = items.filterIsInstance<FindroidMovie>()
                val shows = items.filterIsInstance<FindroidShow>()
                val episodes = items.filterIsInstance<FindroidEpisode>()
                val videos = items.filterIsInstance<FindroidVideo>()
                val booksAndAudiobooks = items.filterIsInstance<FindroidBook>()

                _state.emit(
                    _state.value.copy(
                        person = person,
                        starredInMovies = movies,
                        starredInShows = shows,
                        starredInEpisodes = episodes,
                        starredInTrailers = videos.filter { it.kind == BaseItemKind.TRAILER },
                        starredInMusicVideos =
                            videos.filter { it.kind == BaseItemKind.MUSIC_VIDEO },
                        audiobooks = booksAndAudiobooks.filter { it.isAudiobook },
                        books = booksAndAudiobooks.filter { !it.isAudiobook },
                        isRefreshing = false,
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.emit(_state.value.copy(error = e, isRefreshing = false))
            }
        }
    }
}
