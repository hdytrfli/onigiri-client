package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.feature.film.presentation.components.Direction
import dev.hdytrfli.onigiri.feature.film.presentation.components.HomeHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaSearchBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonCrossfade
import dev.hdytrfli.onigiri.feature.film.presentation.components.WideGridSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.media.MediaAction
import dev.hdytrfli.onigiri.feature.film.presentation.media.MediaState
import dev.hdytrfli.onigiri.feature.film.presentation.media.MediaViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.search.SearchAction
import dev.hdytrfli.onigiri.feature.film.presentation.search.SearchState
import dev.hdytrfli.onigiri.feature.film.presentation.search.SearchViewModel
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.ErrorDialog
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.preview.dummyCollections
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding

@Composable
fun MediaScreen(
    onItemClick: (FindroidItem) -> Unit,
    onSettingsClick: () -> Unit,
    searchExpanded: Boolean,
    onSearchExpand: (Boolean) -> Unit,
    viewModel: MediaViewModel = hiltViewModel(),
    searchViewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val searchState by searchViewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(true) { viewModel.loadData() }
    OfflineModeReload {
        viewModel.loadData()
        searchViewModel.refresh()
    }

    // Back closes the search instead of leaving the page.
    BackHandler(enabled = searchExpanded) { onSearchExpand(false) }
    val pullToRefreshState = rememberPullToRefreshState()

    MediaScreenLayout(
        state = state,
        searchState = searchState,
        searchExpanded = searchExpanded,
        onSearchExpand = onSearchExpand,
        onSettingsClick = onSettingsClick,
        onAction = { action ->
            when (action) {
                is MediaAction.OnItemClick -> onItemClick(action.item)
                else -> Unit
            }
            viewModel.onAction(action)
        },
        onSearchAction = { action ->
            when (action) {
                is SearchAction.OnItemClick -> onItemClick(action.item)
                else -> Unit
            }
            searchViewModel.onAction(action)
        },
        pullToRefreshState = pullToRefreshState,
    )
}

@Composable
private fun MediaScreenLayout(
    state: MediaState,
    searchState: SearchState,
    searchExpanded: Boolean,
    onSearchExpand: (Boolean) -> Unit,
    onSettingsClick: () -> Unit,
    onAction: (MediaAction) -> Unit,
    onSearchAction: (SearchAction) -> Unit,
    pullToRefreshState: PullToRefreshState = rememberPullToRefreshState(),
) {
    val safePadding = rememberSafePadding()

    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    val paddingTop = safePadding.top + MaterialTheme.spacings.small
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter

    val contentPaddingTop = safePadding.top + 88.dp
    val contentPadding =
        PaddingValues(
            start = paddingStart,
            top = contentPaddingTop,
            end = paddingEnd,
            bottom = paddingBottom,
        )

    var showErrorDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        AppPullToRefreshBox(
            isRefreshing = state.isLoading && state.libraries.isNotEmpty(),
            onRefresh = { onAction(MediaAction.OnRetryClick) },
            modifier = Modifier.fillMaxSize(),
            state = pullToRefreshState,
        ) {
            // Cached libraries stay on screen while refreshing; a first load without any shows
            // the wide-card grid silhouette instead of an empty library grid.
            SkeletonCrossfade(
                contentReady = state.libraries.isNotEmpty() || !state.isLoading,
                modifier = Modifier.fillMaxSize(),
                placeholder = {
                    WideGridSkeleton(
                        contentPadding = contentPadding,
                        columns = gridColumns(GridSize.THUMBNAIL),
                        rows = 4,
                    )
                },
            ) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(gridColumns(GridSize.THUMBNAIL)),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    horizontalArrangement = Arrangement.spacedBy(LocalGridGap.current),
                    verticalArrangement = Arrangement.spacedBy(LocalGridGap.current),
                ) {
                    itemsIndexed(
                        state.libraries,
                        key = { _, library -> library.id },
                    ) { index, library ->
                        ItemCard(
                            item = library,
                            direction = Direction.HORIZONTAL,
                            onClick = { onAction(MediaAction.OnItemClick(library)) },
                            modifier = Modifier.animateItem().appearOnLoad(index.coerceIn(0, 6)),
                            fillWidth = true,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = searchExpanded,
            enter =
                fadeIn(AppMotion.fadeIn) +
                    slideInVertically(
                        animationSpec = AppMotion.defaultSpatial(),
                        initialOffsetY = { -it / 10 },
                    ),
            exit =
                fadeOut(AppMotion.fadeOut) +
                    slideOutVertically(
                        animationSpec = AppMotion.fastSpatial(),
                        targetOffsetY = { -it / 10 },
                    ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            MediaSearchBar(
                state = searchState,
                expanded = searchExpanded,
                onExpand = onSearchExpand,
                onAction = onSearchAction,
                modifier = Modifier.fillMaxWidth(),
                paddingStart = paddingStart,
                paddingEnd = paddingEnd,
            )
        }

        HomeHeader(
            serverName = state.serverName ?: "",
            isLoading = state.isLoading,
            isError = state.error != null,
            onErrorClick = { showErrorDialog = true },
            onRetryClick = { onAction(MediaAction.OnRetryClick) },
            onSearchClick = { onSearchExpand(true) },
            onUserClick = onSettingsClick,
            modifier = Modifier.padding(start = paddingStart, top = paddingTop, end = paddingEnd),
        )

        if (state.error != null && showErrorDialog) {
            ErrorDialog(
                exception = state.error,
                onDismissRequest = { showErrorDialog = false },
            )
        }
    }
}

@PreviewScreenSizes
@Composable
private fun MediaScreenLayoutPreview() {
    FindroidTheme {
        MediaScreenLayout(
            state = MediaState(libraries = dummyCollections, serverName = "Jellyfin"),
            searchState = SearchState(),
            searchExpanded = false,
            onSearchExpand = {},
            onSettingsClick = {},
            onAction = {},
            onSearchAction = {},
        )
    }
}
