package dev.hdytrfli.onigiri.player.local.domain

import androidx.core.net.toUri
import androidx.media3.common.MimeTypes
import dev.hdytrfli.onigiri.models.FindroidChapter
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidSourceType
import dev.hdytrfli.onigiri.models.FindroidSources
import dev.hdytrfli.onigiri.models.FindroidVideo
import dev.hdytrfli.onigiri.models.SortBy
import dev.hdytrfli.onigiri.models.toFindroidVideo
import dev.hdytrfli.onigiri.player.core.domain.models.ExternalSubtitle
import dev.hdytrfli.onigiri.player.core.domain.models.PlayerChapter
import dev.hdytrfli.onigiri.player.core.domain.models.PlayerItem
import dev.hdytrfli.onigiri.player.core.domain.models.TrickplayInfo
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import java.util.UUID
import javax.inject.Inject
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.MediaStreamType
import timber.log.Timber

/** What the player's content sheet is listing for the current queue. */
enum class PlayerQueueKind {
    NONE,
    EPISODES,
    PARTS,
    COLLECTION,
}

/** One row in the player's content sheet, built from the active queue. */
data class PlayerQueueEntry(
    val itemId: UUID,
    val name: String,
    val episodeNumber: Int? = null,
    val partNumber: Int? = null,
    val subtitle: String? = null,
    val thumbnailUri: String? = null,
    val played: Boolean = false,
)

class PlaylistManager @Inject internal constructor(private val repository: JellyfinRepository) {
    private var startItem: FindroidItem? = null
    private var items: List<FindroidItem> = emptyList()
    private val playerItems: MutableList<PlayerItem> = mutableListOf()
    private var queueKind: PlayerQueueKind = PlayerQueueKind.NONE

    /** Poster used for queue rows that carry no image of their own (parts). */
    private var queueThumbnailFallback: String? = null

    /**
     * Series logos are separate items; fetch them once per series and keep them for the queue.
     * Empty means the series has no logo; ConcurrentHashMap forbids null values.
     */
    private val showLogoCache = java.util.concurrent.ConcurrentHashMap<UUID, String>()

    var currentItemIndex: Int = 0

    /** True when the current queue has more than one playable item. */
    private val hasQueue: Boolean
        get() = items.size > 1

    suspend fun getInitialItem(
        itemId: UUID,
        itemKind: BaseItemKind,
        mediaSourceIndex: Int? = null,
        startFromBeginning: Boolean = false,
        shuffle: Boolean = false,
    ): PlayerItem? {
        Timber.d("Retrieving initial player item")

        val initialItem =
            when (itemKind) {
                BaseItemKind.MOVIE -> loadMultiPartVideo(itemId)
                BaseItemKind.VIDEO,
                BaseItemKind.TRAILER,
                BaseItemKind.MUSIC_VIDEO -> loadSingleVideo(itemId)
                BaseItemKind.BOX_SET -> loadCollection(itemId, shuffle)
                BaseItemKind.SERIES -> {
                    val nextUpEpisode = repository.getNextUp(itemId).firstOrNull()

                    val season =
                        if (nextUpEpisode != null) {
                            repository.getSeason(nextUpEpisode.seasonId)
                        } else {
                            val seasons = repository.getSeasons(itemId)
                            if (seasons.isEmpty()) {
                                return null
                            }
                            seasons.first()
                        }

                    val episodes =
                        repository
                            .getEpisodes(
                                seriesId = itemId,
                                seasonId = season.id,
                                fields =
                                    listOf(
                                        ItemFields.CHAPTERS,
                                        ItemFields.TRICKPLAY,
                                        ItemFields.OVERVIEW,
                                    ),
                            )
                            .filter { !it.missing }

                    if (episodes.isEmpty()) {
                        return null
                    }

                    if (shuffle) {
                        items = episodes.shuffled()
                        queueKind = PlayerQueueKind.EPISODES
                        items.first()
                    } else {
                        // Use the matching episode from the fetched list so it carries the
                        // requested fields (e.g. OVERVIEW); getNextUp() does not populate them.
                        val episode =
                            nextUpEpisode?.let { nextUp ->
                                episodes.firstOrNull { it.id == nextUp.id }
                            } ?: episodes.first()
                        items = episodes
                        queueKind = PlayerQueueKind.EPISODES
                        episode
                    }
                }
                BaseItemKind.SEASON -> {
                    val season = repository.getSeason(itemId)
                    val episodes =
                        repository
                            .getEpisodes(
                                seriesId = season.seriesId,
                                seasonId = season.id,
                                fields =
                                    listOf(
                                        ItemFields.CHAPTERS,
                                        ItemFields.TRICKPLAY,
                                        ItemFields.OVERVIEW,
                                    ),
                            )
                            .filter { !it.missing }

                    if (episodes.isEmpty()) {
                        return null
                    }

                    val ordered = if (shuffle) episodes.shuffled() else episodes
                    items = ordered
                    queueKind = PlayerQueueKind.EPISODES
                    ordered.first()
                }
                BaseItemKind.EPISODE -> {
                    val episode = repository.getEpisode(itemId)

                    val episodes =
                        repository
                            .getEpisodes(
                                seriesId = episode.seriesId,
                                seasonId = episode.seasonId,
                                fields =
                                    listOf(
                                        ItemFields.CHAPTERS,
                                        ItemFields.TRICKPLAY,
                                        ItemFields.OVERVIEW,
                                    ),
                            )
                            .filter { !it.missing }

                    items = episodes
                    queueKind = PlayerQueueKind.EPISODES
                    episode
                }
                else -> null
            }

        if (initialItem == null) {
            return null
        }

        startItem = initialItem

        currentItemIndex = items.indexOfFirst { it.id == initialItem.id }.coerceAtLeast(0)

        val playbackPosition =
            if (!startFromBeginning) initialItem.playbackPositionTicks.div(10000) else 0
        val playerItem = initialItem.toPlayerItem(mediaSourceIndex, playbackPosition)
        playerItems.add(playerItem)

        return playerItem
    }

