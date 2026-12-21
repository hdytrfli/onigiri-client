package dev.hdytrfli.onigiri.models

import dev.hdytrfli.onigiri.database.ServerDatabaseDao
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import java.util.UUID
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind

@Serializable
sealed interface FindroidItem {
    val id: UUID
    val name: String
    val originalTitle: String?
    val overview: String
    val played: Boolean
    val favorite: Boolean
    val canPlay: Boolean
    val canDownload: Boolean
    val sources: List<FindroidSource>
    val runtimeTicks: Long
    val playbackPositionTicks: Long
    val unplayedItemCount: Int?
    val images: FindroidImages
    val chapters: List<FindroidChapter>
}

/**
 * Returns a copy with new user-data flags. Cached lists (e.g. Home) use it to reflect a watched or
 * favourite toggle without refetching the whole payload.
 */
fun FindroidItem.withUserData(
    played: Boolean = this.played,
    favorite: Boolean = this.favorite,
): FindroidItem =
    when (this) {
        is FindroidMovie -> copy(played = played, favorite = favorite)
        is FindroidShow -> {
            val unplayed =
                when {
                    played == this.played -> unplayedItemCount
                    played -> 0
                    else -> episodeCount?.takeIf { it > 0 } ?: unplayedItemCount
                }
            copy(played = played, favorite = favorite, unplayedItemCount = unplayed)
        }
        is FindroidEpisode -> copy(played = played, favorite = favorite)
        is FindroidSeason -> {
            val unplayed =
                when {
                    played == this.played -> unplayedItemCount
                    played -> 0
                    else ->
                        episodeCount?.takeIf { it > 0 }
                            ?: episodes.size.takeIf { it > 0 }
                            ?: unplayedItemCount
                }
            copy(played = played, favorite = favorite, unplayedItemCount = unplayed)
        }
        is FindroidBook -> copy(played = played, favorite = favorite)
        is FindroidBoxSet -> copy(played = played, favorite = favorite)
        is FindroidCollection -> copy(played = played, favorite = favorite)
        is FindroidFolder -> copy(played = played, favorite = favorite)
        is FindroidMusicFavorite -> copy(played = played, favorite = favorite)
        is FindroidVideo -> copy(played = played, favorite = favorite)
        else -> this
    }

/** Returns a copy with a new resume position, for optimistic watched toggles in cached lists. */
fun FindroidItem.withPlaybackPosition(ticks: Long): FindroidItem =
    when (this) {
        is FindroidMovie -> copy(playbackPositionTicks = ticks)
        is FindroidShow -> copy(playbackPositionTicks = ticks)
        is FindroidEpisode -> copy(playbackPositionTicks = ticks)
        is FindroidSeason -> copy(playbackPositionTicks = ticks)
        is FindroidBook -> copy(playbackPositionTicks = ticks)
        is FindroidBoxSet -> copy(playbackPositionTicks = ticks)
        is FindroidCollection -> copy(playbackPositionTicks = ticks)
        is FindroidFolder -> copy(playbackPositionTicks = ticks)
        is FindroidMusicFavorite -> copy(playbackPositionTicks = ticks)
        is FindroidVideo -> copy(playbackPositionTicks = ticks)
        else -> this
    }

suspend fun BaseItemDto.toFindroidItem(
    jellyfinRepository: JellyfinRepository,
    serverDatabase: ServerDatabaseDao? = null,
): FindroidItem? {
    return when (type) {
        BaseItemKind.MOVIE -> toFindroidMovie(jellyfinRepository, serverDatabase)
        BaseItemKind.EPISODE -> toFindroidEpisode(jellyfinRepository)
        BaseItemKind.VIDEO,
        BaseItemKind.MUSIC_VIDEO,
        BaseItemKind.TRAILER -> toFindroidVideo(jellyfinRepository, partIndex = 0)
        BaseItemKind.SEASON -> toFindroidSeason(jellyfinRepository)
        BaseItemKind.SERIES -> toFindroidShow(jellyfinRepository)
        BaseItemKind.BOX_SET -> toFindroidBoxSet(jellyfinRepository)
        BaseItemKind.BOOK ->
            if (isListableBook() || isAudiobookItem())
                toFindroidBook(jellyfinRepository, serverDatabase)
            else null
        BaseItemKind.AUDIO_BOOK -> toFindroidBook(jellyfinRepository, serverDatabase)
        BaseItemKind.FOLDER -> toFindroidFolder(jellyfinRepository)
        else -> null
    }
}

fun FindroidItem.isDownloading(): Boolean {
    return sources
        .filter { it.type == FindroidSourceType.LOCAL }
        .any { it.path.endsWith(".download") }
}

fun FindroidItem.isDownloaded(): Boolean {
    return sources
        .filter { it.type == FindroidSourceType.LOCAL }
        .any { !it.path.endsWith(".download") }
}
