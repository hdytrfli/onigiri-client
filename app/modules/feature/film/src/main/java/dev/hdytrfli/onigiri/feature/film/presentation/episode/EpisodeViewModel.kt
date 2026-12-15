package dev.hdytrfli.onigiri.feature.film.presentation.episode

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.domain.VideoMetadataParser
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.models.ItemPreviewCache
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.api.PersonKind

@HiltViewModel
class EpisodeViewModel
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val appPreferences: AppPreferences,
    private val videoMetadataParser: VideoMetadataParser,
    private val swrStore: SwrStore,
) : ViewModel() {
    private val _state = MutableStateFlow(EpisodeState())
    val state = _state.asStateFlow()

    lateinit var episodeId: UUID

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(episodeId: UUID) {
        ItemPreviewCache.getAs<FindroidEpisode>(episodeId)?.let { cached ->
            _state.value = _state.value.copy(episode = cached)
        }
    }

    fun loadEpisode(episodeId: UUID, fromPull: Boolean = false) {
        seed(episodeId)
        this.episodeId = episodeId
        viewModelScope.launch {
            _state.emit(
                _state.value.copy(
                    error = null,
                    isRefreshing = fromPull && _state.value.episode != null,
                )
            )
            try {
                val episode = repository.getEpisode(episodeId)
                val source = episode.sources.firstOrNull()
                val videoMetadata = if (source != null) videoMetadataParser.parse(source) else null
                // Aggregate series-level cast & crew with episode-level entries so
                // episodes without their own credits still show the series ones.
                // Episode entries come first, series entries fill in the rest.
                val seriesPeople =
                    try {
                        repository.getShow(episode.seriesId).people
                    } catch (_: Exception) {
                        emptyList()
                    }
                val people =
                    episode.people +
                        seriesPeople.filter { seriesPerson ->
                            episode.people.none { it.id == seriesPerson.id }
                        }
                val actors = getActors(people)
                val guestStars = getGuestStars(people)
                val director = getDirector(people)
                val writers = getWriters(people)
                val showRecommendations =
                    appPreferences.getValue(appPreferences.showRecommendations)
                val moreFromSeason =
                    if (showRecommendations) {
                        runCatching {
                                repository
                                    .getEpisodes(
                                        seriesId = episode.seriesId,
                                        seasonId = episode.seasonId,
                                    )
                                    .filter { it.id != episode.id }
                            }
                            .getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                _state.emit(
                    _state.value.copy(
                        episode = episode,
                        detailsLoaded = true,
                        guestStars = guestStars,
                        videoMetadata = videoMetadata,
                        actors = actors,
                        director = director,
                        writers = writers,
                        moreFromSeason = moreFromSeason,
                        seasonName = episode.seasonName,
                        showRecommendations = showRecommendations,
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

    private suspend fun getActors(people: List<FindroidItemPerson>): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) { people.filter { it.type == PersonKind.ACTOR } }
    }

    private suspend fun getGuestStars(people: List<FindroidItemPerson>): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) {
            people.filter { it.type == PersonKind.GUEST_STAR }
        }
    }

    private suspend fun getDirector(people: List<FindroidItemPerson>): FindroidItemPerson? {
        return withContext(Dispatchers.Default) {
            people.firstOrNull { it.type == PersonKind.DIRECTOR }
        }
    }

    private suspend fun getWriters(people: List<FindroidItemPerson>): List<FindroidItemPerson> {
        return withContext(Dispatchers.Default) { people.filter { it.type == PersonKind.WRITER } }
    }

    fun onAction(action: EpisodeAction) {
        when (action) {
            is EpisodeAction.MarkAsPlayed -> {
                _state.value =
                    _state.value.copy(
                        episode =
                            _state.value.episode?.copy(played = true, playbackPositionTicks = 0)
                    )
                mutate { repository.markAsPlayed(episodeId) }
            }
            is EpisodeAction.UnmarkAsPlayed -> {
                _state.value =
                    _state.value.copy(episode = _state.value.episode?.copy(played = false))
                mutate { repository.markAsUnplayed(episodeId) }
            }
            is EpisodeAction.MarkAsFavorite -> {
                _state.value =
                    _state.value.copy(episode = _state.value.episode?.copy(favorite = true))
                mutate { repository.markAsFavorite(episodeId) }
            }
            is EpisodeAction.UnmarkAsFavorite -> {
                _state.value =
                    _state.value.copy(episode = _state.value.episode?.copy(favorite = false))
                mutate { repository.unmarkAsFavorite(episodeId) }
            }
            else -> Unit
        }
    }

    private fun mutate(block: suspend () -> Unit) {
        viewModelScope.launch {
            if (runCatching { block() }.isSuccess) {
                swrStore.invalidateMediaLists()
            }
        }
    }
}
