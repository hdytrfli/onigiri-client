package dev.hdytrfli.onigiri.feature.film.presentation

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.components.ActorsRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailAction
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionsMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailBadgeRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailEpisodeRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.DownloadButton
import dev.hdytrfli.onigiri.feature.film.presentation.components.ExtraInfoText
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.HeroFacts
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoText
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.ParentNavMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonKind
import dev.hdytrfli.onigiri.feature.film.presentation.components.headerContentModifier
import dev.hdytrfli.onigiri.feature.film.presentation.components.headerHorizontalAlignment
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderAction
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderEvent
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderState
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.episode.EpisodeAction
import dev.hdytrfli.onigiri.feature.film.presentation.episode.EpisodeState
import dev.hdytrfli.onigiri.feature.film.presentation.episode.EpisodeViewModel
import dev.hdytrfli.onigiri.ui.components.AppButtonGroup
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.preview.dummyEpisode
import dev.hdytrfli.onigiri.ui.preview.dummyVideoMetadata
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.LocalContentSpacingScale
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalHeaderWide
import dev.hdytrfli.onigiri.ui.utils.LocalOfflineMode
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.LocalShowMediaDetails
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
    LifecycleResumeEffect(Unit) {
        viewModel.loadEpisode(episodeId = episodeId)
        onPauseOrDispose {}
    }
    OfflineModeReload { viewModel.loadEpisode(episodeId = episodeId) }

    LaunchedEffect(state.episode) {
        state.episode?.let { episode -> downloaderViewModel.update(episode) }
    }

    ObserveAsEvents(downloaderViewModel.events) { event ->
        when (event) {
            is DownloaderEvent.Successful -> {
                viewModel.loadEpisode(episodeId = episodeId)
            }
            is DownloaderEvent.Deleted -> {
                if (isOfflineMode) {
                    navigateBack()
                } else {
                    viewModel.loadEpisode(episodeId = episodeId)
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
        onRetry = { viewModel.loadEpisode(episodeId = episodeId) },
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
    onEpisodeClick: (UUID) -> Unit = {},
) {
    val safePadding = rememberSafePadding()

    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter

    val scrollState = rememberScrollState()
    val showDetails = LocalShowMediaDetails.current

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
                            DownloadButton(
                                item = episode,
                                downloaderState = downloaderState,
                                onDownloadClick = { storageIndex ->
                                    onDownloaderAction(
                                        DownloaderAction.Download(episode, storageIndex)
                                    )
                                },
                                onCancelDownloadClick = {
                                    onDownloaderAction(DownloaderAction.CancelDownload(episode))
                                },
                                onDeleteDownloadClick = {
                                    onDownloaderAction(DownloaderAction.DeleteDownload(episode))
                                },
                                onNavigateToDownloads = onNavigateToDownloads,
                            )
                            DetailActionsMenu(
                                itemId = episode.id,
                                actions =
                                    setOf(
                                        DetailAction.SUBTITLE_SEARCH,
                                        DetailAction.REFRESH_METADATA,
                                        DetailAction.EDIT_IMAGES,
                                    ),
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
        state.episode?.let { episode ->
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(scrollState)) {
                ItemHeader(
                    item = episode,
                    scrollState = scrollState,
                    content = {
                        Column(
                            modifier = headerContentModifier(paddingStart, paddingEnd),
                            horizontalAlignment = headerHorizontalAlignment(),
                        ) {
                            Text(
                                text = episode.name,
                                overflow = TextOverflow.Ellipsis,
                                maxLines = 2,
                                style =
                                    MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                                        textAlign =
                                            if (LocalHeaderWide.current) {
                                                androidx.compose.ui.text.style.TextAlign.Start
                                            } else {
                                                androidx.compose.ui.text.style.TextAlign.Center
                                            },
                                    ),
                                textAlign =
                                    if (LocalHeaderWide.current) {
                                        androidx.compose.ui.text.style.TextAlign.Start
                                    } else {
                                        androidx.compose.ui.text.style.TextAlign.Center
                                    },
                            )
                            Spacer(Modifier.height(MaterialTheme.spacings.small))
                            HeroFacts(item = episode, alignStart = LocalHeaderWide.current)
                            Spacer(Modifier.height(MaterialTheme.spacings.small))
                            DetailBadgeRow(
                                labels = emptyList(),
                                ageRating = episode.officialRating,
                                rating = episode.communityRating,
                            )
                            Spacer(Modifier.height(MaterialTheme.spacings.default))
                            DetailActionBar(
                                item = episode,
                                onPlayClick = { startFromBeginning ->
                                    onAction(
                                        EpisodeAction.Play(startFromBeginning = startFromBeginning)
                                    )
                                },
                                onMarkAsPlayedClick = {
                                    when (episode.played) {
                                        true -> onAction(EpisodeAction.UnmarkAsPlayed)
                                        false -> onAction(EpisodeAction.MarkAsPlayed)
                                    }
                                },
                                onMarkAsFavoriteClick = {
                                    when (episode.favorite) {
                                        true -> onAction(EpisodeAction.UnmarkAsFavorite)
                                        false -> onAction(EpisodeAction.MarkAsFavorite)
                                    }
                                },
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
                    OverviewText(text = episode.overview, maxCollapsedLines = 3)
                    Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                    if (state.director != null || state.writers.isNotEmpty()) {
                        InfoText(
                            genres = emptyList(),
                            director = state.director,
                            writers = state.writers,
                        )
                        Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                    }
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
                            onAction(EpisodeAction.NavigateToPerson(personId))
                        },
                        contentPadding = PaddingValues(start = paddingStart, end = paddingEnd),
                    )
                }
                if (state.guestStars.isNotEmpty()) {
                    Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                    ActorsRow(
                        actors = state.guestStars,
                        onActorClick = { personId ->
                            onAction(EpisodeAction.NavigateToPerson(personId))
                        },
                        contentPadding = PaddingValues(start = paddingStart, end = paddingEnd),
                        titleRes = CoreR.string.guest_stars,
                    )
                }
                if (
                    state.showRecommendations &&
                        state.moreFromSeason.isNotEmpty() &&
                        state.seasonName != null
                ) {
                    Spacer(Modifier.height(MaterialTheme.spacings.medium * spacingScale))
                    DetailEpisodeRow(
                        title = stringResource(FilmR.string.more_episodes_from, state.seasonName),
                        episodes = state.moreFromSeason,
                        onEpisodeClick = { onEpisodeClick(it.id) },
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
                    DetailSkeleton(SkeletonKind.EPISODE)
                }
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
