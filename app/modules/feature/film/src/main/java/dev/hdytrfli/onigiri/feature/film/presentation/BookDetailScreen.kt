package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R
import dev.hdytrfli.onigiri.feature.film.presentation.book.BookDetailViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.components.ActorsRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailAction
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionsMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailInfoCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.DownloadButton
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoListRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeaderContent
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.MediaDetailDialog
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonCrossfade
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonKind
import dev.hdytrfli.onigiri.feature.film.presentation.components.toMediaDetailInfo
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderAction
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderEvent
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderViewModel
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.ui.components.AppButtonGroup
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding
import dev.hdytrfli.onigiri.utils.ObserveAsEvents
import java.util.UUID
import org.jellyfin.sdk.model.api.PersonKind

/** A book's detail page, built from the same components as the movie detail page. */
@Composable
fun BookDetailScreen(
    bookId: UUID,
    navigateBack: () -> Unit,
    onRead: (FindroidBook, Boolean) -> Unit,
    onOpenPlayer: () -> Unit = {},
    navigateToDownloads: () -> Unit,
    onAuthorClick: (UUID) -> Unit = {},
    viewModel: BookDetailViewModel = hiltViewModel(),
    downloaderViewModel: DownloaderViewModel = hiltViewModel(),
) {
    remember(bookId) { viewModel.seed(bookId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val downloaderState by downloaderViewModel.state.collectAsStateWithLifecycle()
    var showMediaDetails by remember { mutableStateOf(false) }

    val pullToRefreshState = rememberPullToRefreshState()

    LifecycleResumeEffect(bookId) {
        viewModel.load(bookId)
        onPauseOrDispose {}
    }
    OfflineModeReload { viewModel.load(bookId) }
    LaunchedEffect(state.item) { state.item?.let { item -> downloaderViewModel.update(item) } }
    ObserveAsEvents(downloaderViewModel.events) { event ->
        when (event) {
            is DownloaderEvent.Successful,
            is DownloaderEvent.Deleted -> viewModel.load(bookId)
        }
    }

    TopBarPageShell(
        topBar = {
            val item = state.item
            if (item != null) {
                ItemTopBar(
                    hasBackButton = true,
                    onBackClick = navigateBack,
                    trailingContent = {
                        AppButtonGroup {
                            DetailActionsMenu(
                                itemId = item.id,
                                actions = setOf(DetailAction.MEDIA_DETAILS),
                                onMediaDetailsClick = { showMediaDetails = true },
                                onDeleted = navigateBack,
                            )
                        }
                    },
                )
            }
        }
    ) {
        AppPullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.load(bookId, fromPull = true) },
            state = pullToRefreshState,
            translateContent = false,
        ) {
            SkeletonCrossfade(
                contentReady = state.item != null,
                placeholder = {
                    val error = state.error
                    if (error != null) {
                        FullPageError(
                            onRefresh = { viewModel.load(bookId) },
                            isRefreshing = false,
                            error = error,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        DetailSkeleton(SkeletonKind.BOOK)
                    }
                },
            ) {
                state.item?.let { item ->
                    val progress = state.readingProgress
                    val readable = item.isReadable
                    val audiobook = item.isAudiobook
                    val readLabel =
                        when {
                            audiobook -> stringResource(CoreR.string.listen)
                            !readable -> stringResource(R.string.book_unsupported)
                            item.played -> stringResource(CoreR.string.read)
                            state.pagesLeft > 0 -> "${state.pagesLeft} pages left"
                            else -> stringResource(CoreR.string.read)
                        }
                    val safePadding = rememberSafePadding()
                    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
                    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
                    val scrollState = rememberScrollState()

                    key(item.id) {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(scrollState)) {
                            ItemHeader(item = item, scrollState = scrollState) {
                                ItemHeaderContent(
                                    item = item,
                                    paddingStart = paddingStart,
                                    paddingEnd = paddingEnd,
                                    labels =
                                        listOfNotNull(
                                            if (item.isAudiobook) {
                                                stringResource(CoreR.string.audiobooks_label)
                                            } else {
                                                null
                                            },
                                            *item.genres.take(3).toTypedArray(),
                                        ),
                                    onPlayClick = { startFromBeginning ->
                                        when {
                                            audiobook -> {
                                                viewModel.playAudiobook(item)
                                                onOpenPlayer()
                                            }
                                            readable -> onRead(item, startFromBeginning)
                                        }
                                    },
                                    onMarkAsPlayedClick = {
                                        viewModel.setPlayed(item.id, !item.played)
                                    },
                                    onMarkAsFavoriteClick = {
                                        viewModel.setFavorite(item.id, !item.favorite)
                                    },
                                    playLabel = readLabel,
                                    playIconRes =
                                        if (audiobook) {
                                            CoreR.drawable.ic_play
                                        } else {
                                            CoreR.drawable.ic_book_open
                                        },
                                    canPlay = readable || audiobook,
                                    downloadButton = {
                                        DownloadButton(
                                            item = item,
                                            downloaderState = downloaderState,
                                            onDownloadClick = { storageIndex ->
                                                downloaderViewModel.onAction(
                                                    DownloaderAction.Download(item, storageIndex)
                                                )
                                            },
                                            onCancelDownloadClick = {
                                                downloaderViewModel.onAction(
                                                    DownloaderAction.CancelDownload(item)
                                                )
                                            },
                                            onDeleteDownloadClick = {
                                                downloaderViewModel.onAction(
                                                    DownloaderAction.DeleteDownload(item)
                                                )
                                            },
                                            downloadAvailable = true,
                                        )
                                    },
                                )
                            }
                            if (!state.detailsLoaded && state.error == null) {
                                DetailSkeleton(
                                    kind = SkeletonKind.BOOK,
                                    includeHeader = false,
                                    scrollable = false,
                                )
                            } else {
                                Column(
                                    modifier =
                                        Modifier.padding(start = paddingStart, end = paddingEnd)
                                ) {
                                    Column(modifier = Modifier.appearOnLoad(index = 0)) {
                                        Spacer(Modifier.height(MaterialTheme.spacings.small))
                                        Text(
                                            text = stringResource(CoreR.string.overview_label),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        Spacer(Modifier.height(MaterialTheme.spacings.small))
                                        Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                        OverviewText(text = item.overview, maxCollapsedLines = 4)
                                    }
                                    Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                    DetailInfoCard(
                                        rows =
                                            buildList {
                                                (item.productionYear
                                                        ?: item.premiereDate?.year)
                                                    ?.let { year ->
                                                        add(
                                                            InfoListRow(
                                                                label =
                                                                    stringResource(
                                                                        R.string
                                                                            .book_info_year
                                                                    ),
                                                                value = year.toString(),
                                                            )
                                                        )
                                                    }
                                                val authors =
                                                    item.people
                                                        .filter {
                                                            it.type == PersonKind.AUTHOR
                                                        }
                                                        .ifEmpty { item.people }
                                                        .map { it.name.trim() }
                                                        .filter { it.isNotEmpty() }
                                                        .distinct()
                                                if (authors.isNotEmpty()) {
                                                    add(
                                                        InfoListRow(
                                                            label =
                                                                stringResource(
                                                                    R.string.book_info_author
                                                                ),
                                                            value = authors.first(),
                                                            values = authors.drop(1),
                                                        )
                                                    )
                                                }
                                                val publishers =
                                                    item.studios
                                                        .map { it.trim() }
                                                        .filter { it.isNotEmpty() }
                                                        .distinct()
                                                if (publishers.isNotEmpty()) {
                                                    add(
                                                        InfoListRow(
                                                            label =
                                                                stringResource(
                                                                    R.string
                                                                        .book_info_publisher
                                                                ),
                                                            value = publishers.first(),
                                                            values = publishers.drop(1),
                                                        )
                                                    )
                                                }
                                            },
                                        onViewMediaDetails = { showMediaDetails = true },
                                        modifier = Modifier.appearOnLoad(index = 1),
                                    )
                                    if (item.people.isNotEmpty()) {
                                        Spacer(Modifier.height(MaterialTheme.spacings.medium))
                                    }
                                }
                                if (item.people.isNotEmpty()) {
                                    ActorsRow(
                                        actors = item.people,
                                        onActorClick = onAuthorClick,
                                        contentPadding =
                                            androidx.compose.foundation.layout.PaddingValues(
                                                start = paddingStart,
                                                end = paddingEnd,
                                            ),
                                        titleRes = CoreR.string.authors,
                                        modifier = Modifier.appearOnLoad(index = 2),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMediaDetails) {
        state.item?.let { book ->
            MediaDetailDialog(
                info = book.toMediaDetailInfo(),
                onDismiss = { showMediaDetails = false },
            )
        }
    }
}
