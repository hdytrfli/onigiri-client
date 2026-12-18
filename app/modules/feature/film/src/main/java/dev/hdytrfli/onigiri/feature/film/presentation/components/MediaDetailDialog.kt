package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.text.format.Formatter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidBoxSet
import dev.hdytrfli.onigiri.models.FindroidChapter
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidItemPerson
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
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.components.LabelSublabelDefaults
import dev.hdytrfli.onigiri.ui.components.OptionRowDefaults
import dev.hdytrfli.onigiri.ui.components.SheetGroupLabel
import dev.hdytrfli.onigiri.ui.components.asLabelStyle
import dev.hdytrfli.onigiri.ui.components.asSublabelStyle
import dev.hdytrfli.onigiri.ui.theme.Radius
import dev.hdytrfli.onigiri.ui.theme.spacings
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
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
    SONG,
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
    val dateCreated: LocalDateTime? = null,
    val year: Int? = null,
    val runtimeTicks: Long? = null,
    val status: String? = null,
    val officialRating: String? = null,
    val communityRating: Float? = null,
    val criticRating: Float? = null,
    val taglines: List<String> = emptyList(),
    val airTime: String? = null,
    val airDays: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val productionLocations: List<String> = emptyList(),
    val originalLanguage: String? = null,
    val artistName: String? = null,
    val albumName: String? = null,
    val trackNumber: Int? = null,
    val bitrate: Int? = null,
    val authors: List<String> = emptyList(),
    val directors: List<String> = emptyList(),
    val writers: List<String> = emptyList(),
    val narrators: List<String> = emptyList(),
    val providerIds: Map<String, String> = emptyMap(),
    val seasonCount: Int? = null,
    val episodeCount: Int? = null,
    val itemCount: Int? = null,
    val songCount: Int? = null,
    val albumCount: Int? = null,
    val container: String? = null,
    val isReadable: Boolean? = null,
    val isAudiobook: Boolean? = null,
    val sources: List<MediaDetailSource> = emptyList(),
    val chapters: List<FindroidChapter> = emptyList(),
)

private fun List<FindroidItemPerson>.namesOf(type: PersonKind): List<String> = filter {
    it.type == type
}
    .map { it.name }
    .filter { it.isNotBlank() }
    .distinct()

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
        criticRating = criticRating,
        taglines = taglines,
        genres = genres,
        tags = tags,
        studios = studios,
        productionLocations = productionLocations,
        originalLanguage = originalLanguage,
        providerIds = providerIds,
        directors = people.namesOf(PersonKind.DIRECTOR),
        writers = people.namesOf(PersonKind.WRITER),
        dateCreated = dateCreated,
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
        directors = people.namesOf(PersonKind.DIRECTOR),
        writers = people.namesOf(PersonKind.WRITER),
        dateCreated = dateCreated,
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
        airTime = airTime,
        airDays = airDays,
        genres = genres,
        tags = tags,
        studios = studios,
        productionLocations = productionLocations,
        originalLanguage = originalLanguage,
        providerIds = providerIds,
        directors = people.namesOf(PersonKind.DIRECTOR),
        writers = people.namesOf(PersonKind.WRITER),
        dateCreated = dateCreated,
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
        dateCreated = dateCreated,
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
        narrators =
            if (isAudiobook) {
                people.namesOf(PersonKind.UNKNOWN).filterNot { it in bookAuthors }
            } else {
                emptyList()
            },
        providerIds = providerIds,
        container = container,
        isReadable = isReadable,
        isAudiobook = isAudiobook,
        dateCreated = dateCreated,
        sources = sources.map { it.toMediaDetailSource() },
    )
}

fun FindroidBoxSet.toMediaDetailInfo(): MediaDetailInfo =
    MediaDetailInfo(
        name = name,
        kind = MediaDetailKind.COLLECTION,
        originalTitle = originalTitle,
        releaseDate = premiereDate,
        year = productionYear,
        genres = genres,
        tags = tags,
        studios = studios,
        productionLocations = productionLocations,
        officialRating = officialRating,
        communityRating = communityRating,
        providerIds = providerIds,
        itemCount = itemCount.takeIf { it > 0 },
        dateCreated = dateCreated,
    )

fun FindroidMusicAlbum.toMediaDetailInfo(): MediaDetailInfo =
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
        songCount = songCount,
        dateCreated = dateCreated,
    )

