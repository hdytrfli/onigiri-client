package dev.hdytrfli.onigiri.feature.film.presentation.person

import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidPerson
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.models.FindroidVideo

data class PersonState(
    val person: FindroidPerson? = null,
    val starredInMovies: List<FindroidMovie> = emptyList(),
    val starredInShows: List<FindroidShow> = emptyList(),
    val starredInEpisodes: List<FindroidEpisode> = emptyList(),
    val starredInTrailers: List<FindroidVideo> = emptyList(),
    val starredInMusicVideos: List<FindroidVideo> = emptyList(),
    val audiobooks: List<FindroidBook> = emptyList(),
    val books: List<FindroidBook> = emptyList(),
    val error: Exception? = null,
    val isRefreshing: Boolean = false,
)
