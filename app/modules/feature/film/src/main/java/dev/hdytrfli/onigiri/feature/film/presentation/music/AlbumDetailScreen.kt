package dev.hdytrfli.onigiri.feature.film.presentation.music

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailAction
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionsMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailBadgeRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailMusicAlbumRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailPosterRowSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoListRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCountBadge
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTitle
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaDetailDialog
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaOverviewSection
import dev.hdytrfli.onigiri.feature.film.presentation.components.MusicRowAction
import dev.hdytrfli.onigiri.feature.film.presentation.components.MusicRowActionGroup
import dev.hdytrfli.onigiri.feature.film.presentation.components.MusicTrackRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.Section
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonCrossfade
import dev.hdytrfli.onigiri.feature.film.presentation.components.headerContentModifier
import dev.hdytrfli.onigiri.feature.film.presentation.components.headerHorizontalAlignment
import dev.hdytrfli.onigiri.feature.film.presentation.components.formatDuration as formatRuntimeDuration
import dev.hdytrfli.onigiri.feature.film.presentation.components.toMediaDetailInfo
import dev.hdytrfli.onigiri.models.FindroidMusicAlbum
import dev.hdytrfli.onigiri.models.FindroidMusicSong
import dev.hdytrfli.onigiri.ui.components.AppButtonGroup
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.LabelSublabelDefaults
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.components.asLabelStyle
import dev.hdytrfli.onigiri.ui.components.asSublabelStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.Red
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.pressScale
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding
import dev.hdytrfli.onigiri.ui.utils.resolveTitleSublabel
import java.util.UUID