fun FindroidMusicArtist.toMediaDetailInfo(): MediaDetailInfo =
    MediaDetailInfo(
        name = name,
        kind = MediaDetailKind.ARTIST,
        genres = genres,
        tags = tags,
        providerIds = providerIds,
        albumCount = albumCount,
        songCount = songCount,
        dateCreated = dateCreated,
    )

fun FindroidMusicSong.toMediaDetailInfo(): MediaDetailInfo =
    MediaDetailInfo(
        name = name,
        kind = MediaDetailKind.SONG,
        year = productionYear,
        runtimeTicks = runtimeTicks.takeIf { it > 0 },
        artistName = artistName,
        albumName = albumName,
        trackNumber = indexNumber?.takeIf { it > 0 },
        container = container,
        bitrate = bitrate,
    )

fun FindroidItem.toMediaDetailInfoOrNull(): MediaDetailInfo? =
    when (this) {
        is FindroidMovie -> toMediaDetailInfo()
        is FindroidEpisode -> toMediaDetailInfo()
        is FindroidShow -> toMediaDetailInfo()
        is FindroidSeason ->
            toMediaDetailInfo(
                episodes = episodes,
                seriesOfficialRating = null,
                seriesCommunityRating = null,
            )
        is FindroidBook -> toMediaDetailInfo()
        is FindroidBoxSet -> toMediaDetailInfo()
        else -> null
    }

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
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= TABLET_MIN_WIDTH_DP
    var trackListPage by remember { mutableStateOf<TrackListPage?>(null) }
    if (isTablet) {
        MediaDetailSideSheet(
            info = info,
            trackListPage = trackListPage,
            onOpenTrackList = { trackListPage = it },
            onBack = { trackListPage = null },
            onDismiss = onDismiss,
        )
        return
    }
    val page = trackListPage
    if (page != null) {
        TrackListDialog(info = info, page = page, onBack = { trackListPage = null })
        return
    }
    BaseDialog(
        title = stringResource(CoreR.string.media_detail),
        description = info.name,
        onDismiss = onDismiss,
        positiveButton = {
            AppButton(onClick = onDismiss) { Text(stringResource(CoreR.string.close)) }
        },
    ) { _ ->
        MediaDetailBody(
            info = info,
            onOpenTrackList = { trackListPage = it },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private enum class TrackListKind(
    val titleRes: Int,
    val actionRes: Int,
    val iconRes: Int,
) {
    AUDIO(
        titleRes = CoreR.string.media_info_audio_tracks,
        actionRes = CoreR.string.media_info_view_audio_tracks,
        iconRes = CoreR.drawable.ic_speaker,
    ),
    SUBTITLES(
        titleRes = CoreR.string.media_info_subtitle_tracks,
        actionRes = CoreR.string.media_info_view_subtitle_tracks,
        iconRes = CoreR.drawable.ic_case_sensitive,
    ),
    OTHER(
        titleRes = CoreR.string.media_info_other_tracks,
        actionRes = CoreR.string.media_info_view_other_tracks,
        iconRes = CoreR.drawable.ic_lightbulb_01,
    ),
}

private data class TrackListPage(
    val kind: TrackListKind,
    val streams: List<FindroidMediaStream>,
)

@Composable
private fun TrackListDialog(
    info: MediaDetailInfo,
    page: TrackListPage,
    onBack: () -> Unit,
) {
    BaseDialog(
        title = stringResource(page.kind.titleRes),
        description = info.name,
        onDismiss = onBack,
        positiveButton = {
            AppButton(onClick = onBack) { Text(stringResource(CoreR.string.media_info_back)) }
        },
    ) { _ ->
        TrackListBody(page = page, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun MediaDetailSideSheet(
    info: MediaDetailInfo,
    trackListPage: TrackListPage?,
    onOpenTrackList: (TrackListPage) -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    val configuration = LocalConfiguration.current
    val sheetWidth = maxOf(configuration.screenWidthDp.dp * 0.30f, 400.dp)
    val sheetShape = RoundedCornerShape(topStart = Radius.sheet, bottomStart = Radius.sheet)
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec =
                tween(
                    durationMillis = 280,
                    easing =
                        Easing { fraction ->
                            android.view.animation
                                .OvershootInterpolator(0.72f)
                                .getInterpolation(fraction)
                        },
                ),
        )
    }

    val dismiss: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec =
                        tween(
                            durationMillis = 190,
                            easing =
                                Easing { fraction ->
                                    android.view.animation
                                        .AccelerateInterpolator()
                                        .getInterpolation(fraction)
                                },
                        ),
                )
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = dismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        val view = LocalView.current
        SideEffect { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(0f) }
        val sheetWidthPx = with(LocalDensity.current) { sheetWidth.toPx() }
        val animation = progress.value
        val scrimAlpha = (animation.coerceIn(0f, 1f) * 0.4f).coerceIn(0f, 1f)
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier =
                    Modifier.weight(1f)
                        .fillMaxHeight()
                        .background(Color.Black.copy(alpha = scrimAlpha))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = dismiss,
                        )
            )
            Column(
                modifier =
                    Modifier.width(sheetWidth)
                        .fillMaxHeight()
                        .graphicsLayer { translationX = (1f - animation) * sheetWidthPx }
                        .shadow(8.dp, sheetShape)
                        .clip(sheetShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (trackListPage != null) {
                        AppIconButton(
                            onClick = onBack,
                            variant = AppButtonVariant.Secondary,
                            content = {
                                Icon(
                                    painter = painterResource(CoreR.drawable.ic_arrow_left),
                                    contentDescription =
                                        stringResource(CoreR.string.media_info_back),
                                    modifier = Modifier.size(AppIconSize),
                                )
                            },
                        )
                        Spacer(Modifier.width(MaterialTheme.spacings.small))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text =
                                stringResource(
                                    trackListPage?.kind?.titleRes ?: CoreR.string.media_detail
                                ),
                            style = MaterialTheme.typography.titleMedium.asLabelStyle(),
                        )
                        Spacer(LabelSublabelDefaults.Gap)
                        Text(
                            text = info.name,
                            style = MaterialTheme.typography.bodyMedium.asSublabelStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    AppIconButton(
                        onClick = dismiss,
                        variant = AppButtonVariant.Secondary,
                        content = {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_x),
                                contentDescription = stringResource(CoreR.string.close),
                                modifier = Modifier.size(AppIconSize),
                            )
                        },
                    )
                }
                if (trackListPage == null) {
                    MediaDetailBody(
                        info = info,
                        onOpenTrackList = onOpenTrackList,
                        modifier = Modifier.fillMaxWidth().weight(1f).padding(bottom = 24.dp),
                    )
                } else {
                    TrackListBody(
                        page = trackListPage,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    )
                }
            }
        }
    }
}

