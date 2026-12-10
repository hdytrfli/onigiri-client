package dev.hdytrfli.onigiri.feature.film.presentation

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.components.ActorsRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailAction
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionsMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailItemRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DownloadButton
import dev.hdytrfli.onigiri.feature.film.presentation.components.ExtraInfoText
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.HeroFacts
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoText
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTitle
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderAction
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderEvent
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderState
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.movie.MovieAction
import dev.hdytrfli.onigiri.feature.film.presentation.movie.MovieState
import dev.hdytrfli.onigiri.feature.film.presentation.movie.MovieViewModel
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.components.AppButtonGroup
import dev.hdytrfli.onigiri.ui.components.AppLoadingIndicator
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.preview.dummyMovie
import dev.hdytrfli.onigiri.ui.preview.dummyVideoMetadata
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.LocalContentSpacingScale
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalOfflineMode
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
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
    onItemClick: (FindroidItem) -> Unit = {},
) {
    val safePadding = rememberSafePadding()

    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter

    val scrollState = rememberScrollState()
    var showDetails by rememberSaveable { mutableStateOf(false) }

    val spacingScale = LocalContentSpacingScale.current

    TopBarPageShell(
        topBar = {
            ItemTopBar(
                hasBackButton = true,
                onBackClick = { onAction(MovieAction.OnBackClick) },
                trailingContent = {
                    state.movie?.let { movie ->
                        AppButtonGroup {
                            DownloadButton(
                                item = movie,
                                downloaderState = downloaderState,
                                onDownloadClick = { storageIndex ->
                                    onDownloaderAction(
                                        DownloaderAction.Download(movie, storageIndex)
                                    )
                                },
                                onCancelDownloadClick = {
                                    onDownloaderAction(DownloaderAction.CancelDownload(movie))
                                },
                                onDeleteDownloadClick = {
                                    onDownloaderAction(DownloaderAction.DeleteDownload(movie))
                                },
                                onNavigateToDownloads = onNavigateToDownloads,
                            )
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
        state.movie?.let { movie ->
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(scrollState)) {
                ItemHeader(
                    item = movie,
                    scrollState = scrollState,
                    content = {
                        Column(
                            modifier =
                                Modifier.align(Alignment.BottomCenter)
                                    .padding(start = paddingStart, end = paddingEnd),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ItemTitle(
                                title = movie.name,
                                logoUri = movie.images.logo,
                                alignment = Alignment.Center,
                                textAlign = TextAlign.Center,
                            )
                            movie.originalTitle?.let { originalTitle ->
                                if (originalTitle != movie.name) {
                                    Text(
                                        text = originalTitle,
                                        overflow = TextOverflow.Ellipsis,
                                        maxLines = 1,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            Spacer(Modifier.height(MaterialTheme.spacings.small))
                            HeroFacts(item = movie, alignStart = false)
                            Spacer(Modifier.height(MaterialTheme.spacings.default))
                            DetailActionBar(
                                item = movie,
                                onPlayClick = { startFromBeginning ->
                                    onAction(
                                        MovieAction.Play(startFromBeginning = startFromBeginning)
                                    )
                                },
                                onMarkAsPlayedClick = {
                                    when (movie.played) {
                                        true -> onAction(MovieAction.UnmarkAsPlayed)
                                        false -> onAction(MovieAction.MarkAsPlayed)
                                    }
                                },
                                onMarkAsFavoriteClick = {
                                    when (movie.favorite) {
                                        true -> onAction(MovieAction.UnmarkAsFavorite)
                                        false -> onAction(MovieAction.MarkAsFavorite)
                                    }
                                },
                                onToggleDetails = { showDetails = !showDetails },
                                detailsVisible = showDetails,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                )
                Column(modifier = Modifier.padding(start = paddingStart, end = paddingEnd)) {
                    Spacer(Modifier.height(MaterialTheme.spacings.small * spacingScale))
                    Text(
                        text = stringResource(CoreR.string.overview_label),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(MaterialTheme.spacings.small))
                    OverviewText(text = movie.overview, maxCollapsedLines = 3)
                    Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                    InfoText(
                        genres = movie.genres,
                        director = state.director,
                        writers = state.writers,
                    )
                    Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                    AnimatedVisibility(
                        visible = showDetails && state.videoMetadata != null,
                        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
                        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
                    ) {
                        Column {
                            state.videoMetadata?.let { videoMetadata ->
                                ExtraInfoText(videoMetadata = videoMetadata)
                            }
                            Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                        }
                    }
                }
                if (state.actors.isNotEmpty()) {
                    ActorsRow(
                        actors = state.actors,
                        onActorClick = { personId ->
                            onAction(MovieAction.NavigateToPerson(personId))
                        },
                        contentPadding = PaddingValues(start = paddingStart, end = paddingEnd),
                    )
                }
                if (state.guestStars.isNotEmpty()) {
                    Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                    ActorsRow(
                        actors = state.guestStars,
                        onActorClick = { personId ->
                            onAction(MovieAction.NavigateToPerson(personId))
                        },
                        contentPadding = PaddingValues(start = paddingStart, end = paddingEnd),
                        titleRes = CoreR.string.guest_stars,
                    )
                }
                if (state.showRecommendations && state.collections.isNotEmpty()) {
                    Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                    DetailItemRow(
                        title = stringResource(FilmR.string.collections_section),
                        items = state.collections,
                        onItemClick = onItemClick,
                        contentPadding = PaddingValues(start = paddingStart, end = paddingEnd),
                    )
                }
                if (state.showRecommendations && state.recommendations.isNotEmpty()) {
                    Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                    DetailItemRow(
                        title = stringResource(FilmR.string.more_like_this),
                        items = state.recommendations,
                        onItemClick = onItemClick,
                        contentPadding = PaddingValues(start = paddingStart, end = paddingEnd),
                    )
                }
                Spacer(Modifier.height(paddingBottom))
            }
        }
            ?: run {
                val error = state.error
                if (error != null) {
                    FullPageError(onRefresh = onRetry, isRefreshing = false, error = error)
                } else {
                    AppLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }
            }
    }
}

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
