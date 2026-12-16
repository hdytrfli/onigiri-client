package dev.hdytrfli.onigiri.feature.film.presentation.episode

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.feature.film.domain.VideoMetadataParser
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailLoadRunner
import dev.hdytrfli.onigiri.models.DetailPreviewCache
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.swr.SwrStore
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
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

    private val loader = DetailLoadRunner()

    lateinit var episodeId: UUID

    /** Seed state during composition so cached pages never show the skeleton. */
    fun seed(episodeId: UUID) {
        this.episodeId = episodeId
        val existing = _state.value.episode
        if (existing != null) {
            if (existing.id == episodeId) return
            _state.update { EpisodeState() }
        }
        DetailPreviewCache.getAs<FindroidEpisode>(episodeId)?.let { cached ->
            _state.update { it.copy(episode = cached) }
        }
    }

    fun load(episodeId: UUID, fromPull: Boolean = false) {
        seed(episodeId)
        loader.launch(
            scope = viewModelScope,
            state = _state,
            fromPull = fromPull,
            hasContent = { it.episode != null },
            start = { s, refreshing -> s.copy(error = null, isRefreshing = refreshing) },
            fail = { s, e -> s.copy(error = e, isRefreshing = false) },
        ) {
            val episode = repository.getEpisode(episodeId)
            val showRecommendations = appPreferences.getValue(appPreferences.showRecommendations)
            val (series, moreFromSeason, videoMetadata) =
                coroutineScope {
                    // Aggregate series-level cast & crew with episode-level entries so
                    // episodes without their own credits still show the series ones.
                    // Episode entries come first, series entries fill in the rest.
                    val seriesDeferred = async {
                        try {
                            repository.getShow(episode.seriesId)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                    }
                    val moreFromSeasonDeferred = async {
                        if (!showRecommendations) {
                            emptyList()
                        } else {
                            try {
                                repository
                                    .getEpisodes(
                                        seriesId = episode.seriesId,
                                        seasonId = episode.seasonId,
                                    )
                                    .filter { it.id != episode.id }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                emptyList()
                            }
                        }
                    }
                    val videoMetadataDeferred = async {
                        episode.sources.firstOrNull()?.let { videoMetadataParser.parse(it) }
                    }
                    Triple(
                        seriesDeferred.await(),
                        moreFromSeasonDeferred.await(),
                        videoMetadataDeferred.await(),
                    )
                }
            val seriesPeople = series?.people.orEmpty()
            val people =
                episode.people +
                    seriesPeople.filter { seriesPerson ->
                        episode.people.none { it.id == seriesPerson.id }
                    }
            val actors = getActors(people)
            val guestStars = getGuestStars(people)
            val director = getDirector(people)
            val writers = getWriters(people)
            _state.update { s ->
                s.copy(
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
                    error = null,
                )
            }
            DetailPreviewCache.put(episode)
            series?.let { DetailPreviewCache.put(it) }
            moreFromSeason.forEach { DetailPreviewCache.put(it) }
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
                _state.update { s ->
                    s.copy(episode = s.episode?.copy(played = true, playbackPositionTicks = 0))
                }
                _state.value.episode?.let { DetailPreviewCache.put(it) }
                mutate { repository.markAsPlayed(episodeId) }
            }
            is EpisodeAction.UnmarkAsPlayed -> {
                _state.update { s -> s.copy(episode = s.episode?.copy(played = false)) }
                _state.value.episode?.let { DetailPreviewCache.put(it) }
                mutate { repository.markAsUnplayed(episodeId) }
            }
            is EpisodeAction.MarkAsFavorite -> {
                _state.update { s -> s.copy(episode = s.episode?.copy(favorite = true)) }
                _state.value.episode?.let { DetailPreviewCache.put(it) }
                mutate { repository.markAsFavorite(episodeId) }
            }
            is EpisodeAction.UnmarkAsFavorite -> {
                _state.update { s -> s.copy(episode = s.episode?.copy(favorite = false)) }
                _state.value.episode?.let { DetailPreviewCache.put(it) }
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
