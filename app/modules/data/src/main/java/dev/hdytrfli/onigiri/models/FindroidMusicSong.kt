package dev.hdytrfli.onigiri.models

import android.net.Uri
import java.util.UUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.MediaStreamType

@Serializable
@SerialName("musicSong")
data class FindroidMusicSong(
    @Serializable(with = UuidSerializer::class) val id: UUID,
    val name: String,
    @Serializable(with = UuidSerializer::class) val albumId: UUID?,
    @Serializable(with = UuidSerializer::class) val artistId: UUID?,
    val albumName: String?,
    val artistName: String?,
    @Serializable(with = UriSerializer::class) val artistImage: Uri?,
    val indexNumber: Int?,
    val productionYear: Int?,
    val runtimeTicks: Long,
    val container: String? = null,
    val bitrate: Int? = null,
    val audioCodec: String? = null,
    val audioProfile: String? = null,
    val audioChannels: Int? = null,
    val audioChannelLayout: String? = null,
    val audioSampleRate: Int? = null,
    val audioBitrate: Int? = null,
    val favorite: Boolean,
    val images: FindroidImages,
)

fun BaseItemDto.toFindroidMusicSong(
    repository: dev.hdytrfli.onigiri.repository.JellyfinRepository
): FindroidMusicSong {
    val baseImages = toFindroidImages(repository)
    val albumImage =
        if (baseImages.primary == null && albumId != null) {
            albumPrimaryImageTag?.let {
                buildItemImageUrl(
                    repository.getBaseUrl(),
                    albumId!!,
                    ImageType.PRIMARY,
                    tag = it,
                )
            }
        } else {
            null
        }

    val artistId = albumArtists?.firstOrNull()?.id ?: artistItems?.firstOrNull()?.id
    val artistImage = artistId?.let {
        buildItemImageUrl(repository.getBaseUrl(), it, ImageType.PRIMARY)
    }

    val source = mediaSources?.firstOrNull()
    val audioStream = source?.mediaStreams?.firstOrNull { it.type == MediaStreamType.AUDIO }

    return FindroidMusicSong(
        id = id,
        name = name.orEmpty(),
        albumId = albumId,
        artistId = artistId,
        albumName = album,
        artistName =
            albumArtist
                ?: albumArtists?.firstOrNull()?.name
                ?: artistItems?.firstOrNull()?.name
                ?: artists?.joinToString(", "),
        artistImage = artistImage,
        indexNumber = indexNumber,
        productionYear = productionYear,
        runtimeTicks = runTimeTicks ?: 0,
        container = resolveContainer(container ?: source?.container, path),
        bitrate = source?.bitrate ?: audioStream?.bitRate,
        audioCodec = audioStream?.codec,
        audioProfile = audioStream?.profile,
        audioChannels = audioStream?.channels,
        audioChannelLayout = audioStream?.channelLayout,
        audioSampleRate = audioStream?.sampleRate,
        audioBitrate = audioStream?.bitRate,
        favorite = userData?.isFavorite == true,
        images = baseImages.copy(primary = baseImages.primary ?: albumImage),
    )
}
