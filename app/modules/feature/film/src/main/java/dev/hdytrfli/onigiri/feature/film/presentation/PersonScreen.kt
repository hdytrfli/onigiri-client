package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.components.Direction
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.GridRows
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.PersonBodySkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.PersonCreditStats
import dev.hdytrfli.onigiri.feature.film.presentation.components.PersonProfileHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.PersonSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonCrossfade
import dev.hdytrfli.onigiri.feature.film.presentation.detail.DetailRefreshErrorSnackbar
import dev.hdytrfli.onigiri.feature.film.presentation.person.PersonAction
import dev.hdytrfli.onigiri.feature.film.presentation.person.PersonState
import dev.hdytrfli.onigiri.feature.film.presentation.person.PersonViewModel
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidVideo
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.PageTopBar
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.preview.dummyMovies
import dev.hdytrfli.onigiri.ui.preview.dummyPersonDetail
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
fun PersonScreen(
    personId: UUID,
    isAuthor: Boolean = false,
    navigateBack: () -> Unit,
    navigateHome: () -> Unit,
    navigateToItem: (item: FindroidItem) -> Unit,
    viewModel: PersonViewModel = hiltViewModel(),
) {
    remember(personId) { viewModel.seed(personId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    DetailRefreshErrorSnackbar(
        error = state.error,
        enabled = state.detailsLoaded && state.person != null,
    )

    LaunchedEffect(personId) { viewModel.ensureLoaded(personId) }
    OfflineModeReload { viewModel.load(personId) }

    PersonScreenLayout(
        state = state,
        isAuthor = isAuthor,
        onAction = { action ->
            when (action) {
                is PersonAction.NavigateBack -> navigateBack()
                is PersonAction.NavigateHome -> navigateHome()
                is PersonAction.NavigateToItem -> navigateToItem(action.item)
            }
        },
        onRetry = { viewModel.load(personId) },
        onRefresh = { viewModel.load(personId, fromPull = true) },
    )
}

@Composable
private fun PersonScreenLayout(
    state: PersonState,
    isAuthor: Boolean = false,
    onAction: (PersonAction) -> Unit,
    onRetry: () -> Unit = {},
    onRefresh: () -> Unit = onRetry,
) {
    val safePadding = rememberSafePadding()
    val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass
    val wide = windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    // Home-style spine: status bar, 8dp, the floating action bar, 8dp, then content - the same
    // header gap RootPage uses, since PageTopBar floats at the top just like a header.
    val paddingTop =
        safePadding.top + MaterialTheme.spacings.gutter + 48.dp + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter

    val itemsPadding = PaddingValues(start = paddingStart, end = paddingEnd)
    val playbackLauncher = LocalPlaybackLauncher.current
    // Trailers and music videos have no detail page: open them straight in the player instead.
    val openItem: (FindroidItem) -> Unit = { item ->
        if (item is FindroidVideo) {
            playbackLauncher.launch(
                item.id,
                item.kind ?: BaseItemKind.VIDEO,
                startFromBeginning = false,
            )
        } else {
            onAction(PersonAction.NavigateToItem(item))
        }
    }

    TopBarPageShell(
        topBar = {
            PageTopBar(
                title =
                    stringResource(
                        if (isAuthor) {
                            FilmR.string.author_title
                        } else {
                            CoreR.string.cast_amp_crew
                        }
                    ),
                onBack = { onAction(PersonAction.NavigateBack) },
            )
        }
    ) {
        val pullToRefreshState = rememberPullToRefreshState()
        AppPullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
            state = pullToRefreshState,
            translateContent = false,
        ) {
            SkeletonCrossfade(
                contentReady = state.person != null,
                modifier = Modifier.fillMaxSize(),
                placeholder = {
                    val error = state.error
                    if (error != null) {
                        FullPageError(onRefresh = onRetry, isRefreshing = false, error = error)
                    } else {
                        PersonSkeleton()
                    }
                },
            ) {
                val person = state.person
                if (person != null) {
                    val scrollState = rememberScrollState()
                    Column(modifier = Modifier.fillMaxSize().verticalScroll(scrollState)) {
                        PersonProfileHeader(
                            person = person,
                            topPadding = paddingTop,
                            contentPadding = itemsPadding,
                            creditStats =
                                if (state.detailsLoaded || state.error != null) {
                                    PersonCreditStats(
                                        movies = state.starredInMovies.size,
                                        shows = state.starredInShows.size,
                                        episodes = state.starredInEpisodes.size,
                                        books = state.books.size,
                                        audiobooks = state.audiobooks.size,
                                    )
                                } else {
                                    null
                                },
                            isAuthor = isAuthor,
                            scrollState = scrollState,
                            wideLayout = wide,
                        )

                        if (!state.detailsLoaded && state.error == null) {
                            PersonBodySkeleton()
                        } else {
                            if (person.overview.isNotBlank()) {
                                OverviewText(
                                    text = person.overview,
                                    modifier = Modifier.padding(itemsPadding),
                                    maxCollapsedLines = 3,
                                )
                            }

                            Spacer(Modifier.height(MaterialTheme.spacings.default))

                            Column(
                                verticalArrangement =
                                    Arrangement.spacedBy(MaterialTheme.spacings.default)
                            ) {
                                PersonSection(
                                    title = stringResource(CoreR.string.movies_label),
                                    items = state.starredInMovies,
                                    thumbnail = false,
                                    itemsPadding = itemsPadding,
                                    onItemClick = openItem,
                                    index = 1,
                                )
                                PersonSection(
                                    title = stringResource(CoreR.string.shows_label),
                                    items = state.starredInShows,
                                    thumbnail = false,
                                    itemsPadding = itemsPadding,
                                    onItemClick = openItem,
                                    index = 2,
                                )
                                PersonSection(
                                    title = stringResource(CoreR.string.episodes_label),
                                    items = state.starredInEpisodes,
                                    thumbnail = true,
                                    itemsPadding = itemsPadding,
                                    onItemClick = openItem,
                                    index = 3,
                                )
                                PersonSection(
                                    title = stringResource(CoreR.string.trailers_label),
                                    items = state.starredInTrailers,
                                    thumbnail = true,
                                    itemsPadding = itemsPadding,
                                    onItemClick = openItem,
                                    index = 4,
                                )
                                PersonSection(
                                    title = stringResource(CoreR.string.music_videos_label),
                                    items = state.starredInMusicVideos,
                                    thumbnail = true,
                                    itemsPadding = itemsPadding,
                                    onItemClick = openItem,
                                    index = 5,
                                )
                                PersonSection(
                                    title = stringResource(CoreR.string.audiobooks_label),
                                    items = state.audiobooks,
                                    thumbnail = false,
                                    itemsPadding = itemsPadding,
                                    onItemClick = openItem,
                                    index = 6,
                                )
                                PersonSection(
                                    title = stringResource(CoreR.string.books_label),
                                    items = state.books,
                                    thumbnail = false,
                                    itemsPadding = itemsPadding,
                                    onItemClick = openItem,
                                    index = 7,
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

@Composable
private fun PersonSection(
    title: String,
    items: List<FindroidItem>,
    thumbnail: Boolean,
    itemsPadding: PaddingValues,
    onItemClick: (FindroidItem) -> Unit,
    index: Int = 0,
) {
    if (items.isEmpty()) return
    Column(modifier = Modifier.appearOnLoad(index)) {
        Text(
            text = title,
            modifier = Modifier.padding(itemsPadding),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacings.extraSmall))
        GridRows(
            items = items,
            columns = gridColumns(if (thumbnail) GridSize.THUMBNAIL else GridSize.POSTER),
            modifier = Modifier.padding(itemsPadding),
        ) { item ->
            ItemCard(
                item = item,
                direction = Direction.VERTICAL,
                onClick = { onItemClick(item) },
                fillWidth = true,
                thumbnail = thumbnail,
            )
        }
    }
}

@PreviewScreenSizes
@Composable
private fun PersonScreenLayoutPreview() {
    FindroidTheme {
        PersonScreenLayout(
            state = PersonState(person = dummyPersonDetail, starredInMovies = dummyMovies),
            onAction = {},
        )
    }
}
