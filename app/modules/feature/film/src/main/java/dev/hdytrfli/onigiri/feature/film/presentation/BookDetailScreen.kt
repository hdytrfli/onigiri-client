package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R
import dev.hdytrfli.onigiri.feature.film.presentation.book.BookDetailViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.components.ActorsRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailActionBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailBadgeRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.DetailSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.DownloadButton
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.InfoRows
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemHeader
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTitle
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemTopBar
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonKind
import dev.hdytrfli.onigiri.feature.film.presentation.components.headerContentModifier
import dev.hdytrfli.onigiri.feature.film.presentation.components.headerHorizontalAlignment
import dev.hdytrfli.onigiri.feature.film.presentation.components.rememberMediaDeleteController
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderAction
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderEvent
import dev.hdytrfli.onigiri.feature.film.presentation.downloader.DownloaderViewModel
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.ui.components.AppButtonGroup
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppDropdownMenu
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.MenuActionItem
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.theme.spacings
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
    val deleteController = rememberMediaDeleteController()
    var deleteMenuOpen by remember { mutableStateOf(false) }

    LifecycleResumeEffect(bookId) {
        viewModel.load(bookId, force = true)
        onPauseOrDispose {}
    }
    OfflineModeReload { viewModel.load(bookId, force = true) }
    LaunchedEffect(state.item) { state.item?.let { item -> downloaderViewModel.update(item) } }
    ObserveAsEvents(downloaderViewModel.events) { event ->
        when (event) {
            is DownloaderEvent.Successful,
            is DownloaderEvent.Deleted -> viewModel.load(bookId, force = true)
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
                                onNavigateToDownloads = navigateToDownloads,
                                downloadAvailable = true,
                            )
                            if (deleteController.canDelete) {
                                Box {
                                    AppIconButton(
                                        onClick = { deleteMenuOpen = true },
                                        variant = AppButtonVariant.Secondary,
                                        content = {
                                            Icon(
                                                painter =
                                                    painterResource(CoreR.drawable.ic_ellipsis),
                                                contentDescription =
                                                    stringResource(CoreR.string.more_options),
                                            )
                                        },
                                    )
                                    AppDropdownMenu(
                                        expanded = deleteMenuOpen,
                                        onDismissRequest = { deleteMenuOpen = false },
                                    ) {
                                        MenuActionItem(
                                            icon = CoreR.drawable.ic_lucide_trash,
                                            label =
                                                stringResource(
                                                    dev.hdytrfli.onigiri.feature.film.R.string
                                                        .delete_media_action
                                                ),
                                            onClick = {
                                                deleteMenuOpen = false
                                                deleteController.request(item.id, item.name) {
                                                    navigateBack()
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    },
                )
            }
        }
    ) {
        when {
            state.error != null ->
                FullPageError(
                    onRefresh = { viewModel.load(bookId) },
                    isRefreshing = false,
                    error = state.error,
                    modifier = Modifier.fillMaxSize(),
                )
            state.isLoading || state.item == null -> DetailSkeleton(SkeletonKind.BOOK)
            else -> {
                val item = state.item!!
                val progress = state.readingProgress
                val readable = item.isReadable
                val audiobook = item.isAudiobook
                val readLabel =
                    when {
                        audiobook -> stringResource(CoreR.string.play)
                        !readable -> stringResource(R.string.book_unsupported)
                        item.played -> "Read"
                        state.pagesLeft > 0 -> "${state.pagesLeft} pages left"
                        else -> "Read"
                    }
                val safePadding = rememberSafePadding()
                val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
                val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
                val scrollState = rememberScrollState()

                Column(modifier = Modifier.fillMaxWidth().verticalScroll(scrollState)) {
                    ItemHeader(item = item, scrollState = scrollState) {
                        Column(
                            modifier = headerContentModifier(paddingStart, paddingEnd),
                            horizontalAlignment = headerHorizontalAlignment(),
                        ) {
                            ItemTitle(
                                title = item.name,
                                logoUri = item.images.logo,
                                maxLines = 2,
                            )
                            (item.productionYear ?: item.premiereDate?.year)?.let { year ->
                                Spacer(Modifier.height(MaterialTheme.spacings.small))
                                Text(
                                    text = year.toString(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color =
                                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                                )
                            }
                            Spacer(Modifier.height(MaterialTheme.spacings.small))
                            DetailBadgeRow(
                                labels =
                                    listOfNotNull(
                                        if (item.isAudiobook) {
                                            stringResource(CoreR.string.audiobooks_label)
                                        } else {
                                            null
                                        },
                                        *item.genres.take(3).toTypedArray(),
                                    )
                            )
                            Spacer(Modifier.height(MaterialTheme.spacings.default))
                            DetailActionBar(
                                item = item,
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
                            )
                        }
                    }
                    Column(modifier = Modifier.padding(start = paddingStart, end = paddingEnd)) {
                        Spacer(Modifier.height(MaterialTheme.spacings.small))
                        Text(
                            text = stringResource(CoreR.string.overview_label),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(MaterialTheme.spacings.small))
                        Spacer(Modifier.height(MaterialTheme.spacings.medium))
                        OverviewText(text = item.overview, maxCollapsedLines = 4)
                        Spacer(Modifier.height(MaterialTheme.spacings.medium))
                        InfoRows(
                            rows =
                                listOf(
                                    stringResource(R.string.book_info_year) to
                                        (item.productionYear ?: item.premiereDate?.year)
                                            ?.toString()
                                            .orEmpty(),
                                    stringResource(R.string.book_info_author) to
                                        item.people
                                            .filter { it.type == PersonKind.AUTHOR }
                                            .ifEmpty { item.people }
                                            .joinToString(", ") { it.name },
                                    stringResource(R.string.book_info_publisher) to
                                        item.studios.joinToString(", "),
                                )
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
                        )
                    }
                }
            }
        }
    }
}
