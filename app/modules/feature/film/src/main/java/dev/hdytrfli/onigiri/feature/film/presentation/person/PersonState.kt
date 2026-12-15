package dev.hdytrfli.onigiri.feature.film.presentation.person

import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailUiState
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidPerson
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.models.FindroidVideo

data class PersonState(
    val person: FindroidPerson? = null,
    override val detailsLoaded: Boolean = false,
    val starredInMovies: List<FindroidMovie> = emptyList(),
    val starredInShows: List<FindroidShow> = emptyList(),
    val starredInEpisodes: List<FindroidEpisode> = emptyList(),
    val starredInTrailers: List<FindroidVideo> = emptyList(),
    val starredInMusicVideos: List<FindroidVideo> = emptyList(),
    val audiobooks: List<FindroidBook> = emptyList(),
    val books: List<FindroidBook> = emptyList(),
    override val error: Exception? = null,
    override val isRefreshing: Boolean = false,
) : DetailUiState
