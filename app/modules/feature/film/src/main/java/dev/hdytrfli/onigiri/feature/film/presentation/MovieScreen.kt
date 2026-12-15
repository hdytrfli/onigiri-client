package dev.hdytrfli.onigiri.feature.film.presentation

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.IntSize
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.components.ActorsRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailAction
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionsMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailItemRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailPosterRowSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.DownloadButton
import dev.hdytrfli.onigiri.feature.film.presentation.components.ExtraInfoText
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoText
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeaderContent
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonKind
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderAction
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderEvent
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderState
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.movie.MovieAction
import dev.hdytrfli.onigiri.feature.film.presentation.movie.MovieState
import dev.hdytrfli.onigiri.feature.film.presentation.movie.MovieViewModel
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.components.AppButtonGroup
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.preview.dummyMovie
import dev.hdytrfli.onigiri.ui.preview.dummyVideoMetadata
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.LocalContentSpacingScale
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.LocalOfflineMode
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.LocalShowMediaDetails
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding
import dev.hdytrfli.onigiri.utils.ObserveAsEvents
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemKind

@Composable
fun MovieScreen(
    movieId: UUID,
    navigateBack: () -> Unit,
    navigateHome: () -> Unit,
    navigateToPerson: (personId: UUID) -> Unit,
    navigateToItem: (item: FindroidItem) -> Unit,
    navigateToSubtitleSearch: (itemId: UUID) -> Unit,
    navigateToIdentify: (itemId: UUID) -> Unit,
    navigateToEditImages: (itemId: UUID) -> Unit,
    navigateToDownloads: () -> Unit,
    viewModel: MovieViewModel = hiltViewModel(),
    downloaderViewModel: DownloaderViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val playbackLauncher = LocalPlaybackLauncher.current
    val uriHandler = LocalUriHandler.current
    val isOfflineMode = LocalOfflineMode.current

    remember(movieId) { viewModel.seed(movieId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val downloaderState by downloaderViewModel.state.collectAsStateWithLifecycle()

    // The player runs in its own activity, so returning from playback only resumes this screen.
    // Reload on resume so the resume position shown in the play button is up to date.
    LifecycleResumeEffect(Unit) {
        viewModel.loadMovie(movieId = movieId)
        onPauseOrDispose {}
    }
    OfflineModeReload { viewModel.loadMovie(movieId = movieId) }

    LaunchedEffect(state.movie) { state.movie?.let { movie -> downloaderViewModel.update(movie) } }

    ObserveAsEvents(downloaderViewModel.events) { event ->
        when (event) {
            is DownloaderEvent.Successful -> {
                viewModel.loadMovie(movieId = movieId)
            }
            is DownloaderEvent.Deleted -> {
                if (isOfflineMode) {
                    navigateBack()
                } else {
                    viewModel.loadMovie(movieId = movieId)
                }
            }
        }
    }

    MovieScreenLayout(
        state = state,
        downloaderState = downloaderState,
        onAction = { action ->
            when (action) {
                is MovieAction.Play -> {
                    playbackLauncher.launch(
                        movieId,
                        BaseItemKind.MOVIE,
                        action.startFromBeginning,
                    )
                }
                is MovieAction.PlayTrailer -> {
                    try {
                        uriHandler.openUri(action.trailer)
                    } catch (e: IllegalArgumentException) {
                        Toast.makeText(context, e.localizedMessage, Toast.LENGTH_SHORT).show()
                    }
                }
                is MovieAction.OnBackClick -> navigateBack()
                is MovieAction.OnHomeClick -> navigateHome()
                is MovieAction.NavigateToPerson -> navigateToPerson(action.personId)
                else -> Unit
            }
            viewModel.onAction(action)
        },
        onDownloaderAction = { action -> downloaderViewModel.onAction(action) },
        onSubtitleSearch = navigateToSubtitleSearch,
        onIdentify = navigateToIdentify,
        onIdentifyApplied = { viewModel.loadMovie(movieId = movieId) },
        onEditImages = navigateToEditImages,
        onNavigateToDownloads = navigateToDownloads,
        onRetry = { viewModel.loadMovie(movieId = movieId) },
        onRefresh = { viewModel.loadMovie(movieId = movieId, fromPull = true) },
        onItemClick = navigateToItem,
    )
}

@Composable
private fun MovieScreenLayout(
    state: MovieState,
    downloaderState: DownloaderState,
    onAction: (MovieAction) -> Unit,
    onDownloaderAction: (DownloaderAction) -> Unit,
    onSubtitleSearch: (UUID) -> Unit = {},
    onIdentify: (UUID) -> Unit = {},
    onIdentifyApplied: () -> Unit = {},
    onEditImages: (UUID) -> Unit = {},
    onNavigateToDownloads: () -> Unit = {},
    onRetry: () -> Unit = {},
    onRefresh: () -> Unit = onRetry,
    onItemClick: (FindroidItem) -> Unit = {},
) {
    val safePadding = rememberSafePadding()

    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter

    val scrollState = rememberScrollState()
    val pullToRefreshState = rememberPullToRefreshState()
    val showDetails = LocalShowMediaDetails.current

    val spacingScale = LocalContentSpacingScale.current

    TopBarPageShell(
        topBar = {
            ItemTopBar(
                hasBackButton = true,
                onBackClick = { onAction(MovieAction.OnBackClick) },
                trailingContent = {
                    state.movie?.let { movie ->
                        AppButtonGroup {
                            DetailActionsMenu(
                                itemId = movie.id,
                                actions =
                                    setOf(
                                        DetailAction.SUBTITLE_SEARCH,
                                        DetailAction.IDENTIFY,
                                        DetailAction.REFRESH_METADATA,
                                        DetailAction.EDIT_IMAGES,
                                    ),
                                onSubtitleSearch = { onSubtitleSearch(movie.id) },
                                onIdentify = { onIdentify(movie.id) },
                                onIdentifyApplied = onIdentifyApplied,
                                onEditImages = { onEditImages(movie.id) },
                                onDeleted = { onAction(MovieAction.OnBackClick) },
                            )
                        }
                    }
                },
            )
        }
    ) {
        AppPullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            state = pullToRefreshState,
            translateContent = false,
        ) {
            val movie = state.movie
            if (movie == null) {
                val error = state.error
                if (error != null) {
                    FullPageError(onRefresh = onRetry, isRefreshing = false, error = error)
                } else {
                    DetailSkeleton(SkeletonKind.MOVIE)
                }
            } else {
                key(movie.id) {
                    Column(modifier = Modifier.fillMaxWidth().verticalScroll(scrollState)) {
                        ItemHeader(
                            item = movie,
                            scrollState = scrollState,
                            content = {
                                ItemHeaderContent(
                                    item = movie,
                                    paddingStart = paddingStart,
                                    paddingEnd = paddingEnd,
                                    badgesLoading = !state.detailsLoaded,
                                    factsLoading = !state.detailsLoaded,
                                    onPlayClick = { startFromBeginning ->
                                        onAction(
                                            MovieAction.Play(
                                                startFromBeginning = startFromBeginning
                                            )
                                        )
                                    },
                                    onMarkAsPlayedClick = {
                                        onAction(
                                            if (movie.played) {
                                                MovieAction.UnmarkAsPlayed
                                            } else {
                                                MovieAction.MarkAsPlayed
                                            }
                                        )
                                    },
                                    onMarkAsFavoriteClick = {
                                        onAction(
                                            if (movie.favorite) {
                                                MovieAction.UnmarkAsFavorite
                                            } else {
                                                MovieAction.MarkAsFavorite
                                            }
                                        )
                                    },
                                    downloadButton = {
                                        DownloadButton(
                                            item = movie,
                                            downloaderState = downloaderState,
                                            onDownloadClick = { storageIndex ->
                                                onDownloaderAction(
                                                    DownloaderAction.Download(
                                                        movie,
                                                        storageIndex,
                                                    )
                                                )
                                            },
                                            onCancelDownloadClick = {
                                                onDownloaderAction(
                                                    DownloaderAction.CancelDownload(movie)
                                                )
                                            },
                                            onDeleteDownloadClick = {
                                                onDownloaderAction(
                                                    DownloaderAction.DeleteDownload(movie)
                                                )
                                            },
                                        )
                                    },
                                    animateEntrance = true,
                                )
                            },
                        )
                        if (!state.detailsLoaded && state.error == null) {
                            DetailSkeleton(
                                kind = SkeletonKind.MOVIE,
                                includeHeader = false,
                                scrollable = false,
                            )
                        } else {
                            Column(
                                modifier = Modifier.padding(start = paddingStart, end = paddingEnd)
                            ) {
                                Spacer(Modifier.height(MaterialTheme.spacings.small * spacingScale))
                                Column(modifier = Modifier.appearOnLoad(index = 0)) {
                                    Text(
                                        text = stringResource(CoreR.string.overview_label),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Spacer(Modifier.height(MaterialTheme.spacings.small))
                                    OverviewText(text = movie.overview, maxCollapsedLines = 3)
                                }
                                Spacer(
                                    Modifier.height(MaterialTheme.spacings.medium * spacingScale)
                                )
                                InfoText(
                                    genres = movie.genres,
                                    director = state.director,
                                    writers = state.writers,
                                    modifier = Modifier.appearOnLoad(index = 1),
                                )
                                Spacer(
                                    Modifier.height(MaterialTheme.spacings.medium * spacingScale)
                                )
                                Column(modifier = Modifier.appearOnLoad(index = 2)) {
                                    AnimatedVisibility(
                                        visible = showDetails && state.videoMetadata != null,
                                        enter =
                                            fadeIn(AppMotion.fadeIn) +
                                                expandVertically(
                                                    animationSpec = MediaDetailsResizeSpec,
                                                    expandFrom = Alignment.Top,
                                                ),
                                        exit =
                                            fadeOut(AppMotion.fadeOut) +
                                                shrinkVertically(
                                                    animationSpec = MediaDetailsResizeSpec,
                                                    shrinkTowards = Alignment.Top,
                                                ),
                                    ) {
                                        Column {
                                            state.videoMetadata?.let { videoMetadata ->
                                                ExtraInfoText(videoMetadata = videoMetadata)
                                            }
                                            Spacer(
                                                Modifier.height(
                                                    MaterialTheme.spacings.medium * spacingScale
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            if (state.actors.isNotEmpty()) {
                                ActorsRow(
                                    actors = state.actors,
                                    onActorClick = { personId ->
                                        onAction(MovieAction.NavigateToPerson(personId))
                                    },
                                    contentPadding =
                                        PaddingValues(start = paddingStart, end = paddingEnd),
                                    modifier = Modifier.appearOnLoad(index = 3),
                                )
                            }
                            if (state.guestStars.isNotEmpty()) {
                                Spacer(
                                    Modifier.height(MaterialTheme.spacings.medium * spacingScale)
                                )
                                ActorsRow(
                                    actors = state.guestStars,
                                    onActorClick = { personId ->
                                        onAction(MovieAction.NavigateToPerson(personId))
                                    },
                                    contentPadding =
                                        PaddingValues(start = paddingStart, end = paddingEnd),
                                    titleRes = CoreR.string.guest_stars,
                                    modifier = Modifier.appearOnLoad(index = 4),
                                )
                            }
                            if (state.showRecommendations) {
                                when {
                                    !state.collectionsLoaded -> {
                                        Spacer(
                                            Modifier.height(
                                                MaterialTheme.spacings.medium * spacingScale
                                            )
                                        )
                                        DetailPosterRowSkeleton(gutter = paddingStart)
                                    }
                                    state.collections.isNotEmpty() -> {
                                        Spacer(
                                            Modifier.height(
                                                MaterialTheme.spacings.medium * spacingScale
                                            )
                                        )
                                        DetailItemRow(
                                            title =
                                                stringResource(FilmR.string.collections_section),
                                            items = state.collections,
                                            onItemClick = onItemClick,
                                            contentPadding =
                                                PaddingValues(
                                                    start = paddingStart,
                                                    end = paddingEnd,
                                                ),
                                            modifier = Modifier.appearOnLoad(index = 5),
                                        )
                                    }
                                }
                                when {
                                    !state.recommendationsLoaded -> {
                                        Spacer(
                                            Modifier.height(
                                                MaterialTheme.spacings.medium * spacingScale
                                            )
                                        )
                                        DetailPosterRowSkeleton(gutter = paddingStart)
                                    }
                                    state.recommendations.isNotEmpty() -> {
                                        Spacer(
                                            Modifier.height(
                                                MaterialTheme.spacings.medium * spacingScale
                                            )
                                        )
                                        DetailItemRow(
                                            title = stringResource(FilmR.string.more_like_this),
                                            items = state.recommendations,
                                            onItemClick = onItemClick,
                                            contentPadding =
                                                PaddingValues(
                                                    start = paddingStart,
                                                    end = paddingEnd,
                                                ),
                                            modifier = Modifier.appearOnLoad(index = 6),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(paddingBottom))
                    }
                }
            }
        }
    }
}

private val MediaDetailsResizeSpec =
    spring<IntSize>(
        dampingRatio = 0.8f,
        stiffness = 380f,
        visibilityThreshold = IntSize.VisibilityThreshold,
    )

@PreviewScreenSizes
@Composable
private fun EpisodeScreenLayoutPreview() {
    FindroidTheme {
        MovieScreenLayout(
            state = MovieState(movie = dummyMovie, videoMetadata = dummyVideoMetadata),
            downloaderState = DownloaderState(),
            onAction = {},
            onDownloaderAction = {},
        )
    }
}
