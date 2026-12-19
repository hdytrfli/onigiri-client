package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailAction
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionsMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailInfoCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.EpisodeGridCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoListRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeaderContent
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaDetailDialog
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.ParentNavMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonCrossfade
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonKind
import dev.hdytrfli.onigiri.feature.film.presentation.components.languageDisplayName
import dev.hdytrfli.onigiri.feature.film.presentation.components.toMediaDetailInfo
import dev.hdytrfli.onigiri.feature.film.presentation.season.SeasonAction
import dev.hdytrfli.onigiri.feature.film.presentation.season.SeasonState
import dev.hdytrfli.onigiri.feature.film.presentation.season.SeasonViewModel
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.preview.dummySeason
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.LocalContentSpacingScale
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemKind

@Composable
fun SeasonScreen(
    seasonId: UUID,
    navigateBack: () -> Unit,
    navigateHome: () -> Unit,
    navigateToItem: (item: FindroidItem) -> Unit,
    navigateToSeries: (seriesId: UUID) -> Unit,
    navigateToEditImages: (itemId: UUID) -> Unit,
    viewModel: SeasonViewModel = hiltViewModel(),
) {
    val playbackLauncher = LocalPlaybackLauncher.current
    remember(seasonId) { viewModel.seed(seasonId) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    // The player runs in its own activity, so returning from playback only resumes this screen.
    // Reload on resume so anything playback changed is reflected.
    LifecycleResumeEffect(seasonId) {
        viewModel.load(seasonId)
        onPauseOrDispose {}
    }
    OfflineModeReload { viewModel.load(seasonId) }

    SeasonScreenLayout(
        state = state,
        onAction = { action ->
            when (action) {
                is SeasonAction.Play -> {
                    playbackLauncher.launch(seasonId, BaseItemKind.SEASON, false)
                }
                is SeasonAction.OnBackClick -> navigateBack()
                is SeasonAction.OnHomeClick -> navigateHome()
                is SeasonAction.NavigateToItem -> navigateToItem(action.item)
                is SeasonAction.NavigateToSeries -> navigateToSeries(action.seriesId)
                else -> Unit
            }
            viewModel.onAction(action)
        },
        onEditImages = navigateToEditImages,
        onRetry = { viewModel.load(seasonId) },
        onRefresh = { viewModel.load(seasonId, fromPull = true) },
    )
}

@Composable
private fun SeasonScreenLayout(
    state: SeasonState,
    onAction: (SeasonAction) -> Unit,
    onEditImages: (UUID) -> Unit = {},
    onRetry: () -> Unit = {},
    onRefresh: () -> Unit = onRetry,
) {
    val safePadding = rememberSafePadding()

    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter

    val lazyListState = rememberLazyListState()
    val pullToRefreshState = rememberPullToRefreshState()
    var showMediaDetails by remember { mutableStateOf(false) }

    val episodeColumns = gridColumns(GridSize.THUMBNAIL)

    val spacingScale = LocalContentSpacingScale.current

    TopBarPageShell(
        topBar = {
            ItemTopBar(
                hasBackButton = true,
                onBackClick = { onAction(SeasonAction.OnBackClick) },
                trailingContent = {
                    state.season?.let { season ->
                        DetailActionsMenu(
                            itemId = season.id,
                            actions =
                                setOf(
                                    DetailAction.MEDIA_DETAILS,
                                    DetailAction.REFRESH_METADATA,
                                    DetailAction.EDIT_IMAGES,
                                ),
                            onMediaDetailsClick = { showMediaDetails = true },
                            onEditImages = { onEditImages(season.id) },
                            onDeleted = { onAction(SeasonAction.OnBackClick) },
                        )
                    }
                },
                content = {
                    state.season?.let { season ->
                        Spacer(modifier = Modifier.width(MaterialTheme.spacings.small))
                        ParentNavMenu(
                            onShowClick = {
                                onAction(SeasonAction.NavigateToSeries(season.seriesId))
                            }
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
            SkeletonCrossfade(
                contentReady = state.season != null,
                placeholder = {
                    val error = state.error
                    if (error != null) {
                        FullPageError(onRefresh = onRetry, isRefreshing = false, error = error)
                    } else {
                        DetailSkeleton(SkeletonKind.SEASON)
                    }
                },
            ) {
                state.season?.let { season ->
                    key(season.id) {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            state = lazyListState,
                            contentPadding = PaddingValues(bottom = paddingBottom),
                            verticalArrangement =
                                Arrangement.spacedBy(MaterialTheme.spacings.default * spacingScale),
                        ) {
                            item {
                                ItemHeader(
                                    item = season,
                                    lazyListState = lazyListState,
                                    content = {
                                        ItemHeaderContent(
                                            item = season,
                                            paddingStart = paddingStart,
                                            paddingEnd = paddingEnd,
                                            title = season.seriesName,
                                            logoUri = season.images.showLogo,
                                            maxLines = 1,
                                            facts =
                                                listOfNotNull(
                                                        season.name,
                                                        season.productionYear?.toString(),
                                                    )
                                                    .joinToString(" • "),
                                            labels =
                                                listOfNotNull(
                                                    if (
                                                        state.detailsLoaded ||
                                                            state.episodes.isNotEmpty()
                                                    ) {
                                                        stringResource(
                                                            CoreR.string.items_count,
                                                            state.episodes.size,
                                                        )
                                                    } else {
                                                        null
                                                    }
                                                ),
                                            ageRating = state.seriesOfficialRating,
                                            rating = state.seriesCommunityRating,
                                            onPlayClick = { startFromBeginning ->
                                                onAction(
                                                    SeasonAction.Play(
                                                        startFromBeginning = startFromBeginning
                                                    )
                                                )
                                            },
                                            onMarkAsPlayedClick = {
                                                onAction(
                                                    if (season.played) {
                                                        SeasonAction.UnmarkAsPlayed
                                                    } else {
                                                        SeasonAction.MarkAsPlayed
                                                    }
                                                )
                                            },
                                            onMarkAsFavoriteClick = {
                                                onAction(
                                                    if (season.favorite) {
                                                        SeasonAction.UnmarkAsFavorite
                                                    } else {
                                                        SeasonAction.MarkAsFavorite
                                                    }
                                                )
                                            },
                                            canPlay = state.episodes.isNotEmpty(),
                                        )
                                    },
                                )
                            }
                            if (!state.detailsLoaded && state.error == null) {
                                item(key = "season-body-skeleton") {
                                    DetailSkeleton(
                                        kind = SkeletonKind.SEASON,
                                        includeHeader = false,
                                        scrollable = false,
                                    )
                                }
                            } else {
                                item(key = "season-overview") {
                                    Column(
                                        modifier =
                                            Modifier.padding(
                                                    start = paddingStart,
                                                    end = paddingEnd,
                                                )
                                                .appearOnLoad(index = 0)
                                    ) {
                                        if (season.overview.isNotBlank()) {
                                            Text(
                                                text = stringResource(CoreR.string.overview_label),
                                                style = MaterialTheme.typography.titleMedium,
                                            )
                                            Spacer(Modifier.height(MaterialTheme.spacings.small))
                                            OverviewText(
                                                text = season.overview,
                                                maxCollapsedLines = 3,
                                            )
                                            Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                        }
                                        DetailInfoCard(
                                            rows =
                                                buildList {
                                                    (season.productionYear
                                                            ?: season.premiereDate?.year)
                                                        ?.let { year ->
                                                            add(
                                                                InfoListRow(
                                                                    label =
                                                                        stringResource(
                                                                            CoreR.string
                                                                                .display_year
                                                                        ),
                                                                    value = year.toString(),
                                                                )
                                                            )
                                                        }
                                                    val episodeCount =
                                                        season.episodeCount?.takeIf { it > 0 }
                                                            ?: state.episodes.size
                                                    if (episodeCount > 0) {
                                                        add(
                                                            InfoListRow(
                                                                label =
                                                                    stringResource(
                                                                        CoreR.string.episodes_label
                                                                    ),
                                                                value = episodeCount.toString(),
                                                            )
                                                        )
                                                    }
                                                    val studios =
                                                        season.studios
                                                            .map { it.trim() }
                                                            .filter { it.isNotEmpty() }
                                                            .distinct()
                                                    if (studios.isNotEmpty()) {
                                                        add(
                                                            InfoListRow(
                                                                label =
                                                                    stringResource(
                                                                        CoreR.string
                                                                            .media_info_studio
                                                                    ),
                                                                value = studios.first(),
                                                                values = studios.drop(1),
                                                            )
                                                        )
                                                    }
                                                    languageDisplayName(
                                                            season.originalLanguage
                                                        )
                                                        ?.let { language ->
                                                            add(
                                                                InfoListRow(
                                                                    label =
                                                                        stringResource(
                                                                            CoreR.string
                                                                                .media_info_original_language
                                                                        ),
                                                                    value = language,
                                                                )
                                                            )
                                                        }
                                                },
                                            onViewMediaDetails = { showMediaDetails = true },
                                        )
                                    }
                                }
                                itemsIndexed(
                                    items = state.episodes.chunked(episodeColumns),
                                    key = { _, rowEpisodes -> rowEpisodes.first().id },
                                ) { rowIndex, rowEpisodes ->
                                    Row(
                                        modifier =
                                            Modifier.fillMaxWidth()
                                                .padding(start = paddingStart, end = paddingEnd)
                                                .animateItem()
                                                .appearOnLoad(index = rowIndex + 1, lift = 8.dp),
                                        horizontalArrangement =
                                            Arrangement.spacedBy(LocalGridGap.current),
                                    ) {
                                        rowEpisodes.forEach { episode ->
                                            EpisodeGridCard(
                                                episode = episode,
                                                onClick = {
                                                    onAction(SeasonAction.NavigateToItem(episode))
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        repeat(episodeColumns - rowEpisodes.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMediaDetails) {
        state.season?.let { season ->
            MediaDetailDialog(
                info =
                    season.toMediaDetailInfo(
                        episodes = state.episodes,
                        seriesOfficialRating = state.seriesOfficialRating,
                        seriesCommunityRating = state.seriesCommunityRating,
                    ),
                onDismiss = { showMediaDetails = false },
            )
        }
    }
}

@PreviewScreenSizes
@Composable
private fun SeasonScreenLayoutPreview() {
    FindroidTheme { SeasonScreenLayout(state = SeasonState(season = dummySeason), onAction = {}) }
}