private fun List<String>.labelledRows(label: String): List<Pair<String, String>> = filter {
    it.isNotBlank()
}
    .distinct()
    .mapIndexed { index, value -> (if (index == 0) label else "") to value }

@Composable
private fun MediaDetailBody(
    info: MediaDetailInfo,
    onOpenTrackList: (TrackListPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val creditRows = buildList {
        addAll(info.directors.labelledRows(stringResource(CoreR.string.director)))
        addAll(info.writers.labelledRows(stringResource(CoreR.string.writers)))
        addAll(info.authors.labelledRows(stringResource(CoreR.string.media_info_author)))
        addAll(info.narrators.labelledRows(stringResource(CoreR.string.media_info_narrator)))
        addAll(info.studios.labelledRows(stringResource(CoreR.string.media_info_studio)))
    }
    val tagLocationRows = buildList {
        addAll(info.tags.labelledRows(stringResource(CoreR.string.media_info_tag)))
        addAll(
            info.productionLocations.labelledRows(stringResource(CoreR.string.media_info_location))
        )
    }
    val referenceRows =
        info.providerIds.entries
            .sortedBy { it.key }
            .map { (key, value) -> providerLabel(key) to value }
    val chapterRows =
        info.chapters.mapIndexed { index, chapter ->
            formatSeconds(chapter.startPosition / 1000L) to
                (chapter.name?.takeIf { it.isNotBlank() }
                    ?: stringResource(CoreR.string.media_info_chapter, index + 1))
        }
    val extraRows = buildList {
        if (creditRows.size == 1) add(creditRows.single())
        if (tagLocationRows.size == 1) add(tagLocationRows.single())
        if (referenceRows.size == 1) add(referenceRows.single())
        if (chapterRows.size == 1) add(chapterRows.single())
    }
    // The same metadata can arrive from more than one Jellyfin field (for example provider IDs
    // matched against another value); keep each key/value pair in the first card that shows it.
    val shownRows = mutableSetOf<Pair<String, String>>()
    fun List<Pair<String, String>>.freshRows(): List<Pair<String, String>> = filter {
        it.second.isNotBlank() && shownRows.add(it)
    }

    val metadataRows = (buildMetadataRows(info) + extraRows).freshRows()
    val visibleCreditRows = creditRows.freshRows()
    val visibleTagLocationRows = tagLocationRows.freshRows()
    val visibleReferenceRows = referenceRows.freshRows()
    val visibleChapterRows = chapterRows.freshRows()

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        MetadataSection(info = info, rows = metadataRows)
        BadgeSection(title = stringResource(CoreR.string.genres), items = info.genres)
        if (visibleCreditRows.size >= 2) {
            RowsSection(
                title = stringResource(CoreR.string.media_info_credits),
                rows = visibleCreditRows,
            )
        }
        if (visibleTagLocationRows.size >= 2) {
            RowsSection(
                title = stringResource(CoreR.string.media_info_tags_locations),
                rows = visibleTagLocationRows,
            )
        }
        if (visibleReferenceRows.size >= 2) {
            RowsSection(
                title = stringResource(CoreR.string.identify_providers),
                rows = visibleReferenceRows,
            )
        }
        info.sources.forEachIndexed { index, source ->
            SourceSection(
                source = source,
                index = index,
                total = info.sources.size,
                itemRuntimeTicks = info.runtimeTicks,
                onOpenTrackList = onOpenTrackList,
            )
        }
        if (visibleChapterRows.size >= 2) {
            RowsSection(
                title = stringResource(CoreR.string.media_info_chapters),
                rows = visibleChapterRows,
            )
        }
        Spacer(Modifier.height(MaterialTheme.spacings.small))
    }
}

