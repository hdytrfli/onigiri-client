package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidBoxSet
import dev.hdytrfli.onigiri.models.FindroidChapter
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidExternalUrl
import dev.hdytrfli.onigiri.models.FindroidMediaStream
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidMusicAlbum
import dev.hdytrfli.onigiri.models.FindroidMusicArtist
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.models.FindroidSource
import dev.hdytrfli.onigiri.models.FindroidSourceType
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.components.LabelSublabelDefaults
import dev.hdytrfli.onigiri.ui.components.asLabelStyle
import dev.hdytrfli.onigiri.ui.components.asSublabelStyle
import dev.hdytrfli.onigiri.ui.theme.actionLabel
import dev.hdytrfli.onigiri.ui.theme.spacings
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PersonKind

enum class MediaDetailKind {
    MOVIE,
    EPISODE,
    SERIES,
    SEASON,
    BOOK,
    AUDIOBOOK,
    COLLECTION,
    ALBUM,
    ARTIST,
}

data class MediaDetailSource(
    val name: String,
    val container: String? = null,
    val size: Long? = null,
    val bitrate: Int? = null,
    val runtimeTicks: Long? = null,
    val isLocal: Boolean = false,
    val supportsDirectPlay: Boolean? = null,
    val supportsDirectStream: Boolean? = null,
    val supportsTranscoding: Boolean? = null,
    val defaultAudioStreamIndex: Int? = null,
    val defaultSubtitleStreamIndex: Int? = null,
    val streams: List<FindroidMediaStream> = emptyList(),
)

data class MediaDetailEntry(
    val number: Int? = null,
    val title: String,
    val subtitle: String? = null,
    val runtimeTicks: Long? = null,
    val container: String? = null,
    val audioCodec: String? = null,
    val audioProfile: String? = null,
    val audioChannels: Int? = null,
    val audioChannelLayout: String? = null,
    val audioSampleRate: Int? = null,
    val audioBitrate: Int? = null,
)

data class MediaDetailInfo(
    val name: String,
    val kind: MediaDetailKind,
    val originalTitle: String? = null,
    val seriesName: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val episodeNumberEnd: Int? = null,
    val releaseDate: LocalDateTime? = null,
    val endDate: LocalDateTime? = null,
    val year: Int? = null,
    val runtimeTicks: Long? = null,
    val status: String? = null,
    val officialRating: String? = null,
    val communityRating: Float? = null,
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val productionLocations: List<String> = emptyList(),
    val originalLanguage: String? = null,
    val artistName: String? = null,
    val authors: List<String> = emptyList(),
    val providerIds: Map<String, String> = emptyMap(),
    val externalLinks: List<FindroidExternalUrl> = emptyList(),
    val seasonCount: Int? = null,
    val episodeCount: Int? = null,
    val itemCount: Int? = null,
    val songCount: Int? = null,
    val albumCount: Int? = null,
    val container: String? = null,
    val isReadable: Boolean? = null,
    val isAudiobook: Boolean? = null,
    val sources: List<MediaDetailSource> = emptyList(),
    val entries: List<MediaDetailEntry> = emptyList(),
    val chapters: List<FindroidChapter> = emptyList(),
)

fun FindroidMovie.toMediaDetailInfo(): MediaDetailInfo =
    MediaDetailInfo(
        name = name,
        kind = MediaDetailKind.MOVIE,
        originalTitle = originalTitle,
        releaseDate = premiereDate,
        endDate = endDate,
        year = productionYear,
        runtimeTicks = runtimeTicks.takeIf { it > 0 },
        status = status,
        officialRating = officialRating,
        communityRating = communityRating,
        genres = genres,
        tags = tags,
        studios = studios,
        productionLocations = productionLocations,
        originalLanguage = originalLanguage,
        providerIds = providerIds,
        externalLinks = externalUrls,
        sources = sources.map { it.toMediaDetailSource() },
        chapters = chapters,
    )