@Composable
fun AlbumDetailScreen(
    albumId: String,
    navigateBack: () -> Unit,
    onArtistClick: (artistId: String) -> Unit,
    onAlbumClick: (albumId: String) -> Unit,
    navigateToEditImages: (itemId: String) -> Unit,
    navigateToIdentify: (itemId: String) -> Unit,
    viewModel: AlbumDetailViewModel = hiltViewModel(),
) {
    val id = remember(albumId) { UUID.fromString(albumId) }
    remember(id) { viewModel.seed(id) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(id) {
        viewModel.load(id)
        onPauseOrDispose {}
    }
    OfflineModeReload { viewModel.load(id) }

    AlbumDetailLayout(
        state = state,
        onBack = navigateBack,
        onArtistClick = onArtistClick,
        onAlbumClick = onAlbumClick,
        onEditImages = { state.album?.let { navigateToEditImages(it.id.toString()) } },
        onIdentify = { state.album?.let { navigateToIdentify(it.id.toString()) } },
        onPlay = { viewModel.play() },
        onShuffle = { viewModel.play(shuffle = true) },
        onFavorite = { viewModel.toggleFavorite(id) },
        onAddToQueue = viewModel::addToQueue,
        onSongClick = { songId -> viewModel.play(songId) },
        onSongPlayNext = viewModel::playNextSong,
        onSongAddToQueue = viewModel::addSongToQueue,
        onSongToggleFavorite = viewModel::toggleSongFavorite,
        onRetry = { viewModel.retry(id) },
        onRefresh = { viewModel.load(id, fromPull = true) },
        onIdentifyApplied = { viewModel.load(id) },
    )
}

@Composable
private fun AlbumDetailLayout(
    state: AlbumDetailState,
    onBack: () -> Unit,
    onArtistClick: (artistId: String) -> Unit,
    onAlbumClick: (albumId: String) -> Unit,
    onEditImages: () -> Unit,
    onIdentify: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onFavorite: () -> Unit,
    onAddToQueue: () -> Unit,
    onSongClick: (UUID) -> Unit,
    onSongPlayNext: (FindroidMusicSong) -> Unit,
    onSongAddToQueue: (FindroidMusicSong) -> Unit,
    onSongToggleFavorite: (FindroidMusicSong) -> Unit,
    onRetry: () -> Unit,
    onRefresh: () -> Unit = onRetry,
    onIdentifyApplied: () -> Unit,
) {
    val safePadding = rememberSafePadding()
    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter
    val listState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    val album = state.album
    var showMediaDetails by remember { mutableStateOf(false) }
    var mediaDetailsSong by remember { mutableStateOf<FindroidMusicSong?>(null) }

    TopBarPageShell(
        topBar = {
            if (album != null) {
                ItemTopBar(
                    hasBackButton = true,
                    onBackClick = onBack,
                    trailingContent = {
                        AppButtonGroup {
                            AppIconButton(
                                onClick = { album.artistId?.let { onArtistClick(it.toString()) } },
                                variant = AppButtonVariant.Secondary,
                                enabled = album.artistId != null,
                                content = {
                                    Icon(
                                        painter = painterResource(CoreR.drawable.ic_user),
                                        contentDescription =
                                            stringResource(FilmR.string.music_artist_label),
                                        modifier = Modifier.size(AppIconSize),
                                    )
                                },
                            )
                            DetailActionsMenu(
                                itemId = album.id,
                                actions =
                                    setOf(
                                        DetailAction.MEDIA_DETAILS,
                                        DetailAction.IDENTIFY,
                                        DetailAction.REFRESH_METADATA,
                                        DetailAction.EDIT_IMAGES,
                                    ),
                                onMediaDetailsClick = { showMediaDetails = true },
                                onIdentify = onIdentify,
                                onEditImages = onEditImages,
                                onIdentifyApplied = onIdentifyApplied,
                                onDeleted = onBack,
                            )
                        }
                    },
                )
            }
        }
    ) {
        AppPullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
            state = pullToRefreshState,
            translateContent = false,
        ) {
            SkeletonCrossfade(
                contentReady = album != null,
                modifier = Modifier.fillMaxSize(),
                placeholder = {
                    val error = state.error
                    if (error != null) {
                        FullPageError(
                            onRefresh = onRetry,
                            isRefreshing = state.isRefreshing,
                            error = error,
                        )
                    } else {
                        MusicDetailSkeleton(MusicDetailKind.ALBUM)
                    }
                },
            ) {
                if (album != null) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = paddingBottom),
                    ) {
                        item(key = "album-header") {
                            MusicDetailHeader(
                                images = album.images,
                                lazyListState = listState,
                                modifier = Modifier.animateItem(),
                            ) {
                                val titleSublabel = resolveTitleSublabel(album.name, null, null)
                                Column(
                                    modifier = headerContentModifier(paddingStart, paddingEnd),
                                    horizontalAlignment = headerHorizontalAlignment(),
                                ) {
                                    ItemTitle(
                                        title = album.name,
                                        logoUri = album.images.logo,
                                    )
                                    if (titleSublabel != null) {
                                        Spacer(Modifier.height(MaterialTheme.spacings.small))
                                        Text(
                                            text = titleSublabel,
                                            style =
                                                MaterialTheme.typography.bodyMedium.asLabelStyle(),
                                            color =
                                                MaterialTheme.colorScheme.onBackground.copy(
                                                    alpha = 0.85f
                                                ),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    val facts =
                                        listOfNotNull(
                                                album.artistName,
                                                album.productionYear?.toString(),
                                            )
                                            .joinToString(" • ")
                                    if (facts.isNotBlank()) {
                                        Spacer(
                                            Modifier.height(
                                                if (titleSublabel != null) {
                                                    LabelSublabelDefaults.Gutter
                                                } else {
                                                    MaterialTheme.spacings.small
                                                }
                                            )
                                        )
                                        Text(
                                            text = facts,
                                            style =
                                                MaterialTheme.typography.bodyMedium
                                                    .asSublabelStyle(),
                                            color =
                                                MaterialTheme.colorScheme.onBackground.copy(
                                                    alpha = 0.85f
                                                ),
                                        )
                                    }
                                    Spacer(Modifier.height(MaterialTheme.spacings.small))
                                    DetailBadgeRow(
                                        labels =
                                            album.genres.take(3) +
                                                listOfNotNull(
                                                    album.songCount?.let {
                                                        stringResource(
                                                            FilmR.string.music_song_count,
                                                            it,
                                                        )
                                                    }
                                                )
                                    )
                                    Spacer(Modifier.height(MaterialTheme.spacings.default))
                                    MusicActionsBar(
                                        favorite = album.favorite,
                                        onPlay = onPlay,
                                        onShuffle = onShuffle,
                                        onFavorite = onFavorite,
                                        onAddToQueue = onAddToQueue,
                                    )
                                }
                            }
                        }

                        if (!state.detailsLoaded && state.error == null) {
                            item(key = "album-body-skeleton") {
                                AlbumBodySkeleton(
                                    paddingStart = paddingStart,
                                    paddingEnd = paddingEnd,
                                    showRecommendations = state.showRecommendations,
                                )
                            }
                        } else {
                            item(key = "album-overview") {
                                Column(
                                    modifier =
                                        Modifier.animateItem()
                                            .padding(start = paddingStart, end = paddingEnd)
                                ) {
                                    Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                    if (album.overview.isNotBlank()) {
                                        Text(
                                            text = stringResource(CoreR.string.overview_label),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(Modifier.height(MaterialTheme.spacings.small))
                                        OverviewText(
                                            text = album.overview,
                                            maxCollapsedLines = 3,
                                        )
                                        Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                    }
                                }
                            }

                            item(key = "album-songs") {
                                Section(
                                    title = stringResource(FilmR.string.music_songs),
                                    modifier = Modifier.animateItem(),
                                    titleModifier = Modifier.padding(horizontal = paddingStart),
                                    trailingContent = {
                                        AnimatedCountBadge(
                                            count = state.songs.size,
                                            modifier = Modifier.padding(start = 8.dp),
                                        )
                                    },
                                ) {
                                    if (state.songs.isEmpty()) {
                                        if (state.detailsLoaded && state.error == null) {
                                            Text(
                                                text = stringResource(FilmR.string.music_no_songs),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier =
                                                    Modifier.padding(horizontal = paddingStart),
                                            )
                                        }
                                    } else {
                                        Column {
                                            state.songs.forEachIndexed { index, song ->
                                                AlbumSongRow(
                                                    song = song,
                                                    horizontalPadding = paddingStart,
                                                    trailingDivider =
                                                        index < state.songs.lastIndex,
                                                    onClick = { onSongClick(song.id) },
                                                    onPlayNext = { onSongPlayNext(song) },
                                                    onAddToQueue = { onSongAddToQueue(song) },
                                                    onToggleFavorite = {
                                                        onSongToggleFavorite(song)
                                                    },
                                                    onViewArtist =
                                                        song.artistId?.let { artistId ->
                                                            {
                                                                onArtistClick(artistId.toString())
                                                            }
                                                        },
                                                    onMediaDetails = {
                                                        mediaDetailsSong = song
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "album-media-overview") {
                                Column(
                                    modifier =
                                        Modifier.animateItem()
                                            .padding(start = paddingStart, end = paddingEnd)
                                ) {
                                    Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                    MediaOverviewSection(
                                        rows = albumInfoRows(album, state.songs),
                                        onViewMediaDetails = { showMediaDetails = true },
                                    )
                                }
                            }

                            if (
                                state.showRecommendations &&
                                    state.moreFromArtist.isNotEmpty() &&
                                    album.artistName != null
                            ) {
                                item(key = "album-more-by") {
                                    Column(modifier = Modifier.animateItem()) {
                                        Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                        DetailMusicAlbumRow(
                                            title =
                                                stringResource(
                                                    FilmR.string.more_by,
                                                    album.artistName.orEmpty(),
                                                ),
                                            albums = state.moreFromArtist,
                                            onAlbumClick = { onAlbumClick(it.id.toString()) },
                                            contentPadding =
                                                PaddingValues(
                                                    start = paddingStart,
                                                    end = paddingEnd,
                                                ),
                                        )
                                    }
                                }
                            }
                        }

                        item(key = "album-bottom-spacer") {
                            Spacer(Modifier.height(MaterialTheme.spacings.medium))
                        }
                    }
                }
            }
        }
    }

    if (showMediaDetails) {
        album?.let {
            MediaDetailDialog(
                info = it.toMediaDetailInfo(),
                onDismiss = { showMediaDetails = false },
            )
        }
    }

    mediaDetailsSong?.let { song ->
        MediaDetailDialog(
            info = song.toMediaDetailInfo(),
            onDismiss = { mediaDetailsSong = null },
        )
    }
}

/** Body placeholder shown under a cached album header until the full payload arrives. */
@Composable
private fun AlbumBodySkeleton(
    paddingStart: Dp,
    paddingEnd: Dp,
    showRecommendations: Boolean,
) {
    val skeleton = rememberSkeletonStyle()
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = paddingStart, end = paddingEnd)) {
            Spacer(Modifier.height(MaterialTheme.spacings.medium))
            SkeletonBox(modifier = Modifier.width(112.dp).height(20.dp), style = skeleton)
            Spacer(Modifier.height(MaterialTheme.spacings.small))
            repeat(3) { index ->
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth(if (index == 2) 0.62f else 1f).height(14.dp),
                    style = skeleton,
                )
                if (index < 2) Spacer(Modifier.height(MaterialTheme.spacings.small))
            }
        }
        Spacer(Modifier.height(MaterialTheme.spacings.medium))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = paddingStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SkeletonBox(modifier = Modifier.width(72.dp).height(20.dp), style = skeleton)
            SkeletonBox(modifier = Modifier.width(26.dp).height(20.dp), style = skeleton)
        }
        repeat(6) { index ->
            AlbumSongRowSkeleton(horizontalPadding = paddingStart, skeleton = skeleton)
            if (index < 5) {
                HorizontalDivider(
                    color = DividerDefaults.color.copy(alpha = 0.2f),
                    modifier = Modifier.padding(horizontal = paddingStart),
                )
            }
        }
        if (showRecommendations) {
            Spacer(Modifier.height(MaterialTheme.spacings.medium))
            DetailPosterRowSkeleton(gutter = paddingStart)
        }
    }
}

@Composable
private fun AlbumSongRowSkeleton(horizontalPadding: Dp, skeleton: SkeletonStyle) {
    Row(
        modifier =
            Modifier.fillMaxWidth().padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        SkeletonBox(modifier = Modifier.size(44.dp), style = skeleton, shape = CircleShape)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
        ) {
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(0.55f).height(14.dp),
                style = skeleton,
            )
            SkeletonBox(
                modifier = Modifier.fillMaxWidth(0.32f).height(12.dp),
                style = skeleton,
            )
        }
        SkeletonBox(modifier = Modifier.width(30.dp).height(12.dp), style = skeleton)
    }
}