private const val TABLET_MIN_WIDTH_DP = 600

@Composable
private fun buildMetadataRows(info: MediaDetailInfo): List<Pair<String, String>> = buildList {
    add(stringResource(CoreR.string.media_info_type) to stringResource(info.kind.labelRes))
    info.originalTitle
        ?.takeIf { it.isNotBlank() && it != info.name }
        ?.let { add(stringResource(CoreR.string.media_info_original_title) to it) }
    addAll(info.taglines.labelledRows(stringResource(CoreR.string.media_info_tagline)))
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
    info.albumName
        ?.takeIf { it.isNotBlank() }
        ?.let { add(stringResource(CoreR.string.media_info_album) to it) }
    info.trackNumber
        ?.takeIf { it > 0 }
        ?.let { add(stringResource(CoreR.string.media_info_track_number) to it.toString()) }
    val release = formatDate(info.releaseDate) ?: info.year?.toString()
    release?.let { add(stringResource(CoreR.string.media_info_release_date) to it) }
    formatDate(info.endDate)?.let { add(stringResource(CoreR.string.media_info_end_date) to it) }
    info.status
        ?.takeIf { it.isNotBlank() }
        ?.let { add(stringResource(CoreR.string.media_info_status) to it) }
    addAll(info.airDays.labelledRows(stringResource(CoreR.string.media_info_air_days)))
    info.airTime
        ?.takeIf { it.isNotBlank() }
        ?.let { add(stringResource(CoreR.string.media_info_air_time) to it) }
    info.runtimeTicks?.let { ticks ->
        formatDuration(ticks)?.let { add(stringResource(CoreR.string.media_info_runtime) to it) }
    }
    info.officialRating
        ?.takeIf { it.isNotBlank() }
        ?.let { add(stringResource(CoreR.string.display_age_rating) to it) }
    info.criticRating?.let {
        add(stringResource(CoreR.string.media_info_critic_rating) to "${it.roundToInt()}%")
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
    info.bitrate?.let { add(stringResource(CoreR.string.media_info_bitrate) to formatBitrate(it)) }
    info.isReadable?.let {
        add(
            stringResource(CoreR.string.media_info_reader_supported) to
                stringResource(if (it) CoreR.string.media_info_yes else CoreR.string.media_info_no)
        )
    }
    formatDate(info.dateCreated)?.let {
        add(stringResource(CoreR.string.media_info_date_added) to it)
    }
}

@Composable
private fun MetadataSection(
    info: MediaDetailInfo,
    rows: List<Pair<String, String>>,
) {
    if (rows.isNotEmpty()) {
        DetailSection(title = stringResource(CoreR.string.details)) {
            InfoCard {
                val ageRatingLabel = stringResource(CoreR.string.display_age_rating)
                val ratingInsertionIndex =
                    rows.indexOfFirst { it.first == ageRatingLabel }.takeIf { it >= 0 }?.plus(1)
                        ?: rows.size
                val rowsBefore = rows.take(ratingInsertionIndex)
                val rowsAfter = rows.drop(ratingInsertionIndex)
                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium)) {
                    if (rowsBefore.isNotEmpty()) {
                        InfoRows(rows = rowsBefore)
                    }
                    info.communityRating?.let { rating ->
                        InfoRatingRow(
                            label = stringResource(CoreR.string.display_rating),
                            rating = rating,
                        )
                    }
                    if (rowsAfter.isNotEmpty()) {
                        InfoRows(rows = rowsAfter)
                    }
                }
            }
        }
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
            MediaDetailKind.SONG -> CoreR.string.media_kind_song
        }

