package dev.hdytrfli.onigiri.models

import dev.hdytrfli.onigiri.core.Constants
import dev.hdytrfli.onigiri.core.R as CoreR

data class CollectionSection(val id: Int, val name: UiText, var items: List<FindroidItem>)

/**
 * Splits a flat item list into the Movies, Shows, Episodes, Books, Audiobooks, Songs, Albums,
 * Artists and Collections sections shared by the Favorites and Downloads pages, in the same order
 * as global search. Every kind gets its own header and the grid gives episodes their 16:9 thumbnail
 * density while poster kinds keep the poster grid; empty sections are dropped.
 */
fun mediaSections(items: List<FindroidItem>): List<CollectionSection> {
    if (items.isEmpty()) return emptyList()
    val music = items.filterIsInstance<FindroidMusicFavorite>()
    val songs = music.filter { it.kind == MusicFavoriteKind.Song }
    val albums = music.filter { it.kind == MusicFavoriteKind.Album }
    val artists = music.filter { it.kind == MusicFavoriteKind.Artist }
    val episodes = items.filter { it is FindroidEpisode }
    val shows = items.filter { it is FindroidShow || it is FindroidSeason }
    val books = items.filter { it is FindroidBook && !it.isAudiobook }
    val audiobooks = items.filter { it is FindroidBook && it.isAudiobook }
    val collections = items.filter { it is FindroidBoxSet || it is FindroidCollection }
    val movies = items.filterNot {
        it is FindroidShow ||
            it is FindroidSeason ||
            it is FindroidEpisode ||
            it is FindroidBook ||
            it is FindroidMusicFavorite ||
            it is FindroidBoxSet ||
            it is FindroidCollection
    }
    return buildList {
        if (movies.isNotEmpty()) {
            add(
                CollectionSection(
                    id = Constants.FAVORITE_TYPE_MOVIES,
                    name = UiText.StringResource(CoreR.string.movies_label),
                    items = movies,
                )
            )
        }
        if (shows.isNotEmpty()) {
            add(
                CollectionSection(
                    id = Constants.FAVORITE_TYPE_SHOWS,
                    name = UiText.StringResource(CoreR.string.shows_label),
                    items = shows,
                )
            )
        }
        if (episodes.isNotEmpty()) {
            add(
                CollectionSection(
                    id = Constants.FAVORITE_TYPE_EPISODES,
                    name = UiText.StringResource(CoreR.string.episodes_label),
                    items = episodes,
                )
            )
        }
        if (books.isNotEmpty()) {
            add(
                CollectionSection(
                    id = Constants.FAVORITE_TYPE_BOOKS,
                    name = UiText.StringResource(CoreR.string.books_label),
                    items = books,
                )
            )
        }
        if (audiobooks.isNotEmpty()) {
            add(
                CollectionSection(
                    id = Constants.FAVORITE_TYPE_AUDIOBOOKS,
                    name = UiText.StringResource(CoreR.string.audiobooks_label),
                    items = audiobooks,
                )
            )
        }
        if (songs.isNotEmpty()) {
            add(
                CollectionSection(
                    id = Constants.FAVORITE_TYPE_SONGS,
                    name = UiText.StringResource(CoreR.string.favorite_songs_label),
                    items = songs,
                )
            )
        }
        if (albums.isNotEmpty()) {
            add(
                CollectionSection(
                    id = Constants.FAVORITE_TYPE_ALBUMS,
                    name = UiText.StringResource(CoreR.string.favorite_albums_label),
                    items = albums,
                )
            )
        }
        if (artists.isNotEmpty()) {
            add(
                CollectionSection(
                    id = Constants.FAVORITE_TYPE_ARTISTS,
                    name = UiText.StringResource(CoreR.string.favorite_artists_label),
                    items = artists,
                )
            )
        }
        if (collections.isNotEmpty()) {
            add(
                CollectionSection(
                    id = Constants.FAVORITE_TYPE_COLLECTIONS,
                    name = UiText.StringResource(CoreR.string.collections_label),
                    items = collections,
                )
            )
        }
    }
}
