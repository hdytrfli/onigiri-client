package dev.hdytrfli.onigiri.models

import dev.hdytrfli.onigiri.repository.JellyfinRepository
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.PlayAccess

/**
 * A plain video item - used for the additional parts of a multi-part video, which the server
 * exposes as separate `Video` items rather than as episodes.
 */
@Serializable
@SerialName("video")
data class FindroidVideo(
    @Serializable(with = UuidSerializer::class) override val id: UUID,
    override val name: String,
    override val originalTitle: String?,
    override val overview: String,
    override val sources: List<FindroidSource>,
    override val played: Boolean,
    override val favorite: Boolean,
    override val canPlay: Boolean,
    override val canDownload: Boolean,
    override val runtimeTicks: Long,
    override val playbackPositionTicks: Long,
    override val unplayedItemCount: Int? = null,
    override val images: FindroidImages,
    override val chapters: List<FindroidChapter>,
    /** 1-based part number within the multi-part group. */
    val partIndex: Int = 0,
    /** The server kind this video came from (Video, Trailer, MusicVideo, ...). */
    val kind: BaseItemKind? = null,
) : FindroidItem

suspend fun BaseItemDto.toFindroidVideo(
    jellyfinRepository: JellyfinRepository,
    partIndex: Int,
    kind: BaseItemKind? = type,
): FindroidVideo {
    return FindroidVideo(
        id = id,
        name = name.orEmpty(),
        originalTitle = originalTitle,
        overview = overview.orEmpty(),
        sources = mediaSources?.map { it.toFindroidSource(jellyfinRepository, id) } ?: emptyList(),
        played = userData?.played == true,
        favorite = userData?.isFavorite == true,
        canPlay = playAccess != PlayAccess.NONE,
        canDownload = canDownload == true,
        runtimeTicks = runTimeTicks ?: 0,
        playbackPositionTicks = userData?.playbackPositionTicks ?: 0,
        images = toFindroidImages(jellyfinRepository),
        chapters = toFindroidChapters(),
        partIndex = partIndex,
        kind = kind,
    )
}
