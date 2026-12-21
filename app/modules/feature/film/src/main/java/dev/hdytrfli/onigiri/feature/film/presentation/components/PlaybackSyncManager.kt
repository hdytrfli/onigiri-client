package dev.hdytrfli.onigiri.feature.film.presentation.components

import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.home.HomeCache
import dev.hdytrfli.onigiri.feature.film.presentation.media.MediaKind
import dev.hdytrfli.onigiri.feature.film.presentation.media.MediaSection
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.UiText
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.repository.PlaybackEvent
import dev.hdytrfli.onigiri.repository.PlaybackEvents
import dev.hdytrfli.onigiri.swr.QueryKeys
import dev.hdytrfli.onigiri.swr.SwrStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer

/**
 * Keeps the app's progress / continue-watching / next-up data live. Playback reports arrive from
 * the repository after the server and local database were updated; the corresponding item, its
 * parent show/season counts, the Home rows, and the Movies/Shows row caches are refreshed in place
 * without showing a pull-to-refresh state.
 */
@Singleton
class PlaybackSyncManager
@Inject
constructor(
    private val repository: JellyfinRepository,
    private val swrStore: SwrStore,
    private val mediaStateSync: MediaStateSync,
    private val refresher: ItemContentRefresher,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            PlaybackEvents.events.collect { event ->
                when (event) {
                    is PlaybackEvent.Progress -> {
                        propagateItemUpdate(
                            swrStore,
                            mediaStateSync,
                            ItemPatch(
                                itemId = event.itemId,
                                playbackPositionTicks = event.positionTicks,
                            ),
                        )
                    }
                    is PlaybackEvent.Stopped -> handleStopped(event)
                }
            }
        }
    }

    private suspend fun handleStopped(event: PlaybackEvent.Stopped) {
        val finished = event.playedPercentage > 90
        val restarted = event.playedPercentage < 10
        val resultTicks = if (finished || restarted) 0L else event.positionTicks
        // Instant local progress/played update, then authoritative server state and parent counts.
        propagateItemUpdate(
            swrStore,
            mediaStateSync,
            ItemPatch(
                itemId = event.itemId,
                played = finished,
                playbackPositionTicks = resultTicks,
            ),
        )
        refresher.refreshAfterPlayed(event.itemId)
        refreshPlaybackRows()
    }

    private suspend fun refreshPlaybackRows() {
        val resume = runCatching { repository.getResumeItems() }.getOrNull() ?: return
        val nextUp = runCatching { repository.getNextUp() }.getOrNull().orEmpty()

        swrStore.mutate(QueryKeys.Home, HomeCache.serializer()) { cache ->
            cache?.copy(resume = resume, nextUp = nextUp)
        }
        updateSuggestions(MediaKind.Movies, resume, emptyList())
        updateSuggestions(MediaKind.Shows, resume, nextUp)
    }

    private suspend fun updateSuggestions(
        kind: MediaKind,
        resume: List<dev.hdytrfli.onigiri.models.FindroidItem>,
        nextUp: List<FindroidEpisode>,
    ) {
        val resumeItems =
            when (kind) {
                MediaKind.Movies -> resume.filterIsInstance<FindroidMovie>()
                MediaKind.Shows -> resume.filterIsInstance<FindroidEpisode>()
            }
        val nextUpShows =
            if (kind == MediaKind.Shows) {
                nextUp
                    .map { it.seriesId }
                    .distinct()
                    .mapNotNull { seriesId ->
                        runCatching { repository.getShow(seriesId) }.getOrNull()
                    }
            } else {
                emptyList()
            }
        val playbackSections = buildList {
            if (resumeItems.isNotEmpty()) {
                add(
                    MediaSection(
                        id = "resume",
                        title = UiText.StringResource(FilmR.string.continue_watching),
                        items = resumeItems,
                        useThumbnails = true,
                        showRemainingTime = true,
                    )
                )
            }
            if (nextUpShows.isNotEmpty()) {
                add(
                    MediaSection(
                        id = "next-up",
                        title = UiText.StringResource(FilmR.string.next_up),
                        items = nextUpShows,
                    )
                )
            }
        }
        val serializer = ListSerializer(MediaSection.serializer())
        swrStore.mutate(QueryKeys.suggestions(kind.name), serializer) { sections ->
            if (sections == null) {
                null
            } else {
                playbackSections + sections.filterNot { it.id == "resume" || it.id == "next-up" }
            }
        }
    }
}
