package dev.hdytrfli.onigiri.feature.film.presentation.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.HomeSearchSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.LocalItemActionsByIdRequest
import dev.hdytrfli.onigiri.feature.film.presentation.components.MusicTrackRow
import dev.hdytrfli.onigiri.feature.film.presentation.components.Section
import dev.hdytrfli.onigiri.feature.film.presentation.music.MusicCard
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.pressScale
import org.jellyfin.sdk.model.api.BaseItemKind

@Composable
fun HomeSearchContent(
    state: HomeSearchState,
    contentPadding: PaddingValues,
    onResultClick: (HomeSearchResult) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Keep the results for the same query while it reloads (pull-to-refresh), so the list stays on
    // screen and the shared pull indicator can show. A new query still gets the skeleton.
    val lastResults = remember { mutableStateOf<SearchResultSnapshot?>(null) }
    SideEffect {
        if (state.groups.isNotEmpty()) {
            lastResults.value = SearchResultSnapshot(state.query, state.groups)
        }
    }
    val retainedGroups =
        lastResults.value
            ?.takeIf { state.loading && state.groups.isEmpty() && it.query == state.query }
            ?.groups
            .orEmpty()
    val groups = state.groups.ifEmpty { retainedGroups }
    val hasResults = groups.isNotEmpty()
    val uiState =
        when {
            state.query.isBlank() && !state.loading -> HomeSearchUiState.Prompt
            state.loading && !hasResults -> HomeSearchUiState.Loading
            state.error != null && !hasResults -> HomeSearchUiState.Error
            !hasResults -> HomeSearchUiState.Empty
            else -> HomeSearchUiState.Results
        }
    AnimatedContent(
        targetState = uiState,
        transitionSpec = { fadeIn(AppMotion.fadeIn) togetherWith fadeOut(AppMotion.fadeOut) },
        modifier = modifier.fillMaxSize(),
        label = "home-search-state",
    ) { target ->
        when (target) {
            HomeSearchUiState.Prompt ->
                SearchMessage(
                    message = stringResource(FilmR.string.search_home_prompt),
                    modifier = Modifier.padding(contentPadding),
                )
            HomeSearchUiState.Loading ->
                HomeSearchSkeleton(
                    contentPadding = contentPadding,
                    modifier = Modifier.fillMaxSize(),
                )
            HomeSearchUiState.Error ->
                FullPageError(
                    onRefresh = onRetry,
                    isRefreshing = state.loading,
                    error = state.error,
                    modifier = Modifier.padding(contentPadding),
                )
            HomeSearchUiState.Empty ->
                SearchMessage(
                    message = stringResource(FilmR.string.search_home_empty, state.query),
                    modifier = Modifier.padding(contentPadding),
                )
            HomeSearchUiState.Results ->
                AppPullToRefreshBox(
                    isRefreshing = state.loading && hasResults,
                    onRefresh = onRetry,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = contentPadding,
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
                    ) {
                        itemsIndexed(
                            items = groups,
                            key = { index, group -> "${group.type}-$index" },
                        ) { _, group ->
                            SearchGroup(
                                group = group,
                                onResultClick = onResultClick,
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
        }
    }
}

private data class SearchResultSnapshot(
    val query: String,
    val groups: List<HomeSearchGroup>,
)

@Composable
private fun SearchGroup(
    group: HomeSearchGroup,
    onResultClick: (HomeSearchResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val columns = gridColumns(group.type.gridSize()).coerceAtLeast(1)
        val gap = LocalGridGap.current
        val gutter = MaterialTheme.spacings.gutter
        val availableWidth =
            (maxWidth - gutter * 2f - gap * (columns - 1).toFloat()).coerceAtLeast(0.dp)
        val itemWidth =
            (availableWidth / columns.toFloat()).coerceAtLeast(
                if (group.type == HomeSearchGroupType.PEOPLE) 72.dp else 96.dp
            )

        Section(
            title = group.type.title(),
            titleModifier = Modifier.padding(horizontal = gutter),
        ) {
            if (group.type == HomeSearchGroupType.SONGS) {
                Column(modifier = Modifier.padding(horizontal = gutter)) {
                    group.results.forEachIndexed { index, result ->
                        MusicTrackRow(
                            title = result.name,
                            subtitle = result.subtitle.orEmpty(),
                            imageUri = result.image,
                            isCurrent = false,
                            actions = emptyList(),
                            songId = result.id,
                            onClick = { onResultClick(result) },
                            modifier = Modifier.appearOnLoad(index.coerceIn(0, 6)),
                        )
                    }
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = gutter),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    itemsIndexed(
                        items = group.results,
                        key = { index, result -> "${result.kind}-${result.id}-$index" },
                    ) { _, result ->
                        SearchResultCard(
                            result = result,
                            width = itemWidth,
                            onClick = onResultClick,
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    result: HomeSearchResult,
    width: Dp,
    onClick: (HomeSearchResult) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val requestActions = LocalItemActionsByIdRequest.current
    if (result.kind == BaseItemKind.MUSIC_ALBUM || result.kind == BaseItemKind.MUSIC_ARTIST) {
        MusicCard(
            title = result.name,
            subtitle = result.subtitle,
            image = result.image,
            circular = result.kind == BaseItemKind.MUSIC_ARTIST,
            modifier = modifier.width(width),
            placeholderIcon = result.kind.placeholderIcon(),
            itemId = result.id,
            onClick = if (result.kind.isNavigable()) ({ onClick(result) }) else null,
        )
        return
    }

    val circular = result.isPerson || result.kind == BaseItemKind.MUSIC_ARTIST
    val navigable = result.kind.isNavigable()
    val canRequestActions = result.kind != null && result.kind != BaseItemKind.PERSON
    val aspectRatio = result.aspectRatio()

    Column(
        modifier =
            modifier
                .width(width)
                .pressScale(
                    interactionSource,
                    enabled = navigable || canRequestActions,
                    pressedScale = 0.97f,
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = navigable || canRequestActions,
                    onClick = { if (navigable) onClick(result) },
                    onLongClick =
                        if (canRequestActions) {
                            { requestActions(result.id, result.kind) }
                        } else {
                            null
                        },
                ),
        horizontalAlignment = if (circular) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        val shape = if (circular) CircleShape else MaterialTheme.shapes.small
        Surface(
            modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio).clip(shape),
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            if (result.image != null) {
                AsyncImage(
                    model = result.image,
                    contentDescription = result.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(result.kind.placeholderIcon()),
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            text = result.name,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (circular) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacings.small),
        )
        result.subtitle?.let { subtitle ->
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (circular) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SearchMessage(message: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = MaterialTheme.spacings.gutter),
        )
    }
}

private enum class HomeSearchUiState {
    Prompt,
    Loading,
    Error,
    Empty,
    Results,
}

@Composable
private fun HomeSearchGroupType.title(): String =
    when (this) {
        HomeSearchGroupType.PEOPLE -> stringResource(FilmR.string.search_group_people)
        HomeSearchGroupType.MOVIES -> stringResource(CoreR.string.movies_label)
        HomeSearchGroupType.SHOWS -> stringResource(CoreR.string.shows_label)
        HomeSearchGroupType.EPISODES -> stringResource(FilmR.string.search_group_episodes)
        HomeSearchGroupType.BOOKS -> stringResource(CoreR.string.books_label)
        HomeSearchGroupType.AUDIOBOOKS -> stringResource(CoreR.string.audiobooks_label)
        HomeSearchGroupType.SONGS -> stringResource(FilmR.string.search_group_songs)
        HomeSearchGroupType.ALBUMS -> stringResource(FilmR.string.search_group_albums)
        HomeSearchGroupType.ARTISTS -> stringResource(FilmR.string.search_group_artists)
        HomeSearchGroupType.COLLECTIONS -> stringResource(CoreR.string.collections_label)
    }

private fun HomeSearchGroupType.gridSize(): GridSize =
    when (this) {
        HomeSearchGroupType.EPISODES -> GridSize.THUMBNAIL
        HomeSearchGroupType.PEOPLE -> GridSize.AVATAR
        else -> GridSize.POSTER
    }

private fun HomeSearchResult.aspectRatio(): Float =
    when (kind) {
        BaseItemKind.EPISODE,
        BaseItemKind.VIDEO,
        BaseItemKind.MUSIC_VIDEO,
        BaseItemKind.TRAILER -> 16f / 9f
        BaseItemKind.AUDIO,
        BaseItemKind.AUDIO_BOOK,
        BaseItemKind.MUSIC_ALBUM,
        BaseItemKind.MUSIC_ARTIST,
        BaseItemKind.PLAYLIST,
        BaseItemKind.PERSON -> 1f
        else -> 2f / 3f
    }

private fun BaseItemKind?.isNavigable(): Boolean =
    when (this) {
        BaseItemKind.PERSON,
        BaseItemKind.MOVIE,
        BaseItemKind.SERIES,
        BaseItemKind.EPISODE,
        BaseItemKind.SEASON,
        BaseItemKind.BOOK,
        BaseItemKind.AUDIO_BOOK,
        BaseItemKind.BOX_SET,
        BaseItemKind.MUSIC_ARTIST,
        BaseItemKind.MUSIC_ALBUM -> true
        else -> false
    }

private fun BaseItemKind?.placeholderIcon(): Int =
    when (this) {
        BaseItemKind.PERSON -> CoreR.drawable.ic_user
        BaseItemKind.AUDIO,
        BaseItemKind.MUSIC_ALBUM,
        BaseItemKind.MUSIC_ARTIST,
        BaseItemKind.PLAYLIST -> CoreR.drawable.ic_music
        BaseItemKind.BOOK,
        BaseItemKind.AUDIO_BOOK -> CoreR.drawable.ic_book_open
        BaseItemKind.SERIES,
        BaseItemKind.SEASON,
        BaseItemKind.EPISODE -> CoreR.drawable.ic_tv
        BaseItemKind.MOVIE -> CoreR.drawable.ic_clapperboard
        else -> CoreR.drawable.ic_search
    }