    /**
     * Builds the queue for a multi-part video: the requested item first, followed by the server's
     * additional parts. A single-part video keeps a one-item queue, so next/previous do nothing.
     */
    private suspend fun loadMultiPartVideo(itemId: UUID): FindroidItem? {
        val movie = repository.getMovie(itemId)
        queueThumbnailFallback = movie.images.primary?.toString()

        val additionalParts = runCatching {
            repository.getAdditionalParts(itemId)
        }
            .getOrDefault(emptyList())
        if (additionalParts.isEmpty()) {
            items = listOf(movie)
            queueKind = PlayerQueueKind.NONE
            return movie
        }

        val parts = additionalParts.mapIndexed { index, part ->
            part.toFindroidVideo(repository, partIndex = index + 2)
        }

        items = listOf(movie) + parts
        queueKind = PlayerQueueKind.PARTS
        return movie
    }

    /** A standalone video item (trailer, music video, plain video) with no queue. */
    private suspend fun loadSingleVideo(itemId: UUID): FindroidItem? {
        val item = repository.getItem(itemId) ?: return null
        items = listOf(item)
        queueKind = PlayerQueueKind.NONE
        return item
    }

    /**
     * A collection plays its playable children in release order, the same order the collection page
     * shows them in.
     */
    private suspend fun loadCollection(itemId: UUID, shuffle: Boolean): FindroidItem? {
        val collection = repository.getItem(itemId)
        val children =
            repository
                .getItems(
                    parentId = itemId,
                    sortBy = SortBy.RELEASE_DATE,
                    fields = listOf(ItemFields.OVERVIEW),
                )
                .filter { item ->
                    item is FindroidMovie || item is FindroidEpisode || item is FindroidVideo
                }
                .filter { it.canPlay }

        if (children.isEmpty()) {
            return null
        }

        items = if (shuffle) children.shuffled() else children
        queueKind = PlayerQueueKind.COLLECTION
        queueThumbnailFallback = collection?.images?.primary?.toString()
        return items.first()
    }

    suspend fun getPreviousPlayerItem(): PlayerItem? {
        Timber.d("Retrieving previous player item")

        if (!hasQueue || currentItemIndex <= 0) {
            return null
        }

        val item = items[currentItemIndex - 1]
        val playerItem =
            if (playerItems.firstOrNull { it.itemId == item.id } == null) {
                try {
                    item.toPlayerItem(null, 0L)
                } catch (e: Exception) {
                    Timber.e("Failed to retrieve previous player item: $e")
                    null
                }
            } else {
                null
            }

        if (playerItem != null) {
            playerItems.add(playerItem)
        }

        return playerItem
    }

    suspend fun getNextPlayerItem(): PlayerItem? {
        Timber.d("Retrieving next player item")

        if (!hasQueue || currentItemIndex >= items.lastIndex) {
            return null
        }

        val item = items[currentItemIndex + 1]
        val playerItem =
            if (playerItems.firstOrNull { it.itemId == item.id } == null) {
                try {
                    item.toPlayerItem(null, 0L)
                } catch (e: Exception) {
                    Timber.e("Failed to retrieve next player item: $e")
                    null
                }
            } else {
                null
            }

        if (playerItem != null) {
            playerItems.add(playerItem)
        }

        return playerItem
    }

    fun setCurrentMediaItemIndex(itemId: UUID) {
        currentItemIndex = items.indexOfFirst { it.id == itemId }
    }

    /**
     * Returns the [PlayerItem] for [itemId], converting (and caching) it if it is part of the
     * current list (e.g. the season). Returns null when the item can't be played.
     */
    suspend fun getPlayerItem(itemId: UUID): PlayerItem? {
        playerItems
            .firstOrNull { it.itemId == itemId }
            ?.let {
                return it
            }

        val item = items.firstOrNull { it.id == itemId } ?: return null

        return try {
            item.toPlayerItem(null, 0L).also { playerItems.add(it) }
        } catch (e: Exception) {
            Timber.e("Failed to retrieve player item for $itemId: $e")
            null
        }
    }

