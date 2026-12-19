package dev.hdytrfli.onigiri.feature.film.presentation.music

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailAction
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionsMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailBadgeRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailMusicArtistRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailPosterRowSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.GridRows
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoListRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCountBadge
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTitle
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaDetailDialog
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaOverviewSection
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.PosterGridRowsSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.Section
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonCrossfade
import dev.hdytrfli.onigiri.feature.film.presentation.components.headerContentModifier
import dev.hdytrfli.onigiri.feature.film.presentation.components.headerHorizontalAlignment
import dev.hdytrfli.onigiri.feature.film.presentation.components.toMediaDetailInfo
import dev.hdytrfli.onigiri.models.FindroidMusicAlbum
import dev.hdytrfli.onigiri.models.FindroidMusicArtist
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.LabelSublabelDefaults
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.components.asLabelStyle
import dev.hdytrfli.onigiri.ui.components.asSublabelStyle
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding
import dev.hdytrfli.onigiri.ui.utils.resolveTitleSublabel
import java.util.UUID

@Composable
fun ArtistDetailScreen(
    artistId: String,
    navigateBack: () -> Unit,
    onAlbumClick: (albumId: String) -> Unit,
    onArtistClick: (artistId: String) -> Unit,
    navigateToEditImages: (itemId: String) -> Unit,
    navigateToIdentify: (itemId: String) -> Unit,
    viewModel: ArtistDetailViewModel = hiltViewModel(),
) {
    val id = remember(artistId) { UUID.fromString(artistId) }
    remember(id) { viewModel.seed(id) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(id) {
        viewModel.load(id)
        onPauseOrDispose {}
    }
    OfflineModeReload { viewModel.load(id) }

    ArtistDetailLayout(
        state = state,
        onBack = navigateBack,
        onAlbumClick = onAlbumClick,
        onArtistClick = onArtistClick,
        onEditImages = { state.artist?.let { navigateToEditImages(it.id.toString()) } },
        onIdentify = { state.artist?.let { navigateToIdentify(it.id.toString()) } },
        onPlay = { viewModel.play(id) },
        onShuffle = { viewModel.play(id, shuffle = true) },
        onFavorite = { viewModel.toggleFavorite(id) },
        onAddToQueue = { viewModel.addToQueue(id) },
        onRetry = { viewModel.retry(id) },
        onRefresh = { viewModel.load(id, fromPull = true) },
        onIdentifyApplied = { viewModel.load(id) },
    )
}

@Composable
private fun ArtistDetailLayout(
    state: ArtistDetailState,
    onBack: () -> Unit,
    onAlbumClick: (albumId: String) -> Unit,
    onArtistClick: (artistId: String) -> Unit,
    onEditImages: () -> Unit,
    onIdentify: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onFavorite: () -> Unit,
    onAddToQueue: () -> Unit,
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
    val artist = state.artist
    var showMediaDetails by remember { mutableStateOf(false) }

    TopBarPageShell(
        topBar = {
            if (artist != null) {
                ItemTopBar(
                    hasBackButton = true,
                    onBackClick = onBack,
                    trailingContent = {
                        DetailActionsMenu(
                            itemId = artist.id,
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
                contentReady = artist != null,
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
                        MusicDetailSkeleton(MusicDetailKind.ARTIST)
                    }
                },
            ) {
                if (artist != null) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = paddingBottom),
                    ) {
                        item(key = "artist-header") {
                            MusicDetailHeader(
                                images = artist.images,
                                lazyListState = listState,
                                modifier = Modifier.animateItem(),
                            ) {
                                val titleSublabel = resolveTitleSublabel(artist.name, null, null)
                                Column(
                                    modifier = headerContentModifier(paddingStart, paddingEnd),
                                    horizontalAlignment = headerHorizontalAlignment(),
                                ) {
                                    ItemTitle(
                                        title = artist.name,
                                        logoUri = artist.images.logo,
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
                                                artist.albumCount?.let {
                                                    stringResource(
                                                        FilmR.string.music_album_count,
                                                        it,
                                                    )
                                                }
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
                                            artist.genres.take(3).ifEmpty {
                                                listOfNotNull(
                                                    artist.albumCount?.let {
                                                        stringResource(
                                                            FilmR.string.music_album_count,
                                                            it,
                                                        )
                                                    }
                                                )
                                            }
                                    )
                                    Spacer(Modifier.height(MaterialTheme.spacings.default))
                                    MusicActionsBar(
                                        favorite = artist.favorite,
                                        onPlay = onPlay,
                                        onShuffle = onShuffle,
                                        onFavorite = onFavorite,
                                        onAddToQueue = onAddToQueue,
                                    )
                                }
                            }
                        }

                        if (!state.detailsLoaded && state.error == null) {
                            item(key = "artist-body-skeleton") {
                                ArtistBodySkeleton(
                                    paddingStart = paddingStart,
                                    paddingEnd = paddingEnd,
                                    showRecommendations = state.showRecommendations,
                                )
                            }
                        } else {
                            if (artist.overview.isNotBlank()) {
                                item(key = "artist-overview") {
                                    Column(modifier = Modifier.animateItem()) {
                                        Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                        Text(
                                            text = stringResource(CoreR.string.overview_label),
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.padding(horizontal = paddingStart),
                                        )
                                        Spacer(Modifier.height(MaterialTheme.spacings.small))
                                        OverviewText(
                                            text = artist.overview,
                                            maxCollapsedLines = 3,
                                            modifier = Modifier.padding(horizontal = paddingStart),
                                        )
                                    }
                                }
                            }

                            item(key = "artist-albums") {
                                Column(modifier = Modifier.animateItem()) {
                                    Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                    Section(
                                        title = stringResource(FilmR.string.music_albums),
                                        titleModifier = Modifier.padding(horizontal = paddingStart),
                                        trailingContent = {
                                            AnimatedCountBadge(
                                                count = state.albums.size,
                                                modifier = Modifier.padding(start = 8.dp),
                                            )
                                        },
                                    ) {
                                        if (state.albums.isEmpty()) {
                                            if (state.detailsLoaded && state.error == null) {
                                                Text(
                                                    text =
                                                        stringResource(
                                                            FilmR.string.music_no_albums
                                                        ),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color =
                                                        MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier =
                                                        Modifier.padding(horizontal = paddingStart),
                                                )
                                            }
                                        } else {
                                            Row(
                                                modifier =
                                                    Modifier.fillMaxWidth()
                                                        .padding(
                                                            start = paddingStart,
                                                            end = paddingEnd,
                                                        )
                                            ) {
                                                GridRows(
                                                    items = state.albums,
                                                    columns = gridColumns(GridSize.POSTER),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) { album ->
                                                    MusicCard(
                                                        title = album.name,
                                                        subtitle =
                                                            listOfNotNull(
                                                                    album.artistName
                                                                        ?: stringResource(
                                                                            FilmR.string
                                                                                .music_unknown_artist
                                                                        ),
                                                                    album.productionYear
                                                                        ?.toString(),
                                                                )
                                                                .joinToString(" · "),
                                                        image = album.images.primary,
                                                        circular = false,
                                                        itemId = album.id,
                                                        onClick = {
                                                            onAlbumClick(album.id.toString())
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "artist-media-overview") {
                                Column(
                                    modifier =
                                        Modifier.animateItem()
                                            .padding(start = paddingStart, end = paddingEnd)
                                ) {
                                    Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                    MediaOverviewSection(
                                        rows = artistInfoRows(artist, state.albums),
                                        onViewMediaDetails = { showMediaDetails = true },
                                    )
                                }
                            }

                            if (state.showRecommendations && state.similarArtists.isNotEmpty()) {
                                item(key = "artist-similar") {
                                    Column(modifier = Modifier.animateItem()) {
                                        Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                        DetailMusicArtistRow(
                                            title = stringResource(FilmR.string.similar_artists),
                                            artists = state.similarArtists,
                                            onArtistClick = { onArtistClick(it.id.toString()) },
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

                        item(key = "artist-bottom-spacer") {
                            Spacer(Modifier.height(MaterialTheme.spacings.medium))
                        }
                    }
                }
            }
        }
    }

    if (showMediaDetails) {
        artist?.let {
            MediaDetailDialog(
                info = it.toMediaDetailInfo(),
                onDismiss = { showMediaDetails = false },
            )
        }
    }
}

/** Body placeholder shown under a cached artist header until the full payload arrives. */
@Composable
private fun ArtistBodySkeleton(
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
            SkeletonBox(modifier = Modifier.width(84.dp).height(20.dp), style = skeleton)
            SkeletonBox(modifier = Modifier.width(26.dp).height(20.dp), style = skeleton)
        }
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        PosterGridRowsSkeleton(
            modifier = Modifier.padding(start = paddingStart, end = paddingEnd),
            columns = gridColumns(GridSize.POSTER),
            rows = 1,
        )
        if (showRecommendations) {
            Spacer(Modifier.height(MaterialTheme.spacings.medium))
            DetailPosterRowSkeleton(gutter = paddingStart)
        }
    }
}

@Composable
private fun artistInfoRows(
    artist: FindroidMusicArtist,
    albums: List<FindroidMusicAlbum>,
): List<InfoListRow> =
    buildList {
        val albumCount = artist.albumCount?.takeIf { it > 0 } ?: albums.size
        if (albumCount > 0) {
            add(
                InfoListRow(
                    label = stringResource(FilmR.string.music_albums),
                    value = albumCount.toString(),
                )
            )
        }
        artist.songCount?.takeIf { it > 0 }?.let { songCount ->
            add(
                InfoListRow(
                    label = stringResource(FilmR.string.music_songs_label),
                    value = songCount.toString(),
                )
            )
        }
        val genres = artist.genres.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (genres.isNotEmpty()) {
            add(
                InfoListRow(
                    label = stringResource(FilmR.string.genres),
                    value = genres.first(),
                    values = genres.drop(1),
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
        label = "artist-count-badge",
    ) { value ->
        ItemCountBadge(count = value)
    }
}