fun FindroidEpisode.toMediaDetailInfo(): MediaDetailInfo =
    MediaDetailInfo(
        name = name,
        kind = MediaDetailKind.EPISODE,
        originalTitle = originalTitle,
        seriesName = seriesName.takeIf { it.isNotBlank() },
        seasonNumber = parentIndexNumber.takeIf { it > 0 },
        episodeNumber = indexNumber.takeIf { it > 0 },
        episodeNumberEnd = indexNumberEnd,
        releaseDate = premiereDate,
        year = premiereDate?.year,
        runtimeTicks = runtimeTicks.takeIf { it > 0 },
        officialRating = officialRating,
        communityRating = communityRating,
        genres = genres,
        tags = tags,
        studios = studios,
        productionLocations = productionLocations,
        originalLanguage = originalLanguage,
        providerIds = providerIds,
        externalLinks = externalUrls,
        sources = sources.map { it.toMediaDetailSource() },
        chapters = chapters,
    )

fun FindroidShow.toMediaDetailInfo(): MediaDetailInfo =
    MediaDetailInfo(
        name = name,
        kind = MediaDetailKind.SERIES,
        originalTitle = originalTitle,
        releaseDate = premiereDate,
        endDate = endDate,
        year = productionYear,
        runtimeTicks = runtimeTicks.takeIf { it > 0 },
        status = status,
        officialRating = officialRating,
        communityRating = communityRating,
        genres = genres,
        tags = tags,
        studios = studios,
        productionLocations = productionLocations,
        originalLanguage = originalLanguage,
        providerIds = providerIds,
        externalLinks = externalUrls,
        seasonCount = seasonCount.takeIf { it > 0 } ?: seasons.size.takeIf { it > 0 },
        episodeCount = episodeCount,
    )

fun FindroidSeason.toMediaDetailInfo(
    episodes: List<FindroidEpisode>,
    seriesOfficialRating: String?,
    seriesCommunityRating: Float?,
): MediaDetailInfo =
    MediaDetailInfo(
        name = name,
        kind = MediaDetailKind.SEASON,
        originalTitle = originalTitle,
        seriesName = seriesName.takeIf { it.isNotBlank() },
        seasonNumber = indexNumber.takeIf { it > 0 },
        releaseDate = premiereDate,
        endDate = endDate,
        year = productionYear,
        runtimeTicks = runtimeTicks.takeIf { it > 0 },
        status = status,
        officialRating = officialRating ?: seriesOfficialRating,
        communityRating = communityRating ?: seriesCommunityRating,
        genres = genres,
        tags = tags,
        studios = studios,
        productionLocations = productionLocations,
        originalLanguage = originalLanguage,
        providerIds = providerIds,
        externalLinks = externalUrls,
        episodeCount = episodes.size.takeIf { it > 0 } ?: episodeCount,
    )

fun FindroidBook.toMediaDetailInfo(): MediaDetailInfo {
    val bookAuthors =
        people
            .filter { it.type == PersonKind.AUTHOR }
            .ifEmpty { people }
            .map { it.name }
            .filter { it.isNotBlank() }
            .distinct()
    return MediaDetailInfo(
        name = name,
        kind = if (isAudiobook) MediaDetailKind.AUDIOBOOK else MediaDetailKind.BOOK,
        originalTitle = originalTitle,
        releaseDate = premiereDate,
        year = productionYear ?: premiereDate?.year,
        runtimeTicks = runtimeTicks.takeIf { it > 0 },
        officialRating = officialRating,
        communityRating = communityRating,
        genres = genres,
        tags = tags,
        studios = studios,
        productionLocations = productionLocations,
        originalLanguage = originalLanguage,
        authors = bookAuthors,
        providerIds = providerIds,
        externalLinks = externalUrls,
        container = container,
        isReadable = isReadable,
        isAudiobook = isAudiobook,
        sources = sources.map { it.toMediaDetailSource() },
    )
}

fun FindroidBoxSet.toMediaDetailInfo(): MediaDetailInfo =
    MediaDetailInfo(
        name = name,
        kind = MediaDetailKind.COLLECTION,
        originalTitle = originalTitle,
        genres = genres,
        officialRating = officialRating,
        communityRating = communityRating,
        itemCount = itemCount.takeIf { it > 0 },
    )