@Composable
private fun AlbumSongRow(
    song: FindroidMusicSong,
    horizontalPadding: Dp,
    trailingDivider: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onViewArtist: (() -> Unit)?,
    onMediaDetails: () -> Unit,
) {
    MusicTrackRow(
        modifier = Modifier.padding(horizontal = horizontalPadding),
        title = song.name,
        subtitle = song.artistName.orEmpty(),
        imageUri = song.images.primary,
        isCurrent = false,
        onClick = onClick,
        trailingText = formatDuration(song.runtimeTicks),
        trailingDivider = trailingDivider,
        showActionsButton = false,
        actions =
            buildList {
                add(
                    MusicRowAction(
                        label = stringResource(CoreR.string.play),
                        icon = CoreR.drawable.ic_play,
                        onClick = onClick,
                    )
                )
                add(
                    MusicRowAction(
                        label = stringResource(FilmR.string.music_play_next),
                        icon = CoreR.drawable.ic_skip_forward,
                        onClick = onPlayNext,
                    )
                )
                add(
                    MusicRowAction(
                        label = stringResource(FilmR.string.music_add_to_queue),
                        icon = CoreR.drawable.ic_plus,
                        onClick = onAddToQueue,
                    )
                )
                add(
                    MusicRowAction(
                        label =
                            stringResource(
                                if (song.favorite) CoreR.string.remove_from_favorites
                                else CoreR.string.add_to_favorites
                            ),
                        icon =
                            if (song.favorite) CoreR.drawable.ic_heart_filled
                            else CoreR.drawable.ic_heart,
                        iconTint = if (song.favorite) Red else null,
                        dismissOnClick = false,
                        onClick = onToggleFavorite,
                    )
                )
                add(
                    MusicRowAction(
                        label = stringResource(CoreR.string.media_details),
                        icon = CoreR.drawable.ic_notification_box,
                        onClick = onMediaDetails,
                    )
                )
                if (onViewArtist != null) {
                    add(
                        MusicRowAction(
                            label = stringResource(FilmR.string.music_view_artist),
                            icon = CoreR.drawable.ic_user,
                            group = MusicRowActionGroup.Navigation,
                            onClick = onViewArtist,
                        )
                    )
                }
            },
    )
}

