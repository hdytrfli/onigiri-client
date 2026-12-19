package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.components.ActorsRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailAction
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionsMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailEpisodeRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailGenresSection
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailInfoCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.DownloadButton
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeaderContent
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaDetailDialog
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.ParentNavMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonCrossfade
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonKind
import dev.hdytrfli.onigiri.feature.film.presentation.components.VideoMetadataBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.mediaInfoRows
import dev.hdytrfli.onigiri.feature.film.presentation.components.toMediaDetailInfo
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderAction
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderEvent
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderState
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.episode.EpisodeAction
import dev.hdytrfli.onigiri.feature.film.presentation.episode.EpisodeState
import dev.hdytrfli.onigiri.feature.film.presentation.episode.EpisodeViewModel
import dev.hdytrfli.onigiri.ui.components.AppButtonGroup
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.preview.dummyEpisode
import dev.hdytrfli.onigiri.ui.preview.dummyVideoMetadata
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.LocalContentSpacingScale
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalOfflineMode
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding
import dev.hdytrfli.onigiri.utils.ObserveAsEvents
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemKind

@Composable
fun EpisodeScreen(
    episodeId: UUID,
    navigateBack: () -> Unit,
    navigateHome: () -> Unit,
    navigateToPerson: (personId: UUID) -> Unit,
    navigateToSeason: (seasonId: UUID) -> Unit,
    navigateToShow: (seriesId: UUID) -> Unit,
    navigateToEpisode: (episodeId: UUID) -> Unit,
    navigateToSubtitleSearch: (itemId: UUID) -> Unit,
    navigateToEditImages: (itemId: UUID) -> Unit,
    navigateToDownloads: () -> Unit,
    viewModel: EpisodeViewModel = hiltViewModel(),
    downloaderViewModel: DownloaderViewModel = hiltViewModel(),
) {
    val playbackLauncher = LocalPlaybackLauncher.current
    val isOfflineMode = LocalOfflineMode.current

    remember(episodeId) { viewModel.seed(episodeId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val downloaderState by downloaderViewModel.state.collectAsStateWithLifecycle()

    // The player runs in its own activity, so returning from playback only resumes this screen.
    // Reload on resume so the resume position shown in the play button is up to date.
    LifecycleResumeEffect(episodeId) {
        viewModel.load(episodeId)
        onPauseOrDispose {}
    }
    OfflineModeReload { viewModel.load(episodeId) }

    LaunchedEffect(state.episode) {
        state.episode?.let { episode -> downloaderViewModel.update(episode) }
    }

    ObserveAsEvents(downloaderViewModel.events) { event ->
        when (event) {
            is DownloaderEvent.Successful -> {
                viewModel.load(episodeId)
            }
            is DownloaderEvent.Deleted -> {
                if (isOfflineMode) {
                    navigateBack()
                } else {
                    viewModel.load(episodeId)
                }
            }
        }
    }

    EpisodeScreenLayout(
        state = state,
        downloaderState = downloaderState,
        onAction = { action ->
            when (action) {
                is EpisodeAction.Play -> {
                    playbackLauncher.launch(
                        episodeId,
                        BaseItemKind.EPISODE,
                        action.startFromBeginning,
                    )
                }
                is EpisodeAction.OnBackClick -> navigateBack()
                is EpisodeAction.OnHomeClick -> navigateHome()
                is EpisodeAction.NavigateToPerson -> navigateToPerson(action.personId)
                is EpisodeAction.NavigateToSeason -> navigateToSeason(action.seasonId)
                is EpisodeAction.NavigateToShow -> navigateToShow(action.seriesId)
                else -> Unit
            }
            viewModel.onAction(action)
        },
        onDownloaderAction = { action -> downloaderViewModel.onAction(action) },
        onSubtitleSearch = navigateToSubtitleSearch,
        onEditImages = navigateToEditImages,
        onNavigateToDownloads = navigateToDownloads,
        onRetry = { viewModel.load(episodeId) },
        onRefresh = { viewModel.load(episodeId, fromPull = true) },
        onEpisodeClick = navigateToEpisode,
    )
}

@Composable
private fun EpisodeScreenLayout(
    state: EpisodeState,
    downloaderState: DownloaderState,
    onAction: (EpisodeAction) -> Unit,
    onDownloaderAction: (DownloaderAction) -> Unit,
    onSubtitleSearch: (UUID) -> Unit = {},
    onEditImages: (UUID) -> Unit = {},
    onNavigateToDownloads: () -> Unit = {},
    onRetry: () -> Unit = {},
    onRefresh: () -> Unit = onRetry,
    onEpisodeClick: (UUID) -> Unit = {},
) {
    val safePadding = rememberSafePadding()

    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter

    val scrollState = rememberScrollState()
    val pullToRefreshState = rememberPullToRefreshState()
    var showMediaDetails by remember { mutableStateOf(false) }

    val spacingScale = LocalContentSpacingScale.current

    // Tablet keeps the season line in the header and the extra top-bar actions; compact widths show
    // only the episode name and the back button.
    val showNamesInHeader =
        currentWindowAdaptiveInfo()
            .windowSizeClass
            .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

    TopBarPageShell(
        topBar = {
            ItemTopBar(
                hasBackButton = true,
                onBackClick = { onAction(EpisodeAction.OnBackClick) },
                content = {
                    state.episode?.let { episode ->
                        Spacer(modifier = Modifier.width(MaterialTheme.spacings.small))
                        ParentNavMenu(
                            onShowClick = {
                                onAction(EpisodeAction.NavigateToShow(episode.seriesId))
                            },
                            onSeasonClick = {
                                onAction(EpisodeAction.NavigateToSeason(episode.seasonId))
                            },
                        )
                    }
                },
                trailingContent = {
                    state.episode?.let { episode ->
                        AppButtonGroup {
                            DetailActionsMenu(
                                itemId = episode.id,
                                actions =
                                    setOf(
                                        DetailAction.MEDIA_DETAILS,
                                        DetailAction.SUBTITLE_SEARCH,
                                        DetailAction.REFRESH_METADATA,
                                        DetailAction.EDIT_IMAGES,
                                    ),
                                onMediaDetailsClick = { showMediaDetails = true },
                                onSubtitleSearch = { onSubtitleSearch(episode.id) },
                                onEditImages = { onEditImages(episode.id) },
                                onDeleted = { onAction(EpisodeAction.OnBackClick) },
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
            SkeletonCrossfade(
                contentReady = state.episode != null,
                placeholder = {
                    val error = state.error
                    if (error != null) {
                        FullPageError(onRefresh = onRetry, isRefreshing = false, error = error)
                    } else {
                        DetailSkeleton(SkeletonKind.EPISODE)
                    }
                },
            ) {
                state.episode?.let { episode ->
                    key(episode.id) {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(scrollState)) {
                            ItemHeader(
                                item = episode,
                                scrollState = scrollState,
                                content = {
                                    ItemHeaderContent(
                                        item = episode,
                                        paddingStart = paddingStart,
                                        paddingEnd = paddingEnd,
                                        logoUri = episode.images.showLogo ?: episode.images.logo,
                                        onPlayClick = { startFromBeginning ->
                                            onAction(
                                                EpisodeAction.Play(
                                                    startFromBeginning = startFromBeginning
                                                )
                                            )
                                        },
                                        onMarkAsPlayedClick = {
                                            onAction(
                                                if (episode.played) {
                                                    EpisodeAction.UnmarkAsPlayed
                                                } else {
                                                    EpisodeAction.MarkAsPlayed
                                                }
                                            )
                                        },
                                        onMarkAsFavoriteClick = {
                                            onAction(
                                                if (episode.favorite) {
                                                    EpisodeAction.UnmarkAsFavorite
                                                } else {
                                                    EpisodeAction.MarkAsFavorite
                                                }
                                            )
                                        },
                                        downloadButton = {
                                            DownloadButton(
                                                item = episode,
                                                downloaderState = downloaderState,
                                                onDownloadClick = { storageIndex ->
                                                    onDownloaderAction(
                                                        DownloaderAction.Download(
                                                            episode,
                                                            storageIndex,
                                                        )
                                                    )
                                                },
                                                onCancelDownloadClick = {
                                                    onDownloaderAction(
                                                        DownloaderAction.CancelDownload(episode)
                                                    )
                                                },
                                                onDeleteDownloadClick = {
                                                    onDownloaderAction(
                                                        DownloaderAction.DeleteDownload(episode)
                                                    )
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                            if (!state.detailsLoaded && state.error == null) {
                                DetailSkeleton(
                                    kind = SkeletonKind.EPISODE,
                                    includeHeader = false,
                                    scrollable = false,
                                )
                            } else {
                                Column(
                                    modifier =
                                        Modifier.padding(start = paddingStart, end = paddingEnd)
                                ) {
                                    Spacer(
                                        Modifier.height(MaterialTheme.spacings.small * spacingScale)
                                    )
                                    Column(modifier = Modifier.appearOnLoad(index = 0)) {
                                        Text(
                                            text = stringResource(CoreR.string.overview_label),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(Modifier.height(MaterialTheme.spacings.small))
                                        OverviewText(text = episode.overview, maxCollapsedLines = 3)
                                    }
                                    state.videoMetadata?.let { metadata ->
                                        Spacer(
                                            Modifier.height(
                                                MaterialTheme.spacings.small * spacingScale
                                            )
                                        )
                                        VideoMetadataBar(
                                            videoMetadata = metadata,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    val genres =
                                        episode.genres
                                            .map { it.trim() }
                                            .filter { it.isNotEmpty() }
                                            .distinct()
                                    if (genres.isNotEmpty()) {
                                        Spacer(
                                            Modifier.height(
                                                MaterialTheme.spacings.medium * spacingScale
                                            )
                                        )
                                        DetailGenresSection(
                                            genres = genres,
                                            modifier = Modifier.appearOnLoad(index = 1),
                                        )
                                    }
                                    Spacer(
                                        Modifier.height(
                                            MaterialTheme.spacings.medium * spacingScale
                                        )
                                    )
                                    DetailInfoCard(
                                        rows =
                                            mediaInfoRows(
                                                directors = state.directors,
                                                writers = state.writers,
                                                studios = state.studios,
                                                originalLanguage = state.originalLanguage,
                                                mediaStreams =
                                                    episode.sources
                                                        .firstOrNull()
                                                        ?.mediaStreams
                                                        .orEmpty(),
                                            ),
                                        onViewMediaDetails = { showMediaDetails = true },
                                        modifier = Modifier.appearOnLoad(index = 2),
                                    )
                                    Spacer(
                                        Modifier.height(
                                            MaterialTheme.spacings.medium * spacingScale
                                        )
                                    )
                                }
                                if (state.actors.isNotEmpty()) {
                                    ActorsRow(
                                        actors = state.actors,
                                        onActorClick = { personId ->
                                            onAction(EpisodeAction.NavigateToPerson(personId))
                                        },
                                        contentPadding =
                                            PaddingValues(start = paddingStart, end = paddingEnd),
                                        modifier = Modifier.appearOnLoad(index = 3),
                                    )
                                }
                                if (state.guestStars.isNotEmpty()) {
                                    Spacer(
                                        Modifier.height(
                                            MaterialTheme.spacings.medium * spacingScale
                                        )
                                    )
                                    ActorsRow(
                                        actors = state.guestStars,
                                        onActorClick = { personId ->
                                            onAction(EpisodeAction.NavigateToPerson(personId))
                                        },
                                        contentPadding =
                                            PaddingValues(start = paddingStart, end = paddingEnd),
                                        titleRes = CoreR.string.guest_stars,
                                        modifier = Modifier.appearOnLoad(index = 4),
                                    )
                                }
                                if (
                                    state.showRecommendations &&
                                        state.moreFromSeason.isNotEmpty() &&
                                        state.seasonName != null
                                ) {
                                    Spacer(
                                        Modifier.height(
                                            MaterialTheme.spacings.medium * spacingScale
                                        )
                                    )
                                    DetailEpisodeRow(
                                        title =
                                            stringResource(
                                                FilmR.string.more_episodes_from,
                                                state.seasonName,
                                            ),
                                        episodes = state.moreFromSeason,
                                        onEpisodeClick = { onEpisodeClick(it.id) },
                                        contentPadding =
                                            PaddingValues(start = paddingStart, end = paddingEnd),
                                        modifier = Modifier.appearOnLoad(index = 5),
                                    )
                                }
                            }
                            Spacer(Modifier.height(paddingBottom))
                        }
                    }
                }
            }
        }
    }

    if (showMediaDetails) {
        state.episode?.let { episode ->
            MediaDetailDialog(
                info = episode.toMediaDetailInfo(),
                onDismiss = { showMediaDetails = false },
            )
        }
    }
}

@PreviewScreenSizes
@Composable
private fun EpisodeScreenLayoutPreview() {
    FindroidTheme {
        EpisodeScreenLayout(
            state = EpisodeState(episode = dummyEpisode, videoMetadata = dummyVideoMetadata),
            downloaderState = DownloaderState(),
            onAction = {},
            onDownloaderAction = {},
        )
    }
}