fun FindroidMusicAlbum.toMediaDetailInfo(songs: List<FindroidMusicSong>): MediaDetailInfo =
    MediaDetailInfo(
        name = name,
        kind = MediaDetailKind.ALBUM,
        releaseDate = premiereDate,
        year = productionYear ?: premiereDate?.year,
        runtimeTicks = runtimeTicks.takeIf { it > 0 },
        genres = genres,
        tags = tags,
        studios = studios,
        artistName = artistName,
        providerIds = providerIds,
        externalLinks = externalUrls,
        songCount = songCount ?: songs.size.takeIf { it > 0 },
        entries =
            songs.map { song ->
                MediaDetailEntry(
                    number = song.indexNumber,
                    title = song.name,
                    subtitle = song.artistName,
                    runtimeTicks = song.runtimeTicks.takeIf { it > 0 },
                    container = song.container,
                    audioCodec = song.audioCodec,
                    audioProfile = song.audioProfile,
                    audioChannels = song.audioChannels,
                    audioChannelLayout = song.audioChannelLayout,
                    audioSampleRate = song.audioSampleRate,
                    audioBitrate = song.audioBitrate,
                )
            },
    )

fun FindroidMusicArtist.toMediaDetailInfo(): MediaDetailInfo =
    MediaDetailInfo(
        name = name,
        kind = MediaDetailKind.ARTIST,
        genres = genres,
        tags = tags,
        providerIds = providerIds,
        externalLinks = externalUrls,
        albumCount = albumCount,
        songCount = songCount,
    )

private fun FindroidSource.toMediaDetailSource(): MediaDetailSource =
    MediaDetailSource(
        name = name,
        container = container,
        size = size.takeIf { it > 0 },
        bitrate = bitrate,
        runtimeTicks = runTimeTicks,
        isLocal = type == FindroidSourceType.LOCAL,
        supportsDirectPlay = supportsDirectPlay,
        supportsDirectStream = supportsDirectStream,
        supportsTranscoding = supportsTranscoding,
        defaultAudioStreamIndex = defaultAudioStreamIndex,
        defaultSubtitleStreamIndex = defaultSubtitleStreamIndex,
        streams = mediaStreams,
    )