@Composable
private fun DetailSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SheetGroupLabel(text = title)
        Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
        content()
    }
}

@Composable
private fun InfoCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            content = content,
        )
    }
}

@Composable
private fun RowsSection(
    title: String,
    rows: List<Pair<String, String>>,
) {
    if (rows.isEmpty()) return
    DetailSection(title) { InfoCard { InfoRows(rows = rows) } }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BadgeSection(
    title: String,
    items: List<String>,
) {
    val visible = items.filter { it.isNotBlank() }.distinct()
    if (visible.isEmpty()) return
    DetailSection(title) {
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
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
    itemRuntimeTicks: Long?,
    onOpenTrackList: (TrackListPage) -> Unit,
) {
    val context = LocalContext.current
    val sourceSuffix = if (total > 1) " ${index + 1}" else ""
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
            ?.takeIf { it > 0 && it != itemRuntimeTicks }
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

    if (fileRows.isNotEmpty()) {
        RowsSection(
            title = stringResource(CoreR.string.media_info_file) + sourceSuffix,
            rows = fileRows,
        )
    }
    if (videoStreams.isNotEmpty()) {
        DetailSection(title = stringResource(CoreR.string.video) + sourceSuffix) {
            InfoCard { TrackGroup(streams = videoStreams) }
        }
    }
    if (audioStreams.isNotEmpty()) {
        DetailSection(title = stringResource(CoreR.string.audio) + sourceSuffix) {
            TrackSummaryCard(
                streams = audioStreams,
                kind = TrackListKind.AUDIO,
                onClick = { onOpenTrackList(TrackListPage(TrackListKind.AUDIO, audioStreams)) },
            )
        }
    }
    if (subtitleStreams.isNotEmpty()) {
        DetailSection(title = stringResource(CoreR.string.subtitle) + sourceSuffix) {
            TrackSummaryCard(
                streams = subtitleStreams,
                kind = TrackListKind.SUBTITLES,
                onClick = {
                    onOpenTrackList(TrackListPage(TrackListKind.SUBTITLES, subtitleStreams))
                },
            )
        }
    }
    if (otherStreams.isNotEmpty()) {
        DetailSection(title = stringResource(CoreR.string.media_info_other_tracks) + sourceSuffix) {
            TrackSummaryCard(
                streams = otherStreams,
                kind = TrackListKind.OTHER,
                onClick = { onOpenTrackList(TrackListPage(TrackListKind.OTHER, otherStreams)) },
            )
        }
    }
    if (source.streams.isEmpty()) {
        DetailSection(title = stringResource(CoreR.string.media_info_tracks) + sourceSuffix) {
            InfoCard {
                Text(
                    text = stringResource(CoreR.string.media_info_no_tracks),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun streamSummaryRows(streams: List<FindroidMediaStream>): List<Pair<String, String>> =
    buildList {
        add(stringResource(CoreR.string.media_info_tracks) to streams.size.toString())
        val defaultIndex = streams.indexOfFirst { it.isDefault }
        val defaultLabel =
            if (defaultIndex >= 0) {
                streamLabel(stream = streams[defaultIndex], ordinal = defaultIndex)
            } else {
                stringResource(CoreR.string.none)
            }
        add(stringResource(CoreR.string.media_info_default) to defaultLabel)
    }

@Composable
private fun streamLabel(
    stream: FindroidMediaStream,
    ordinal: Int,
): String {
    val language = languageDisplayName(stream.language)
    return stream.title.takeIf { it.isNotBlank() }
        ?: language
        ?: stringResource(CoreR.string.media_info_track, ordinal + 1)
}

@Composable
private fun streamSummaryMeta(stream: FindroidMediaStream): String {
    val parts = buildList {
        if (stream.isDefault) add(stringResource(CoreR.string.media_info_default))
        if (stream.isForced) add(stringResource(CoreR.string.subtitle_forced))
        if (stream.isHearingImpaired) {
            add(stringResource(CoreR.string.subtitle_hearing_impaired))
        }
        if (stream.isExternal) add(stringResource(CoreR.string.external))
        stream.codec.takeIf { it.isNotBlank() }?.let { add(codecLabel(it)) }
        when (stream.type) {
            MediaStreamType.AUDIO -> {
                stream.channelLayout?.takeIf { it.isNotBlank() }?.let { add(it) }
                    ?: stream.channels?.let { add(it.toString() + " ch") }
                stream.bitRate?.let { add(formatBitrate(it)) }
            }
            else -> {}
        }
    }
    return parts.joinToString(" · ")
}

@Composable
private fun TrackSummaryCard(
    streams: List<FindroidMediaStream>,
    kind: TrackListKind,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            InfoRows(
                rows = streamSummaryRows(streams),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.background)
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .heightIn(min = OptionRowDefaults.MinHeight)
                        .clickable(onClick = onClick)
                        .padding(
                            horizontal = OptionRowDefaults.SheetHorizontalPadding,
                            vertical = OptionRowDefaults.VerticalPadding,
                        ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(kind.iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(AppIconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(OptionRowDefaults.IconSpacing))
                Text(
                    text = stringResource(kind.actionRes),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    painter = painterResource(CoreR.drawable.ic_lucide_chevron_right),
                    contentDescription = null,
                    modifier = Modifier.size(AppIconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TrackListBody(
    page: TrackListPage,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                page.streams.forEachIndexed { index, stream ->
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .heightIn(min = OptionRowDefaults.MinHeight)
                                .padding(
                                    horizontal = OptionRowDefaults.SheetHorizontalPadding,
                                    vertical = OptionRowDefaults.VerticalPadding,
                                ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(page.kind.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(AppIconSize),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(OptionRowDefaults.IconSpacing))
                        Text(
                            text = streamLabel(stream = stream, ordinal = index),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = streamSummaryMeta(stream)
                        if (meta.isNotBlank()) {
                            Spacer(Modifier.width(MaterialTheme.spacings.small))
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (index < page.streams.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.background)
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackGroup(streams: List<FindroidMediaStream>) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
    ) {
        streams.forEach { stream -> StreamBlock(stream = stream) }
    }
}

@Composable
private fun StreamBlock(stream: FindroidMediaStream) {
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
        if (stream.isDefault) {
            add(
                stringResource(CoreR.string.media_info_default) to
                    stringResource(CoreR.string.media_info_yes)
            )
        }
        if (stream.isForced) {
            add(
                stringResource(CoreR.string.subtitle_forced) to
                    stringResource(CoreR.string.media_info_yes)
            )
        }
        if (stream.isHearingImpaired) {
            add(
                stringResource(CoreR.string.subtitle_hearing_impaired) to
                    stringResource(CoreR.string.media_info_yes)
            )
        }
        if (stream.isExternal) {
            add(
                stringResource(CoreR.string.external) to stringResource(CoreR.string.media_info_yes)
            )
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
    InfoRows(rows = rows)
}

private fun providerLabel(key: String): String =
    when (key.lowercase(Locale.ROOT)) {
        "imdb" -> "IMDb"
        "tmdb" -> "TMDb"
        "tvdb" -> "TVDb"
        "musicbrainzalbum" -> "MusicBrainz Album"
        "musicbrainzartist" -> "MusicBrainz Artist"
        "musicbrainzreleasegroup" -> "MusicBrainz Release"
        "musicbrainztrack" -> "MusicBrainz Track"
        "musicbrainzrecording" -> "MusicBrainz Recording"
        "musicbrainzwork" -> "MusicBrainz Work"
        "anidb" -> "AniDB"
        "anilist" -> "AniList"
        "discogs" -> "Discogs"
        else ->
            Regex("([a-z0-9])([A-Z])")
                .replace(key) { "${it.groupValues[1]} ${it.groupValues[2]}" }
                .replaceFirstChar { it.uppercase(Locale.getDefault()) }
    }

private fun formatDate(date: LocalDateTime?): String? =
    date
        ?.toLocalDate()
        ?.format(
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
        )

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
