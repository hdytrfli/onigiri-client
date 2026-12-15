package dev.hdytrfli.onigiri.feature.film.presentation

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.components.EditImageSearchSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.OfflineNotice
import dev.hdytrfli.onigiri.feature.film.presentation.editimages.EditImageSearchEvent
import dev.hdytrfli.onigiri.feature.film.presentation.editimages.EditImageSearchState
import dev.hdytrfli.onigiri.feature.film.presentation.editimages.EditImageSearchViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.editimages.imageTypeAspectRatio
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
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
import org.jellyfin.sdk.model.api.ImageType
import org.jellyfin.sdk.model.api.RemoteImageInfo

/**
 * The remote-image results for one image type: a full-width adaptive grid (movie-list style).
 * Tapping an image applies it (the server downloads it) and returns to the Edit images page.
 */
@Composable
fun EditImageSearchScreen(
    itemId: UUID,
    type: ImageType,
    isEpisode: Boolean,
    music: Boolean = false,
    navigateBack: () -> Unit,
    viewModel: EditImageSearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(itemId, type) { viewModel.search(itemId, type) }

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is EditImageSearchEvent.Applied -> navigateBack()
        }
    }

    EditImageSearchLayout(
        type = type,
        isEpisode = isEpisode,
        music = music,
        state = state,
        onApply = { result -> viewModel.apply(itemId, type, result) },
        onRefresh = { viewModel.search(itemId, type) },
        navigateBack = navigateBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditImageSearchLayout(
    type: ImageType,
    isEpisode: Boolean,
    music: Boolean,
    state: EditImageSearchState,
    onApply: (RemoteImageInfo) -> Unit,
    onRefresh: () -> Unit,
    navigateBack: () -> Unit,
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // A poster-shaped result and a wide (16:9) result are different tile shapes, so they use the
    // matching grid size.
    val gridSize =
        if (isPosterShapedSearchResult(type, isEpisode, music)) GridSize.POSTER
        else GridSize.THUMBNAIL
    // The ViewModel clears its results when a search starts, so keep the last results locally:
    // a pull-to-refresh keeps them on screen (with the shared indicator) until the new ones arrive.
    var lastResults by remember { mutableStateOf(emptyList<RemoteImageInfo>()) }
    LaunchedEffect(state.results) { if (state.results.isNotEmpty()) lastResults = state.results }
    TopBarPageShell(
        topBar = {
            PageTopBar(
                title = stringResource(CoreR.string.search_images),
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
                initialLoading -> ImageSearchUiState.Loading
                state.error != null -> ImageSearchUiState.Error
                state.isSearching -> ImageSearchUiState.Results
                state.results.isEmpty() -> ImageSearchUiState.Empty
                else -> ImageSearchUiState.Results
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
                label = "image-search-state",
            ) { target ->
                when (target) {
                    ImageSearchUiState.Loading ->
                        EditImageSearchSkeleton(
                            columns = gridColumns(gridSize),
                            tileAspectRatio = searchImageAspectRatio(type, isEpisode, music),
                            bannerLandscape = type == ImageType.BANNER && isLandscape,
                        )
                    ImageSearchUiState.Error ->
                        CenteredSearchMessage(
                            text = stringResource(CoreR.string.identify_error),
                            color = MaterialTheme.colorScheme.error,
                        )
                    ImageSearchUiState.Empty ->
                        CenteredSearchMessage(
                            text = stringResource(CoreR.string.identify_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    ImageSearchUiState.Results ->
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns(gridSize)),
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
                            items(
                                items = results,
                                // A banner is wide, so give it two columns in landscape (one
                                // in portrait) rather than changing its aspect ratio.
                                span = { _ ->
                                    GridItemSpan(
                                        if (type == ImageType.BANNER && isLandscape) 2 else 1
                                    )
                                },
                            ) { result ->
                                RemoteImageTile(
                                    type = type,
                                    isEpisode = isEpisode,
                                    music = music,
                                    result = result,
                                    onClick = { onApply(result) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                }
            }
        }
    }
}

/** A centred error/empty message that stays pullable so the user can retry the search. */
@Composable
private fun CenteredSearchMessage(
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
private fun RemoteImageTile(
    type: ImageType,
    isEpisode: Boolean,
    music: Boolean,
    result: RemoteImageInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val enabled = result.url != null
    Column(modifier = modifier.fillMaxWidth()) {
        // The image is the card: rounded and tappable on its own. The text sits outside the clip,
        // so the radius cannot crop it.
        AsyncImage(
            model = result.thumbnailUrl ?: result.url,
            contentDescription = null,
            contentScale = searchImageContentScale(type),
            modifier =
                Modifier.fillMaxWidth()
                    .aspectRatio(remoteImageAspectRatio(type, result, isEpisode, music))
                    .pressScale(interactionSource, enabled = enabled, pressedScale = 0.97f)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        enabled = enabled,
                        onClick = onClick,
                    ),
        )
        Spacer(Modifier.height(MaterialTheme.spacings.small))
        Text(
            text = result.providerName.orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        remoteImageResolution(result)
            .takeIf { it.isNotEmpty() }
            ?.let { resolution ->
                Text(
                    text = resolution,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
    }
}

private enum class ImageSearchUiState {
    Loading,
    Error,
    Empty,
    Results,
}

private fun remoteImageResolution(image: RemoteImageInfo): String =
    if (image.width != null && image.height != null) "${image.width}×${image.height}" else ""

/**
 * The preview ratio for a result. A banner keeps its own ratio (derived from the result's real
 * dimensions); every other type uses the editor's shape. Box is shown like Primary (a poster),
 * since provider box images are usually posters.
 */
private fun remoteImageAspectRatio(
    type: ImageType,
    image: RemoteImageInfo,
    isEpisode: Boolean,
    music: Boolean,
): Float {
    if (type == ImageType.BANNER) {
        val width = image.width
        val height = image.height
        if (width != null && height != null && width > 0 && height > 0) {
            return width.toFloat() / height.toFloat()
        }
    }
    return searchImageAspectRatio(type, isEpisode, music)
}

private fun searchImageAspectRatio(type: ImageType, isEpisode: Boolean, music: Boolean): Float =
    if (type == ImageType.BOX) imageTypeAspectRatio(ImageType.PRIMARY)
    else imageTypeAspectRatio(type, isEpisode = isEpisode, isMusic = music)

/** Whether a result of [type] uses the poster shape rather than a wide (16:9) one. */
private fun isPosterShapedSearchResult(
    type: ImageType,
    isEpisode: Boolean,
    music: Boolean,
): Boolean =
    when (type) {
        ImageType.PRIMARY -> music || !isEpisode
        ImageType.BOX -> true
        else -> false
    }

/** Poster and square previews fill their container; wide previews are shown whole (no cropping). */
private fun searchImageContentScale(type: ImageType): ContentScale =
    when (type) {
        ImageType.PRIMARY,
        ImageType.BOX,
        ImageType.DISC -> ContentScale.Crop
        else -> ContentScale.Fit
    }
