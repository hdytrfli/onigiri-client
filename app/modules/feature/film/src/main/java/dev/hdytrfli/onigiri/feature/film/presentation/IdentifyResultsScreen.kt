package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.components.IdentifyResultsSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.OfflineNotice
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.IdentifyEvent
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.IdentifyState
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.IdentifyViewModel
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.components.LocalRootPageContentInset
import dev.hdytrfli.onigiri.ui.components.PageTopBar
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.LocalOfflineMode
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.pressScale
import dev.hdytrfli.onigiri.utils.ObserveAsEvents
import java.util.UUID
import org.jellyfin.sdk.model.api.RemoteSearchResult

/** The Identify results: a poster grid (movie-list style); tapping a poster applies it. */
@Composable
fun IdentifyResultsScreen(
    itemId: UUID,
    query: String,
    year: String,
    imdbId: String,
    tmdbId: String,
    tvdbId: String,
    musicBrainzId: String = "",
    discogsId: String = "",
    series: Boolean = false,
    musicKind: String? = null,
    navigateBack: () -> Unit,
    onApplied: () -> Unit,
    viewModel: IdentifyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val trimmedQuery = remember(query) { query.trim() }
    val parsedYear = remember(year) { year.trim().toIntOrNull() }
    val providerIds =
        remember(musicKind, musicBrainzId, discogsId, imdbId, tmdbId, tvdbId) {
            buildMap {
                if (musicKind != null) {
                    musicBrainzId
                        .trim()
                        .takeIf { it.isNotEmpty() }
                        ?.let {
                            put(
                                if (musicKind == "artist") "MusicBrainzArtist"
                                else "MusicBrainzAlbum",
                                it,
                            )
                        }
                    discogsId.trim().takeIf { it.isNotEmpty() }?.let { put("Discogs", it) }
                } else {
                    imdbId.trim().takeIf { it.isNotEmpty() }?.let { put("Imdb", it) }
                    tmdbId.trim().takeIf { it.isNotEmpty() }?.let { put("Tmdb", it) }
                    tvdbId.trim().takeIf { it.isNotEmpty() }?.let { put("Tvdb", it) }
                }
            }
        }
    val search: () -> Unit = {
        viewModel.search(
            itemId = itemId,
            query = trimmedQuery,
            year = parsedYear,
            providerIds = providerIds,
            series = series,
            musicKind = musicKind,
        )
    }

    LaunchedEffect(itemId) { search() }

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is IdentifyEvent.Applied -> onApplied()
        }
    }

    IdentifyResultsLayout(
        state = state,
        onApply = { result -> viewModel.apply(itemId, result) },
        onInfo = viewModel::showInfo,
        onCloseInfo = viewModel::closeInfo,
        onRefresh = search,
        navigateBack = navigateBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IdentifyResultsLayout(
    state: IdentifyState,
    onApply: (RemoteSearchResult) -> Unit,
    onInfo: (RemoteSearchResult) -> Unit,
    onCloseInfo: () -> Unit,
    onRefresh: () -> Unit,
    navigateBack: () -> Unit,
) {
    // The ViewModel clears its results when a search starts, so keep the last results locally:
    // a pull-to-refresh keeps them on screen (with the shared indicator) until the new ones arrive.
    var lastResults by remember { mutableStateOf(emptyList<RemoteSearchResult>()) }
    LaunchedEffect(state.results) { if (state.results.isNotEmpty()) lastResults = state.results }
    TopBarPageShell(
        topBar = {
            PageTopBar(
                title = stringResource(CoreR.string.identify),
                onBack = navigateBack,
            )
        }
    ) {
        if (LocalOfflineMode.current) {
            OfflineNotice(modifier = Modifier.padding(top = LocalRootPageContentInset.current))
            return@TopBarPageShell
        }
        val initialLoading = state.isSearching && lastResults.isEmpty()
        val uiState =
            when {
                initialLoading -> IdentifyUiState.Loading
                state.error != null -> IdentifyUiState.Error
                state.isSearching -> IdentifyUiState.Results
                state.results.isEmpty() -> IdentifyUiState.Empty
                else -> IdentifyUiState.Results
            }
        val results = if (state.isSearching) lastResults else state.results
        AppPullToRefreshBox(
            isRefreshing = state.isSearching && lastResults.isNotEmpty(),
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            AnimatedContent(
                targetState = uiState,
                transitionSpec = {
                    fadeIn(AppMotion.fadeIn) togetherWith fadeOut(AppMotion.fadeOut)
                },
                modifier = Modifier.fillMaxSize(),
                label = "identify-state",
            ) { target ->
                when (target) {
                    IdentifyUiState.Loading -> IdentifyResultsSkeleton()
                    IdentifyUiState.Error ->
                        CenteredIdentifyMessage(
                            text = stringResource(CoreR.string.identify_error),
                            color = MaterialTheme.colorScheme.error,
                        )
                    IdentifyUiState.Empty ->
                        CenteredIdentifyMessage(
                            text = stringResource(CoreR.string.identify_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    IdentifyUiState.Results ->
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns(GridSize.POSTER)),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding =
                                PaddingValues(
                                    start = MaterialTheme.spacings.gutter,
                                    top =
                                        LocalRootPageContentInset.current +
                                            MaterialTheme.spacings.gutter,
                                    end = MaterialTheme.spacings.gutter,
                                    bottom = MaterialTheme.spacings.gutter,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(LocalGridGap.current),
                            verticalArrangement = Arrangement.spacedBy(LocalGridGap.current),
                        ) {
                            items(items = results) { result ->
                                IdentifyResultCard(
                                    result = result,
                                    onClick = { onApply(result) },
                                    onInfo = { onInfo(result) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                }
            }
        }
    }

    state.info?.let { info -> IdentifyInfoDialog(info = info, onDismiss = onCloseInfo) }
}

/** A centred error/empty message that stays pullable so the user can retry the search. */
@Composable
private fun CenteredIdentifyMessage(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = MaterialTheme.spacings.gutter),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { Text(text = text, color = color, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun IdentifyResultCard(
    result: RemoteSearchResult,
    onClick: () -> Unit,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .pressScale(interactionSource, pressedScale = 0.97f)
                .clip(MaterialTheme.shapes.small)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
    ) {
        AsyncImage(
            model = result.imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(MaterialTheme.shapes.small),
        )
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.name.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = result.productionYear?.toString().orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AppIconButton(
                onClick = onInfo,
                variant = AppButtonVariant.Ghost,
                content = {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_info),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(AppIconSize),
                    )
                },
            )
        }
    }
}

@Composable
private fun IdentifyInfoDialog(info: RemoteSearchResult, onDismiss: () -> Unit) {
    BaseDialog(
        title = info.name.orEmpty(),
        onDismiss = onDismiss,
        positiveButton = {
            AppButton(onClick = onDismiss) { Text(stringResource(CoreR.string.close)) }
        },
    ) { contentPadding ->
        Column(
            modifier =
                Modifier.heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        ) {
            info.productionYear?.let {
                InfoRow(stringResource(CoreR.string.identify_year), it.toString())
            }
            info.searchProviderName?.let {
                InfoRow(stringResource(CoreR.string.identify_source), it)
            }
            info.providerIds
                ?.takeIf { it.isNotEmpty() }
                ?.let { ids ->
                    InfoRow(
                        stringResource(CoreR.string.identify_providers),
                        ids.entries.joinToString(", ") { "${it.key}: ${it.value}" },
                    )
                }
            info.overview
                ?.takeIf { it.isNotBlank() }
                ?.let { InfoRow(stringResource(CoreR.string.identify_overview), it) }
        }
    }
}

private enum class IdentifyUiState {
    Loading,
    Error,
    Empty,
    Results,
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}