@Composable
fun MediaDetailDialog(
    info: MediaDetailInfo,
    onDismiss: () -> Unit,
) {
    BaseDialog(
        title = stringResource(CoreR.string.media_detail),
        description = info.name,
        onDismiss = onDismiss,
        positiveButton = {
            AppButton(onClick = onDismiss) { Text(stringResource(CoreR.string.close)) }
        },
    ) { contentPadding ->
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
        ) {
            MetadataSection(info)
            BadgeSection(
                title = stringResource(CoreR.string.genres),
                items = info.genres,
            )
            BadgeSection(
                title = stringResource(CoreR.string.media_info_studios),
                items = info.studios,
            )
            BadgeSection(
                title = stringResource(CoreR.string.authors),
                items = info.authors,
            )
            BadgeSection(
                title = stringResource(CoreR.string.media_info_tags),
                items = info.tags,
            )
            BadgeSection(
                title = stringResource(CoreR.string.media_info_production_locations),
                items = info.productionLocations,
            )
            if (info.providerIds.isNotEmpty()) {
                DetailSection(stringResource(CoreR.string.identify_providers)) {
                    InfoRows(
                        rows =
                            info.providerIds.entries
                                .sortedBy { it.key }
                                .map { (key, value) -> key to value }
                    )
                }
            }
            if (info.externalLinks.isNotEmpty()) {
                DetailSection(stringResource(CoreR.string.media_info_links)) {
                    InfoRows(
                        rows =
                            info.externalLinks.map { link ->
                                link.name.ifBlank { link.url } to link.url
                            }
                    )
                }
            }
            info.sources.forEachIndexed { index, source ->
                SourceSection(
                    source = source,
                    index = index,
                    total = info.sources.size,
                )
            }
            if (info.entries.isNotEmpty()) {
                TrackListSection(info.entries)
            }
            if (info.chapters.isNotEmpty()) {
                DetailSection(stringResource(CoreR.string.media_info_chapters)) {
                    InfoRows(
                        rows =
                            info.chapters.mapIndexed { index, chapter ->
                                formatSeconds(chapter.startPosition / 1000L) to
                                    (chapter.name?.takeIf { it.isNotBlank() }
                                        ?: stringResource(
                                            CoreR.string.media_info_chapter,
                                            index + 1,
                                        ))
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataSection(info: MediaDetailInfo) {
    val rows = buildList {
        add(stringResource(CoreR.string.media_info_type) to stringResource(info.kind.labelRes))
        info.originalTitle
            ?.takeIf { it.isNotBlank() && it != info.name }
            ?.let { add(stringResource(CoreR.string.media_info_original_title) to it) }
        info.seriesName
            ?.takeIf { it.isNotBlank() }
            ?.let { add(stringResource(CoreR.string.media_info_series) to it) }
        info.seasonNumber
            ?.takeIf { it > 0 }
            ?.let { add(stringResource(CoreR.string.media_info_season) to it.toString()) }
        info.episodeNumber?.let { start ->
            val end = info.episodeNumberEnd
            val value =
                if (end != null && end > start) {
                    "$start-$end"
                } else {
                    start.toString()
                }
            add(stringResource(CoreR.string.media_info_episode) to value)
        }
        info.artistName
            ?.takeIf { it.isNotBlank() }
            ?.let { add(stringResource(CoreR.string.media_info_artist) to it) }
        val release = formatDate(info.releaseDate) ?: info.year?.toString()
        release?.let { add(stringResource(CoreR.string.media_info_release_date) to it) }
        formatDate(info.endDate)?.let {
            add(stringResource(CoreR.string.media_info_end_date) to it)
        }
        info.status
            ?.takeIf { it.isNotBlank() }
            ?.let { add(stringResource(CoreR.string.media_info_status) to it) }
        info.runtimeTicks?.let { ticks ->
            formatDuration(ticks)?.let {
                add(stringResource(CoreR.string.media_info_runtime) to it)
            }
        }
        info.officialRating
            ?.takeIf { it.isNotBlank() }
            ?.let { add(stringResource(CoreR.string.display_age_rating) to it) }
        info.communityRating?.let {
            add(
                stringResource(CoreR.string.display_rating) to
                    "%.1f".format(Locale.getDefault(), it)
            )
        }
        languageDisplayName(info.originalLanguage)?.let {
            add(stringResource(CoreR.string.media_info_original_language) to it)
        }
        info.seasonCount
            ?.takeIf { it > 0 }
            ?.let { add(stringResource(CoreR.string.seasons) to it.toString()) }
        info.episodeCount
            ?.takeIf { it > 0 }
            ?.let { add(stringResource(CoreR.string.episodes_label) to it.toString()) }
        info.itemCount
            ?.takeIf { it > 0 }
            ?.let { add(stringResource(CoreR.string.media_info_item_count) to it.toString()) }
        info.songCount
            ?.takeIf { it > 0 }
            ?.let { add(stringResource(CoreR.string.media_info_song_count) to it.toString()) }
        info.albumCount
            ?.takeIf { it > 0 }
            ?.let { add(stringResource(CoreR.string.media_info_album_count) to it.toString()) }
        info.container
            ?.takeIf { it.isNotBlank() && info.sources.isEmpty() }
            ?.let {
                add(
                    stringResource(CoreR.string.media_info_container) to
                        it.uppercase(Locale.getDefault())
                )
            }
        info.isReadable?.let {
            add(
                stringResource(CoreR.string.media_info_reader_supported) to
                    stringResource(
                        if (it) CoreR.string.media_info_yes else CoreR.string.media_info_no
                    )
            )
        }
    }
    if (rows.isNotEmpty()) {
        DetailSection(stringResource(CoreR.string.details)) { InfoRows(rows = rows) }
    }
}

private val MediaDetailKind.labelRes: Int
    get() =
        when (this) {
            MediaDetailKind.MOVIE -> CoreR.string.media_kind_movie
            MediaDetailKind.EPISODE -> CoreR.string.media_kind_episode
            MediaDetailKind.SERIES -> CoreR.string.media_kind_series
            MediaDetailKind.SEASON -> CoreR.string.media_kind_season
            MediaDetailKind.BOOK -> CoreR.string.media_kind_book
            MediaDetailKind.AUDIOBOOK -> CoreR.string.media_kind_audiobook
            MediaDetailKind.COLLECTION -> CoreR.string.media_kind_collection
            MediaDetailKind.ALBUM -> CoreR.string.media_kind_album
            MediaDetailKind.ARTIST -> CoreR.string.media_kind_artist
        }

@Composable
private fun DetailSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BadgeSection(
    title: String,
    items: List<String>,
) {
    val visible = items.filter { it.isNotBlank() }
    if (visible.isEmpty()) return
    DetailSection(title) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        ) {
            visible.forEach { GenreBadge(genre = it) }
        }
    }
}

@Composable
private fun SourceSection(
    source: MediaDetailSource,
    index: Int,
    total: Int,
) {
    val context = LocalContext.current
    val title =
        if (total > 1) {
            "${stringResource(CoreR.string.media_info_source)} ${index + 1}"
        } else {
            stringResource(CoreR.string.media_info_file)
        }
    val fileRows = buildList {
        source.name
            .takeIf { it.isNotBlank() && total > 1 }
            ?.let { add(stringResource(CoreR.string.media_info_source) to it) }
        source.container
            ?.takeIf { it.isNotBlank() }
            ?.let {
                add(
                    stringResource(CoreR.string.media_info_container) to
                        it.uppercase(Locale.getDefault())
                )
            }
        source.size?.let {
            add(stringResource(CoreR.string.size) to Formatter.formatFileSize(context, it))
        }
        source.bitrate?.let {
            add(stringResource(CoreR.string.media_info_bitrate) to formatBitrate(it))
        }
        source.runtimeTicks
            ?.takeIf { it > 0 }
            ?.let { ticks ->
                formatDuration(ticks)?.let {
                    add(stringResource(CoreR.string.media_info_duration) to it)
                }
            }
        source.supportsDirectPlay?.let {
            add(
                stringResource(CoreR.string.media_info_direct_play) to
                    stringResource(
                        if (it) CoreR.string.media_info_yes else CoreR.string.media_info_no
                    )
            )
        }
        source.supportsDirectStream?.let {
            add(
                stringResource(CoreR.string.media_info_direct_stream) to
                    stringResource(
                        if (it) CoreR.string.media_info_yes else CoreR.string.media_info_no
                    )
            )
        }
        source.supportsTranscoding?.let {
            add(
                stringResource(CoreR.string.media_info_transcoding) to
                    stringResource(
                        if (it) CoreR.string.media_info_yes else CoreR.string.media_info_no
                    )
            )
        }
    }
    val videoStreams = source.streams.filter { it.type == MediaStreamType.VIDEO }
    val audioStreams = source.streams.filter { it.type == MediaStreamType.AUDIO }
    val subtitleStreams = source.streams.filter { it.type == MediaStreamType.SUBTITLE }
    val otherStreams =
        source.streams.filter {
            it.type != MediaStreamType.VIDEO &&
                it.type != MediaStreamType.AUDIO &&
                it.type != MediaStreamType.SUBTITLE
        }

    DetailSection(title) {
        if (fileRows.isNotEmpty()) {
            InfoRows(rows = fileRows)
        }
        if (videoStreams.isNotEmpty()) {
            TrackGroup(
                title = stringResource(CoreR.string.video),
                streams = videoStreams,
            )
        }
        if (audioStreams.isNotEmpty()) {
            TrackGroup(
                title = stringResource(CoreR.string.audio),
                streams = audioStreams,
            )
        }
        if (subtitleStreams.isNotEmpty()) {
            TrackGroup(
                title = stringResource(CoreR.string.subtitle),
                streams = subtitleStreams,
            )
        }
        if (otherStreams.isNotEmpty()) {
            TrackGroup(
                title = stringResource(CoreR.string.media_info_other_tracks),
                streams = otherStreams,
            )
        }
        if (source.streams.isEmpty()) {
            Text(
                text = stringResource(CoreR.string.media_info_no_tracks),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackGroup(
    title: String,
    streams: List<FindroidMediaStream>,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        streams.forEachIndexed { index, stream ->
            StreamBlock(
                label = "$title ${index + 1}",
                stream = stream,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StreamBlock(
    label: String,
    stream: FindroidMediaStream,
) {
    val rows = buildList {
        if (stream.index >= 0) {
            add(stringResource(CoreR.string.media_info_track_index) to stream.index.toString())
        }
        stream.title
            .takeIf { it.isNotBlank() }
            ?.let { add(stringResource(CoreR.string.media_info_title) to it) }
        languageDisplayName(stream.language)?.let {
            add(stringResource(CoreR.string.language) to it)
        }
        when (stream.type) {
            MediaStreamType.VIDEO -> {
                resolutionLabel(stream.width, stream.height)?.let {
                    add(stringResource(CoreR.string.media_info_resolution) to it)
                }
                stream.codec
                    .takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_codec) to codecLabel(it)) }
                stream.profile
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.image_type_profile) to it) }
                stream.level?.let {
                    add(stringResource(CoreR.string.media_info_level) to formatLevel(it))
                }
                stream.codecTag
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_codec_tag) to it) }
                stream.averageFrameRate
                    ?.takeIf { it > 0f }
                    ?.let {
                        add(stringResource(CoreR.string.subtitle_frame_rate) to formatFrameRate(it))
                    }
                stream.videoRangeType
                    ?.name
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_dynamic_range) to it) }
                stream.videoDoViTitle
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_dolby_vision) to it) }
                stream.bitDepth?.let {
                    add(stringResource(CoreR.string.media_info_bit_depth) to "$it bit")
                }
                stream.pixelFormat
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_pixel_format) to it) }
                stream.aspectRatio
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_aspect_ratio) to it) }
                if (stream.isAnamorphic) {
                    add(
                        stringResource(CoreR.string.media_info_anamorphic) to
                            stringResource(CoreR.string.media_info_yes)
                    )
                }
                if (stream.isInterlaced) {
                    add(
                        stringResource(CoreR.string.media_info_interlaced) to
                            stringResource(CoreR.string.media_info_yes)
                    )
                }
                stream.refFrames?.let {
                    add(stringResource(CoreR.string.media_info_ref_frames) to it.toString())
                }
                stream.colorSpace
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_color_space) to it) }
                stream.colorRange
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_color_range) to it) }
                stream.colorPrimaries
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_color_primaries) to it) }
                stream.colorTransfer
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_color_transfer) to it) }
                stream.bitRate?.let {
                    add(stringResource(CoreR.string.media_info_bitrate) to formatBitrate(it))
                }
                stream.timeBase
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_time_base) to it) }
            }
            MediaStreamType.AUDIO -> {
                stream.codec
                    .takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_codec) to codecLabel(it)) }
                stream.profile
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.image_type_profile) to it) }
                stream.codecTag
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_codec_tag) to it) }
                stream.channels?.let {
                    add(stringResource(CoreR.string.media_info_channels) to it.toString())
                }
                stream.channelLayout
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_channel_layout) to it) }
                stream.sampleRate?.let {
                    add(stringResource(CoreR.string.media_info_sample_rate) to formatSampleRate(it))
                }
                stream.bitRate?.let {
                    add(stringResource(CoreR.string.media_info_bitrate) to formatBitrate(it))
                }
                stream.audioSpatialFormat
                    ?.takeIf { !it.equals("NONE", ignoreCase = true) }
                    ?.let { add(stringResource(CoreR.string.media_info_spatial_audio) to it) }
            }
            MediaStreamType.SUBTITLE -> {
                stream.codec
                    .takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_codec) to codecLabel(it)) }
                stream.profile
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.image_type_profile) to it) }
                stream.codecTag
                    ?.takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.media_info_codec_tag) to it) }
                if (stream.isTextSubtitleStream) {
                    add(
                        stringResource(CoreR.string.media_info_text_subtitle) to
                            stringResource(CoreR.string.media_info_yes)
                    )
                }
                if (stream.supportsExternalStream) {
                    add(
                        stringResource(CoreR.string.media_info_supports_external) to
                            stringResource(CoreR.string.media_info_yes)
                    )
                }
            }
            else -> {
                add(stringResource(CoreR.string.media_info_type) to stream.type.name)
                stream.codec
                    .takeIf { it.isNotBlank() }
                    ?.let { add(stringResource(CoreR.string.image_type_profile) to codecLabel(it)) }
                resolutionLabel(stream.width, stream.height)?.let {
                    add(stringResource(CoreR.string.media_info_resolution) to it)
                }
            }
        }
    }
    val flagChips = buildList {
        if (stream.isDefault) add(stringResource(CoreR.string.media_info_default))
        if (stream.isForced) add(stringResource(CoreR.string.subtitle_forced))
        if (stream.isHearingImpaired) {
            add(stringResource(CoreR.string.subtitle_hearing_impaired))
        }
        if (stream.isExternal) add(stringResource(CoreR.string.external))
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.actionLabel,
        )
        if (flagChips.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
            ) {
                flagChips.forEach { VideoMetadataBarItem(text = it) }
            }
        }
        InfoRows(rows = rows)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackListSection(entries: List<MediaDetailEntry>) {
    DetailSection(stringResource(CoreR.string.media_info_tracks)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
        ) {
            entries.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                    verticalAlignment = Alignment.Top,
                ) {
                    entry.number?.let { number ->
                        Text(
                            text = number.toString(),
                            modifier = Modifier.width(24.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.spacedBy(MaterialTheme.spacings.small),
                        ) {
                            Text(
                                text = entry.title,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium.asLabelStyle(),
                            )
                            entry.runtimeTicks?.let { ticks ->
                                Text(
                                    text = formatShortClock(ticks),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        entry.subtitle
                            ?.takeIf { it.isNotBlank() }
                            ?.let { subtitle ->
                                Spacer(LabelSublabelDefaults.Gap)
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall.asSublabelStyle(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        val chips = buildList {
                            entry.container
                                ?.takeIf { it.isNotBlank() }
                                ?.let { add(it.uppercase(Locale.getDefault())) }
                            entry.audioCodec
                                ?.takeIf { it.isNotBlank() }
                                ?.let { add(codecLabel(it)) }
                            entry.audioProfile?.takeIf { it.isNotBlank() }?.let { add(it) }
                            entry.audioChannelLayout?.takeIf { it.isNotBlank() }?.let { add(it) }
                                ?: entry.audioChannels?.let { add("$it ch") }
                            entry.audioSampleRate?.let { add(formatSampleRate(it)) }
                            entry.audioBitrate?.let { add(formatBitrate(it)) }
                        }
                        if (chips.isNotEmpty()) {
                            Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
                            FlowRow(
                                horizontalArrangement =
                                    Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
                                verticalArrangement =
                                    Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
                            ) {
                                chips.distinct().forEach { VideoMetadataBarItem(text = it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDate(date: LocalDateTime?): String? =
    date
        ?.toLocalDate()
        ?.format(
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
        )

private fun languageDisplayName(code: String?): String? {
    if (code.isNullOrBlank() || code.equals("und", ignoreCase = true)) return null
    val name = Locale.forLanguageTag(code).displayLanguage
    return if (name.isBlank() || name.equals(code, ignoreCase = true)) code else name
}

private fun codecLabel(codec: String): String =
    codec.trim().lowercase(Locale.getDefault()).let { value ->
        when (value) {
            "hdmv_pgs_subtitle",
            "pgssub" -> "PGS"
            "subrip" -> "SRT"
            "mov_text" -> "MOV_TEXT"
            else -> value.uppercase(Locale.getDefault())
        }
    }

private fun resolutionLabel(width: Int?, height: Int?): String? {
    if (width == null && height == null) return null
    return when {
        width != null && height != null -> "$width × $height"
        width != null -> "$width px"
        else -> "$height px"
    }
}

private fun formatFrameRate(rate: Float): String {
    val rounded = rate.toInt()
    return if (rate == rounded.toFloat()) "$rounded fps"
    else "%.3f fps".format(Locale.getDefault(), rate)
}

private fun formatLevel(level: Int): String =
    if (level >= 10) {
        "${level / 10}.${level % 10}"
    } else {
        level.toString()
    }

private fun formatBitrate(bitsPerSecond: Int): String =
    if (bitsPerSecond >= 1_000_000) {
        "%.2f Mb/s".format(Locale.getDefault(), bitsPerSecond / 1_000_000.0)
    } else {
        "%d kb/s".format(Locale.getDefault(), (bitsPerSecond + 500) / 1000)
    }

private fun formatSampleRate(hertz: Int): String {
    if (hertz < 1000) return "$hertz Hz"
    val kilohertz = hertz / 1000.0
    return if (kilohertz == kilohertz.toLong().toDouble()) {
        "${kilohertz.toLong()} kHz"
    } else {
        "%.1f kHz".format(Locale.getDefault(), kilohertz)
    }
}

private fun formatShortClock(ticks: Long): String = formatSeconds(ticks / 10_000_000L)

private fun formatSeconds(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0L)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remaining = seconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(Locale.getDefault(), hours, minutes, remaining)
    } else {
        "%d:%02d".format(Locale.getDefault(), minutes, remaining)
    }
}
