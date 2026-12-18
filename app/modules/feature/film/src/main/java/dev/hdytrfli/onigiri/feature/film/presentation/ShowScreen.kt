package dev.hdytrfli.onigiri.feature.film.presentation

import android.widget.Toast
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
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
import dev.hdytrfli.onigiri.feature.film.presentation.components.Direction
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.GridRows
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoText
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeaderContent
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaDetailDialog
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.PosterGridRowsSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonKind
import dev.hdytrfli.onigiri.feature.film.presentation.components.toMediaDetailInfo
import dev.hdytrfli.onigiri.feature.film.presentation.show.ShowAction
import dev.hdytrfli.onigiri.feature.film.presentation.show.ShowState
import dev.hdytrfli.onigiri.feature.film.presentation.show.ShowViewModel
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.preview.dummyShow
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.LocalContentSpacingScale
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemKind

@Composable
fun ShowScreen(
    showId: UUID,
    navigateBack: () -> Unit,
    navigateHome: () -> Unit,
    navigateToItem: (item: FindroidItem) -> Unit,
    navigateToPerson: (personId: UUID) -> Unit,
    navigateToIdentify: (itemId: UUID) -> Unit,
    navigateToEditImages: (itemId: UUID) -> Unit,
    viewModel: ShowViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val playbackLauncher = LocalPlaybackLauncher.current
    val uriHandler = LocalUriHandler.current

    remember(showId) { viewModel.seed(showId) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    // The player runs in its own activity, so returning from playback only resumes this screen.
    // Reload on resume so anything playback changed is reflected.
    LifecycleResumeEffect(showId) {
        viewModel.load(showId)
        onPauseOrDispose {}
    }
    OfflineModeReload { viewModel.load(showId) }

    ShowScreenLayout(
        state = state,
        onAction = { action ->
            when (action) {
                is ShowAction.Play -> {
                    playbackLauncher.launch(showId, BaseItemKind.SERIES, false)
                }
                is ShowAction.PlayTrailer -> {
                    try {
                        uriHandler.openUri(action.trailer)
                    } catch (e: IllegalArgumentException) {
                        Toast.makeText(context, e.localizedMessage, Toast.LENGTH_SHORT).show()
                    }
                }
                is ShowAction.OnBackClick -> navigateBack()
                is ShowAction.OnHomeClick -> navigateHome()
                is ShowAction.NavigateToItem -> navigateToItem(action.item)
                is ShowAction.NavigateToPerson -> navigateToPerson(action.personId)
                else -> Unit
            }
            viewModel.onAction(action)
        },
        onIdentify = navigateToIdentify,
        onIdentifyApplied = { viewModel.load(showId) },
        onEditImages = navigateToEditImages,
        onRetry = { viewModel.load(showId) },
        onRefresh = { viewModel.load(showId, fromPull = true) },
    )
}

@Composable
private fun ShowScreenLayout(
    state: ShowState,
    onAction: (ShowAction) -> Unit,
    onIdentify: (UUID) -> Unit = {},
    onIdentifyApplied: () -> Unit = {},
    onEditImages: (UUID) -> Unit = {},
    onRetry: () -> Unit = {},
    onRefresh: () -> Unit = onRetry,
) {
    val safePadding = rememberSafePadding()

    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter

    val scrollState = rememberScrollState()
    val pullToRefreshState = rememberPullToRefreshState()
    var showMediaDetails by remember { mutableStateOf(false) }

    val spacingScale = LocalContentSpacingScale.current

    TopBarPageShell(
        topBar = {
            ItemTopBar(
                hasBackButton = true,
                onBackClick = { onAction(ShowAction.OnBackClick) },
                trailingContent = {
                    state.show?.let { show ->
                        DetailActionsMenu(
                            itemId = show.id,
                            actions =
                                setOf(
                                    DetailAction.MEDIA_DETAILS,
                                    DetailAction.IDENTIFY,
                                    DetailAction.REFRESH_METADATA,
                                    DetailAction.EDIT_IMAGES,
                                ),
                            onMediaDetailsClick = { showMediaDetails = true },
                            onIdentify = { onIdentify(show.id) },
                            onIdentifyApplied = onIdentifyApplied,
                            onEditImages = { onEditImages(show.id) },
                            onDeleted = { onAction(ShowAction.OnBackClick) },
                        )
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
            val show = state.show
            if (show == null) {
                val error = state.error
                if (error != null) {
                    FullPageError(onRefresh = onRetry, isRefreshing = false, error = error)
                } else {
                    DetailSkeleton(SkeletonKind.SHOW)
                }
            } else {
                key(show.id) {
                    Column(modifier = Modifier.fillMaxWidth().verticalScroll(scrollState)) {
                        ItemHeader(
                            item = show,
                            scrollState = scrollState,
                            content = {
                                ItemHeaderContent(
                                    onMediaDetailsClick = { showMediaDetails = true },
                                    item = show,
                                    paddingStart = paddingStart,
                                    paddingEnd = paddingEnd,
                                    onPlayClick = { startFromBeginning ->
                                        onAction(
                                            ShowAction.Play(startFromBeginning = startFromBeginning)
                                        )
                                    },
                                    onMarkAsPlayedClick = {
                                        onAction(
                                            if (show.played) {
                                                ShowAction.UnmarkAsPlayed
                                            } else {
                                                ShowAction.MarkAsPlayed
                                            }
                                        )
                                    },
                                    onMarkAsFavoriteClick = {
                                        onAction(
                                            if (show.favorite) {
                                                ShowAction.UnmarkAsFavorite
                                            } else {
                                                ShowAction.MarkAsFavorite
                                            }
                                        )
                                    },
                                    canPlay = state.seasons.isNotEmpty(),
                                )
                            },
                        )
                        if (!state.detailsLoaded && state.error == null) {
                            DetailSkeleton(
                                kind = SkeletonKind.SHOW,
                                includeHeader = false,
                                scrollable = false,
                            )
                        } else {
                            Column(
                                modifier = Modifier.padding(start = paddingStart, end = paddingEnd)
                            ) {
                                Column(modifier = Modifier.appearOnLoad(index = 0)) {
                                    Text(
                                        text = stringResource(CoreR.string.overview_label),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Spacer(Modifier.height(MaterialTheme.spacings.small))
                                    OverviewText(text = show.overview, maxCollapsedLines = 3)
                                }
                                val hasShortInfo =
                                    state.directors.isNotEmpty() ||
                                        state.writers.isNotEmpty() ||
                                        state.studios.isNotEmpty() ||
                                        !state.originalLanguage.isNullOrBlank()
                                if (hasShortInfo) {
                                    Spacer(
                                        Modifier.height(
                                            MaterialTheme.spacings.medium * spacingScale
                                        )
                                    )
                                    InfoText(
                                        directors = state.directors,
                                        writers = state.writers,
                                        studios = state.studios,
                                        originalLanguage = state.originalLanguage,
                                        modifier = Modifier.appearOnLoad(index = 1),
                                    )
                                    Spacer(
                                        Modifier.height(
                                            MaterialTheme.spacings.medium * spacingScale
                                        )
                                    )
                                }
                            }

                            if (!state.seasonsLoaded && state.error == null) {
                                Column(
                                    modifier =
                                        Modifier.padding(start = paddingStart, end = paddingEnd)
                                            .appearOnLoad(index = 2)
                                ) {
                                    Text(
                                        text = stringResource(CoreR.string.seasons),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Spacer(
                                        Modifier.height(MaterialTheme.spacings.small * spacingScale)
                                    )
                                }
                                PosterGridRowsSkeleton(
                                    modifier =
                                        Modifier.padding(
                                            start = paddingStart,
                                            end = paddingEnd,
                                        ),
                                    columns = gridColumns(GridSize.POSTER),
                                    rows = 1,
                                    showMetadata = true,
                                )
                                Spacer(
                                    Modifier.height(MaterialTheme.spacings.medium * spacingScale)
                                )
                            } else if (state.seasons.isNotEmpty()) {
                                Column(
                                    modifier =
                                        Modifier.padding(start = paddingStart, end = paddingEnd)
                                            .appearOnLoad(index = 2)
                                ) {
                                    Text(
                                        text = stringResource(CoreR.string.seasons),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Spacer(
                                        Modifier.height(MaterialTheme.spacings.small * spacingScale)
                                    )
                                }
                                GridRows(
                                    items = state.seasons,
                                    columns = gridColumns(GridSize.POSTER),
                                    modifier =
                                        Modifier.padding(
                                            start = paddingStart,
                                            end = paddingEnd,
                                        ),
                                ) { season ->
                                    ItemCard(
                                        item = season,
                                        direction = Direction.VERTICAL,
                                        onClick = { onAction(ShowAction.NavigateToItem(season)) },
                                        fillWidth = true,
                                        showYear = true,
                                        showCommunityRating = true,
                                        showAgeRating = true,
                                    )
                                }
                                Spacer(
                                    Modifier.height(MaterialTheme.spacings.medium * spacingScale)
                                )
                            }

                            if (state.actors.isNotEmpty()) {
                                ActorsRow(
                                    actors = state.actors,
                                    onActorClick = { personId ->
                                        onAction(ShowAction.NavigateToPerson(personId))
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
                                        onAction(ShowAction.NavigateToPerson(personId))
                                    },
                                    contentPadding =
                                        PaddingValues(start = paddingStart, end = paddingEnd),
                                    titleRes = CoreR.string.guest_stars,
                                    modifier = Modifier.appearOnLoad(index = 4),
                                )
                            }
                            if (state.showRecommendations) {
                                when {
                                    !state.collectionsLoaded && state.error == null -> {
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
                                            onItemClick = {
                                                onAction(ShowAction.NavigateToItem(it))
                                            },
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
                                    !state.recommendationsLoaded && state.error == null -> {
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
                                            onItemClick = {
                                                onAction(ShowAction.NavigateToItem(it))
                                            },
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

    if (showMediaDetails) {
        state.show?.let { show ->
            MediaDetailDialog(
                info = show.toMediaDetailInfo(),
                onDismiss = { showMediaDetails = false },
            )
        }
    }
}

@PreviewScreenSizes
@Composable
private fun EpisodeScreenLayoutPreview() {
    FindroidTheme { ShowScreenLayout(state = ShowState(show = dummyShow), onAction = {}) }
}