    /** Index of [itemId] in the underlying item list (e.g. the season), or -1 when absent. */
    fun getItemIndex(itemId: UUID): Int = items.indexOfFirst { it.id == itemId }

    /** The active queue, in play order, for the player's content sheet. */
    fun getQueueEntries(): List<PlayerQueueEntry> = items.mapIndexed { index, item ->
        val episode = item as? FindroidEpisode
        val isPart = queueKind == PlayerQueueKind.PARTS
        PlayerQueueEntry(
            itemId = item.id,
            name = item.name,
            episodeNumber = episode?.indexNumber,
            partNumber = if (isPart) index + 1 else null,
            subtitle =
                when {
                    isPart -> item.name
                    else -> item.overview.takeIf { it.isNotBlank() }
                },
            thumbnailUri =
                (item.images.primary ?: episode?.images?.showPrimary)?.toString()
                    ?: queueThumbnailFallback,
            played = item.played,
        )
    }

    fun getQueueKind(): PlayerQueueKind = queueKind

    private suspend fun FindroidItem.toPlayerItem(
        mediaSourceIndex: Int?,
        playbackPosition: Long,
    ): PlayerItem {
        Timber.d("Converting FindroidItem ${this.id} to PlayerItem")

        val mediaSources = repository.getMediaSources(id, true)
        val mediaSource =
            if (mediaSourceIndex == null) {
                mediaSources.firstOrNull { it.type == FindroidSourceType.LOCAL } ?: mediaSources[0]
            } else {
                mediaSources[mediaSourceIndex]
            }
        val externalSubtitles =
            mediaSource.mediaStreams
                .filter { mediaStream ->
                    mediaStream.isExternal &&
                        mediaStream.type == MediaStreamType.SUBTITLE &&
                        !mediaStream.path.isNullOrBlank()
                }
                .map { mediaStream ->
                    ExternalSubtitle(
                        mediaStream.title,
                        mediaStream.language,
                        mediaStream.path!!.toUri(),
                        when (mediaStream.codec) {
                            "subrip" -> MimeTypes.APPLICATION_SUBRIP
                            "webvtt" -> MimeTypes.APPLICATION_SUBRIP
                            "ass" -> MimeTypes.TEXT_SSA
                            else -> MimeTypes.TEXT_UNKNOWN
                        },
                    )
                }
        val trickplayInfo =
            when (this) {
                is FindroidSources -> {
                    this.trickplayInfo?.get(mediaSource.id)?.let {
                        TrickplayInfo(
                            width = it.width,
                            height = it.height,
                            tileWidth = it.tileWidth,
                            tileHeight = it.tileHeight,
                            thumbnailCount = it.thumbnailCount,
                            interval = it.interval,
                            bandwidth = it.bandwidth,
                        )
                    }
                }
                else -> null
            }
        return PlayerItem(
            name = name,
            itemId = id,
            mediaSourceId = mediaSource.id,
            mediaSourceUri = mediaSource.path,
            playbackPosition = playbackPosition,
            mediaBitrate = mediaSource.bitrate,
            isLocalSource = mediaSource.type == FindroidSourceType.LOCAL,
            parentIndexNumber = if (this is FindroidEpisode) parentIndexNumber else null,
            indexNumber = if (this is FindroidEpisode) indexNumber else null,
            indexNumberEnd = if (this is FindroidEpisode) indexNumberEnd else null,
            externalSubtitles = externalSubtitles,
            chapters = chapters.toPlayerChapters(),
            trickplayInfo = trickplayInfo,
            logoUri =
                if (this is FindroidEpisode) {
                    val seriesLogo =
                        showLogoCache
                            .getOrPut(seriesId) {
                                runCatching { repository.getShow(seriesId) }
                                    .getOrNull()
                                    ?.images
                                    ?.logo
                                    ?.toString()
                                    .orEmpty()
                            }
                            .takeIf { it.isNotEmpty() }
                    seriesLogo ?: (images.showLogo ?: images.logo)?.toString()
                } else {
                    images.logo?.toString()
                },
            overview = overview,
            year =
                when (this) {
                    is FindroidMovie -> productionYear
                    is FindroidEpisode -> premiereDate?.year
                    else -> null
                },
            communityRating =
                when (this) {
                    is FindroidMovie -> communityRating
                    is FindroidEpisode -> communityRating
                    else -> null
                },
            officialRating =
                when (this) {
                    is FindroidMovie -> officialRating
                    is FindroidEpisode -> officialRating
                    else -> null
                },
        )
    }

    private fun List<FindroidChapter>.toPlayerChapters(): List<PlayerChapter> {
        return this.map { chapter ->
            PlayerChapter(startPosition = chapter.startPosition, name = chapter.name)
        }
    }
}