@Composable
private fun albumInfoRows(
    album: FindroidMusicAlbum,
    songs: List<FindroidMusicSong>,
): List<InfoListRow> =
    buildList {
        album.artistName?.trim()?.takeIf { it.isNotEmpty() }?.let { artist ->
            add(InfoListRow(label = stringResource(FilmR.string.music_artist_label), value = artist))
        }
        (album.productionYear ?: album.premiereDate?.year)?.let { year ->
            add(InfoListRow(label = stringResource(FilmR.string.music_year_label), value = year.toString()))
        }
        val songCount = album.songCount?.takeIf { it > 0 } ?: songs.size
        if (songCount > 0) {
            add(
                InfoListRow(
                    label = stringResource(FilmR.string.music_songs_label),
                    value = songCount.toString(),
                )
            )
        }
        val runtimeTicks =
            album.runtimeTicks.takeIf { it > 0 } ?: songs.sumOf { it.runtimeTicks }
        formatRuntimeDuration(runtimeTicks)?.let { runtime ->
            add(
                InfoListRow(
                    label = stringResource(FilmR.string.music_runtime_label),
                    value = runtime,
                )
            )
        }
        val genres = album.genres.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (genres.isNotEmpty()) {
            add(
                InfoListRow(
                    label = stringResource(CoreR.string.genres),
                    value = genres.first(),
                    values = genres.drop(1),
                )
            )
        }
        val studios = album.studios.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (studios.isNotEmpty()) {
            add(
                InfoListRow(
                    label = stringResource(CoreR.string.media_info_studio),
                    value = studios.first(),
                    values = studios.drop(1),
                )
            )
        }
    }

@Composable
private fun AnimatedCountBadge(count: Int, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = count,
        transitionSpec = {
            (fadeIn(AppMotion.fadeIn) +
                scaleIn(AppMotion.fastSpatial(), initialScale = 0.8f)) togetherWith
                (fadeOut(AppMotion.fastEffects()) +
                    scaleOut(AppMotion.fastEffects(), targetScale = 0.8f))
        },
        modifier = modifier,
        label = "album-count-badge",
    ) { value ->
        ItemCountBadge(count = value)
    }
}

private fun formatDuration(ticks: Long): String {
    val seconds = (ticks / 10_000_000L).coerceAtLeast(0L)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
