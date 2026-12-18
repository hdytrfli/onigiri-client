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
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCountBadge
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTitle
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaDetailDialog
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.Section
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonCrossfade
import dev.hdytrfli.onigiri.feature.film.presentation.components.headerContentModifier
import dev.hdytrfli.onigiri.feature.film.presentation.components.headerHorizontalAlignment
import dev.hdytrfli.onigiri.feature.film.presentation.components.toMediaDetailInfo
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
        onPlayNext = viewModel::playNext,
        onAddToQueue = viewModel::addToQueue,
        onSongClick = { songId -> viewModel.play(songId) },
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
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onSongClick: (UUID) -> Unit,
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
                                        onPlayNext = onPlayNext,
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
                            if (album.overview.isNotBlank()) {
                                item(key = "album-overview") {
                                    Column(
                                        modifier =
                                            Modifier.animateItem()
                                                .padding(
                                                    start = paddingStart,
                                                    end = paddingEnd,
                                                )
                                    ) {
                                        Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                        Text(
                                            text = stringResource(CoreR.string.overview_label),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(Modifier.height(MaterialTheme.spacings.small))
                                        OverviewText(
                                            text = album.overview,
                                            maxCollapsedLines = 3,
                                        )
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
                                                SongRow(
                                                    song = song,
                                                    horizontalPadding = paddingStart,
                                                    onClick = { onSongClick(song.id) },
                                                )
                                                if (index < state.songs.lastIndex) {
                                                    HorizontalDivider(
                                                        color =
                                                            DividerDefaults.color.copy(
                                                                alpha = 0.2f
                                                            ),
                                                        modifier =
                                                            Modifier.padding(
                                                                horizontal = paddingStart
                                                            ),
                                                    )
                                                }
                                            }
                                        }
                                    }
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
private fun SongRow(
    song: FindroidMusicSong,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .pressScale(interactionSource, pressedScale = 0.97f)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        Box(
            modifier =
                Modifier.size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            if (song.images.primary != null) {
                AsyncImage(
                    model = song.images.primary,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_lucide_disc),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(AppIconSize),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            song.artistName?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = formatDuration(song.runtimeTicks),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
