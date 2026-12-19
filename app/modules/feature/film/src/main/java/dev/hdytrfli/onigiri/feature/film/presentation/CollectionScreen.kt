package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.collection.CollectionAction
import dev.hdytrfli.onigiri.feature.film.presentation.collection.CollectionState
import dev.hdytrfli.onigiri.feature.film.presentation.collection.CollectionViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.components.CollectionPageSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailAction
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionsMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailInfoCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.Direction
import dev.hdytrfli.onigiri.feature.film.presentation.components.EmptyState
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.GridRows
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoListRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeaderContent
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaDetailDialog
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.PosterGridRowsSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonCrossfade
import dev.hdytrfli.onigiri.feature.film.presentation.components.toMediaDetailInfo
import dev.hdytrfli.onigiri.feature.film.presentation.library.ListDisplayField
import dev.hdytrfli.onigiri.models.FindroidBoxSet
import dev.hdytrfli.onigiri.models.FindroidImages
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.ui.components.AppButtonGroup
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.preview.dummyMovies
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemKind

@Composable
fun CollectionScreen(
    collectionId: UUID,
    collectionName: String,
    onItemClick: (item: FindroidItem) -> Unit,
    navigateBack: () -> Unit,
    navigateToEditImages: (itemId: UUID) -> Unit,
    viewModel: CollectionViewModel = hiltViewModel(),
) {
    remember(collectionId) { viewModel.seed(collectionId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val playbackLauncher = LocalPlaybackLauncher.current

    LifecycleResumeEffect(collectionId) {
        viewModel.load(collectionId)
        onPauseOrDispose {}
    }
    OfflineModeReload { viewModel.load(collectionId) }

    CollectionDetailLayout(
        state = state,
        onAction = { action ->
            when (action) {
                is CollectionAction.OnItemClick -> onItemClick(action.item)
                is CollectionAction.OnBackClick -> navigateBack()
            }
        },
        onEditImages = navigateToEditImages,
        onPlayAll = { startFromBeginning ->
            playbackLauncher.launch(
                itemId = collectionId,
                itemKind = BaseItemKind.BOX_SET,
                startFromBeginning = startFromBeginning,
            )
        },
        onTogglePlayed = { viewModel.setPlayed(!(state.collection?.played ?: false)) },
        onToggleFavorite = { viewModel.setFavorite(!(state.collection?.favorite ?: false)) },
        onToggleDisplayField = viewModel::toggleDisplayField,
        onRetry = { viewModel.load(collectionId) },
        onRefresh = { viewModel.load(collectionId, fromPull = true) },
    )
}

@Composable
private fun CollectionDetailLayout(
    state: CollectionState,
    onAction: (CollectionAction) -> Unit,
    onEditImages: (UUID) -> Unit = {},
    onPlayAll: (startFromBeginning: Boolean) -> Unit = {},
    onTogglePlayed: () -> Unit = {},
    onToggleFavorite: () -> Unit = {},
    onToggleDisplayField: (ListDisplayField) -> Unit = {},
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = onRefresh,
    pullToRefreshState: PullToRefreshState = rememberPullToRefreshState(),
) {
    val safePadding = rememberSafePadding()

    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter

    val itemsPadding = PaddingValues(start = paddingStart, end = paddingEnd)
    val scrollState = rememberScrollState()
    var showDisplayDialog by remember { mutableStateOf(false) }
    var showMediaDetails by remember { mutableStateOf(false) }

    // First and last release year across the collection items.
    val yearRange =
        remember(state.items) {
            val years =
                state.items.mapNotNull { item ->
                    when (item) {
                        is FindroidMovie -> item.productionYear
                        is FindroidShow -> item.productionYear
                        else -> null
                    }
                }
            if (years.isEmpty()) {
                null
            } else {
                val min = years.min()
                val max = years.max()
                if (min == max) "$min" else "$min - $max"
            }
        }

    TopBarPageShell(
        topBar = {
            ItemTopBar(
                hasBackButton = true,
                onBackClick = { onAction(CollectionAction.OnBackClick) },
                trailingContent = {
                    AppButtonGroup {
                        state.collection?.let { collection ->
                            DetailActionsMenu(
                                itemId = collection.id,
                                actions =
                                    setOf(
                                        DetailAction.MEDIA_DETAILS,
                                        DetailAction.REFRESH_METADATA,
                                        DetailAction.EDIT_IMAGES,
                                    ),
                                onMediaDetailsClick = { showMediaDetails = true },
                                onEditImages = { onEditImages(collection.id) },
                                onDeleted = { onAction(CollectionAction.OnBackClick) },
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
            modifier = Modifier.fillMaxSize(),
            state = pullToRefreshState,
            translateContent = false,
        ) {
            // A collection that is not cached yet loads behind a page silhouette; a cached header
            // stays visible while its item grid refreshes.
            SkeletonCrossfade(
                contentReady = state.collection != null,
                modifier = Modifier.fillMaxSize(),
                placeholder = {
                    val error = state.error
                    if (error != null) {
                        FullPageError(onRefresh = onRetry, isRefreshing = false, error = error)
                    } else {
                        CollectionPageSkeleton(
                            paddingStart = paddingStart,
                            paddingEnd = paddingEnd,
                            paddingBottom = paddingBottom,
                        )
                    }
                },
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    state.collection
                        ?.takeIf { state.items.isNotEmpty() || !state.detailsLoaded }
                        ?.let { collection ->
                            Column(modifier = Modifier.fillMaxWidth().verticalScroll(scrollState)) {
                                ItemHeader(
                                    item = collection,
                                    scrollState = scrollState,
                                    content = {
                                        ItemHeaderContent(
                                            item = collection,
                                            paddingStart = paddingStart,
                                            paddingEnd = paddingEnd,
                                            facts =
                                                listOfNotNull(
                                                        if (
                                                            state.detailsLoaded ||
                                                                state.items.isNotEmpty()
                                                        ) {
                                                            stringResource(
                                                                CoreR.string.items_count,
                                                                state.items.size,
                                                            )
                                                        } else {
                                                            null
                                                        },
                                                        yearRange,
                                                    )
                                                    .joinToString(" • "),
                                            onPlayClick = { onPlayAll(it) },
                                            onMarkAsPlayedClick = onTogglePlayed,
                                            onMarkAsFavoriteClick = onToggleFavorite,
                                            playLabel = stringResource(CoreR.string.play_all),
                                            canPlay = state.items.isNotEmpty(),
                                        )
                                    },
                                )
                                Column(
                                    modifier =
                                        Modifier.padding(start = paddingStart, end = paddingEnd)
                                            .appearOnLoad(index = 0)
                                ) {
                                    Text(
                                        text = stringResource(CoreR.string.overview_label),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Spacer(Modifier.height(MaterialTheme.spacings.small))
                                    if (collection.overview.isNotBlank()) {
                                        Spacer(Modifier.height(MaterialTheme.spacings.small))
                                        OverviewText(
                                            text = collection.overview,
                                            maxCollapsedLines = 3,
                                        )
                                    }
                                    Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                    DetailInfoCard(
                                        rows =
                                            buildList {
                                                (collection.productionYear
                                                        ?: collection.premiereDate?.year)
                                                    ?.let { year ->
                                                        add(
                                                            InfoListRow(
                                                                label =
                                                                    stringResource(
                                                                        CoreR.string.display_year
                                                                    ),
                                                                value = year.toString(),
                                                            )
                                                        )
                                                    }
                                                val studios =
                                                    collection.studios
                                                        .map { it.trim() }
                                                        .filter { it.isNotEmpty() }
                                                        .distinct()
                                                if (studios.isNotEmpty()) {
                                                    add(
                                                        InfoListRow(
                                                            label =
                                                                stringResource(
                                                                    CoreR.string.media_info_studio
                                                                ),
                                                            value = studios.first(),
                                                            values = studios.drop(1),
                                                        )
                                                    )
                                                }
                                                val genres =
                                                    collection.genres
                                                        .map { it.trim() }
                                                        .filter { it.isNotEmpty() }
                                                        .distinct()
                                                if (genres.isNotEmpty()) {
                                                    add(
                                                        InfoListRow(
                                                            label =
                                                                stringResource(
                                                                    CoreR.string.genres
                                                                ),
                                                            value = genres.first(),
                                                            values = genres.drop(1),
                                                        )
                                                    )
                                                }
                                            },
                                        onViewMediaDetails = { showMediaDetails = true },
                                    )
                                    Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                }
                                if (state.items.isNotEmpty()) {
                                    GridRows(
                                        items = state.items,
                                        columns = gridColumns(GridSize.POSTER),
                                        modifier = Modifier.padding(itemsPadding),
                                    ) { item ->
                                        ItemCard(
                                            item = item,
                                            direction = Direction.VERTICAL,
                                            onClick = {
                                                onAction(CollectionAction.OnItemClick(item))
                                            },
                                            fillWidth = true,
                                            showYear = ListDisplayField.Year in state.displayFields,
                                            showCommunityRating =
                                                ListDisplayField.CommunityRating in
                                                    state.displayFields,
                                            showAgeRating =
                                                ListDisplayField.AgeRating in state.displayFields,
                                        )
                                    }
                                } else if (!state.detailsLoaded && state.error == null) {
                                    PosterGridRowsSkeleton(
                                        modifier = Modifier.padding(itemsPadding),
                                        columns = gridColumns(GridSize.POSTER),
                                        rows = 2,
                                    )
                                }
                                Spacer(Modifier.height(paddingBottom))
                            }
                        }

                    if (state.detailsLoaded && state.items.isEmpty()) {
                        EmptyState(
                            context = stringResource(CoreR.string.empty_context_items),
                            onRefresh = onRefresh,
                        )
                    }
                }
            }
        }
    }

    if (showDisplayDialog) {
        DisplayInfoDialog(
            fields = state.displayFields,
            onToggle = onToggleDisplayField,
            onDismiss = { showDisplayDialog = false },
        )
    }

    if (showMediaDetails) {
        state.collection?.let { collection ->
            MediaDetailDialog(
                info = collection.toMediaDetailInfo(),
                onDismiss = { showMediaDetails = false },
            )
        }
    }
}

@PreviewScreenSizes
@Composable
private fun CollectionDetailLayoutPreview() {
    FindroidTheme {
        CollectionDetailLayout(
            state =
                CollectionState(
                    collection =
                        FindroidBoxSet(
                            id = UUID.randomUUID(),
                            name = "Marvel",
                            overview = "A collection of Marvel movies.",
                            images = FindroidImages(),
                        ),
                    items = dummyMovies,
                ),
            onAction = {},
        )
    }
}
