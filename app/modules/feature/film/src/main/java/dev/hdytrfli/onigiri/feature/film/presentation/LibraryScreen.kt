package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.components.Direction
import dev.hdytrfli.onigiri.feature.film.presentation.components.EmptyStateOverlay
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCountBadge
import dev.hdytrfli.onigiri.feature.film.presentation.components.ListOptionsMenu
import dev.hdytrfli.onigiri.feature.film.presentation.components.PosterGridSkeleton
import dev.hdytrfli.onigiri.feature.film.presentation.components.SkeletonCrossfade
import dev.hdytrfli.onigiri.feature.film.presentation.components.SortByDialog
import dev.hdytrfli.onigiri.feature.film.presentation.components.section
import dev.hdytrfli.onigiri.feature.film.presentation.library.LibraryAction
import dev.hdytrfli.onigiri.feature.film.presentation.library.LibraryState
import dev.hdytrfli.onigiri.feature.film.presentation.library.LibraryViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.library.ListDisplayField
import dev.hdytrfli.onigiri.models.CollectionType
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.components.AppButtonEffect
import dev.hdytrfli.onigiri.ui.components.AppButtonSize
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.AppOptionRow
import dev.hdytrfli.onigiri.ui.components.AppPullToRefreshBox
import dev.hdytrfli.onigiri.ui.components.AppTextField
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.components.LocalRootPageContentInset
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.PageTopBar
import dev.hdytrfli.onigiri.ui.components.SheetGroup
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.preview.dummyMovies
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.plus
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding
import java.util.UUID

@Composable
fun LibraryScreen(
    libraryId: UUID?,
    libraryName: String?,
    libraryType: CollectionType,
    onItemClick: (item: FindroidItem) -> Unit,
    navigateBack: () -> Unit,
    genreIds: List<UUID> = emptyList(),
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(true) {
        viewModel.setup(parentId = libraryId, libraryType = libraryType, genreIds = genreIds)
        viewModel.loadItemsIfNeeded()
    }
    OfflineModeReload { viewModel.loadItems(force = true) }

    LibraryScreenLayout(
        libraryName = libraryName,
        state = state,
        onAction = { action ->
            when (action) {
                is LibraryAction.OnItemClick -> onItemClick(action.item)
                is LibraryAction.OnBackClick -> navigateBack()
                else -> Unit
            }
            viewModel.onAction(action)
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryScreenLayout(
    libraryName: String?,
    state: LibraryState,
    onAction: (LibraryAction) -> Unit,
) {
    var showSortByDialog by remember { mutableStateOf(false) }
    var showDisplayDialog by remember { mutableStateOf(false) }
    val pullToRefreshState = rememberPullToRefreshState()

    TopBarPageShell(
        topBar = {
            PageTopBar(
                title =
                    libraryName?.takeIf { it.isNotBlank() } ?: stringResource(CoreR.string.genres),
                onBack = { onAction(LibraryAction.OnBackClick) },
                trailingContent = {
                    LibraryActionButtons(
                        onSearch = { onAction(LibraryAction.ToggleSearch) },
                        onInfo = { showDisplayDialog = true },
                        onSort = { showSortByDialog = true },
                    )
                },
            )
        }
    ) {
        LibraryContent(
            state = state,
            onAction = onAction,
            showSortDialog = showSortByDialog,
            showDisplayDialog = showDisplayDialog,
            onShowSortDialogChange = { showSortByDialog = it },
            onShowDisplayDialogChange = { showDisplayDialog = it },
            pullToRefreshState = pullToRefreshState,
        )
    }
}

/** The grid, its search field and its dialogs, without a top bar or window insets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryContent(
    state: LibraryState,
    onAction: (LibraryAction) -> Unit,
    showSortDialog: Boolean,
    showDisplayDialog: Boolean,
    onShowSortDialogChange: (Boolean) -> Unit,
    onShowDisplayDialogChange: (Boolean) -> Unit,
    pullToRefreshState: PullToRefreshState = rememberPullToRefreshState(),
    modifier: Modifier = Modifier,
    sectionTitle: String? = null,
    showSearchField: Boolean = true,
) {
    val safePadding = rememberSafePadding()
    val searchFieldVisible = showSearchField && state.searchExpanded
    val contentPadding =
        PaddingValues(
            start = safePadding.start + MaterialTheme.spacings.gutter,
            top =
                (if (searchFieldVisible) 0.dp else LocalRootPageContentInset.current) +
                    if (sectionTitle != null) {
                        0.dp
                    } else {
                        MaterialTheme.spacings.default
                    },
            end = safePadding.end + MaterialTheme.spacings.gutter,
            bottom = safePadding.bottom + MaterialTheme.spacings.gutter,
        )

    val items = state.items
    // The badge on the section title shows the cached list's total.
    val itemCount = items.size.takeIf { it > 0 }

    // Do not refresh the paged list on resume: reloading it resets the scroll position. Only the
    // item whose detail page was opened can have changed, so the ViewModel re-fetches just that.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { onAction(LibraryAction.RefreshOpenedItem) }

    val focusRequester = remember { FocusRequester() }

    // Back closes the search instead of leaving the screen: the query is cleared on the way out so
    // reopening starts fresh.
    BackHandler(enabled = showSearchField && state.searchExpanded) {
        onAction(LibraryAction.SetSearchQuery(""))
        onAction(LibraryAction.ToggleSearch)
    }

    LaunchedEffect(state.searchExpanded) {
        if (showSearchField && state.searchExpanded) {
            focusRequester.requestFocus()
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = showSearchField && state.searchExpanded,
            enter =
                fadeIn(AppMotion.fadeIn) +
                    expandVertically(animationSpec = AppMotion.defaultSpatial()),
            exit =
                fadeOut(AppMotion.fadeOut) +
                    shrinkVertically(animationSpec = AppMotion.fastSpatial()),
        ) {
            AppTextField(
                value = state.searchQuery,
                onValueChange = { onAction(LibraryAction.SetSearchQuery(it)) },
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(
                            start = MaterialTheme.spacings.default,
                            top = LocalRootPageContentInset.current + MaterialTheme.spacings.small,
                            end = MaterialTheme.spacings.default,
                        )
                        .focusRequester(focusRequester),
                hint = stringResource(CoreR.string.search),
                shape = CircleShape,
                leadingContent = {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_search),
                        contentDescription = null,
                        modifier = Modifier.size(AppIconSize),
                    )
                },
                trailingContent = {
                    // Keep the clear button's footprint even while the field is empty, otherwise
                    // the text area jumps sideways as soon as the first character is typed.
                    Box(
                        modifier = Modifier.size(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.searchQuery.isNotEmpty(),
                            enter =
                                fadeIn(AppMotion.fastEffects()) +
                                    scaleIn(AppMotion.fastSpatial(), initialScale = 0.7f),
                            exit =
                                fadeOut(AppMotion.fastEffects()) +
                                    scaleOut(AppMotion.fastSpatial(), targetScale = 0.7f),
                        ) {
                            AppIconButton(
                                onClick = { onAction(LibraryAction.SetSearchQuery("")) },
                                size = AppButtonSize.Decorator,
                                variant = AppButtonVariant.Ghost,
                                effect = AppButtonEffect.None,
                                content = {
                                    Icon(
                                        painter = painterResource(CoreR.drawable.ic_x),
                                        contentDescription = null,
                                        modifier = Modifier.size(AppIconSize),
                                    )
                                },
                            )
                        }
                    }
                },
            )
        }
        AppPullToRefreshBox(
            isRefreshing = state.isLoading && items.isNotEmpty(),
            onRefresh = { onAction(LibraryAction.RefreshItems) },
            modifier = Modifier.fillMaxSize(),
            state = pullToRefreshState,
        ) {
            val error = state.error
            AnimatedContent(
                targetState = error != null && items.isEmpty(),
                transitionSpec = {
                    fadeIn(AppMotion.fadeIn) togetherWith fadeOut(AppMotion.fadeOut)
                },
                modifier = Modifier.fillMaxSize(),
                label = "library-state",
            ) { showError ->
                if (showError && error != null) {
                    FullPageError(
                        onRefresh = { onAction(LibraryAction.RefreshItems) },
                        isRefreshing = state.isLoading,
                        error = error,
                    )
                } else {
                    // Cached items stay on screen while refreshing; a first load without any
                    // shows a poster-grid silhouette instead of a blank grid.
                    SkeletonCrossfade(
                        contentReady = items.isNotEmpty() || !state.isLoading,
                        modifier = Modifier.fillMaxSize(),
                        placeholder = {
                            PosterGridSkeleton(
                                contentPadding = contentPadding,
                                sectionTitle = sectionTitle,
                                columns = gridColumns(GridSize.POSTER),
                                rows = 3,
                            )
                        },
                    ) {
                        EmptyStateOverlay(
                            visible = items.isEmpty(),
                            loading = state.isLoading,
                            context = stringResource(CoreR.string.empty_context_items),
                            onRefresh = { onAction(LibraryAction.RefreshItems) },
                            title = sectionTitle,
                            contentPadding = contentPadding,
                        ) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(gridColumns(GridSize.POSTER)),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = contentPadding,
                                horizontalArrangement = Arrangement.spacedBy(LocalGridGap.current),
                                verticalArrangement = Arrangement.spacedBy(LocalGridGap.current),
                            ) {
                                // The title is content, not a header: it scrolls away with the
                                // grid. The badge on its right shows the cached list's total.
                                if (items.isNotEmpty()) {
                                    section(
                                        title = sectionTitle,
                                        trailingContent =
                                            itemCount?.let { count ->
                                                {
                                                    ItemCountBadge(
                                                        count = count,
                                                        modifier = Modifier.padding(start = 8.dp),
                                                    )
                                                }
                                            },
                                    ) {
                                        itemsIndexed(
                                            items = items,
                                            key = { index, item -> "${item.id}-$index" },
                                        ) { _, item ->
                                            ItemCard(
                                                item = item,
                                                direction = Direction.VERTICAL,
                                                onClick = {
                                                    onAction(LibraryAction.OnItemClick(item))
                                                },
                                                modifier = Modifier.animateItem(),
                                                fillWidth = true,
                                                showYear =
                                                    ListDisplayField.Year in state.displayFields,
                                                showCommunityRating =
                                                    ListDisplayField.CommunityRating in
                                                        state.displayFields,
                                                showAgeRating =
                                                    ListDisplayField.AgeRating in
                                                        state.displayFields,
                                            )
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

    if (showSortDialog) {
        SortByDialog(
            currentSortBy = state.sortBy,
            currentSortOrder = state.sortOrder,
            onUpdate = { sortBy, sortOrder ->
                onAction(LibraryAction.ChangeSorting(sortBy, sortOrder))
            },
            onDismissRequest = { onShowSortDialogChange(false) },
        )
    }

    if (showDisplayDialog) {
        DisplayInfoDialog(
            fields = state.displayFields,
            onToggle = { onAction(LibraryAction.ToggleDisplayField(it)) },
            onDismiss = { onShowDisplayDialogChange(false) },
        )
    }
}

@Composable
private fun LibraryActionButtons(
    onSearch: () -> Unit,
    onInfo: () -> Unit,
    onSort: () -> Unit,
) {
    AppIconButton(
        onClick = onSearch,
        variant = AppButtonVariant.Secondary,
        content = {
            Icon(
                painter = painterResource(CoreR.drawable.ic_search),
                contentDescription = null,
                modifier = Modifier.size(AppIconSize),
            )
        },
    )
    ListOptionsMenu(
        onDisplayInfoClick = onInfo,
        onSortClick = onSort,
    )
}

@Composable
fun DisplayInfoDialog(
    fields: Set<ListDisplayField>,
    onToggle: (ListDisplayField) -> Unit,
    onDismiss: () -> Unit,
    availableFields: Set<ListDisplayField> = ListDisplayField.entries.toSet(),
) {
    BaseDialog(
        title = stringResource(CoreR.string.display_info),
        description = stringResource(CoreR.string.display_info_summary),
        onDismiss = onDismiss,
    ) {
        SheetGroup(label = stringResource(CoreR.string.display_fields_group)) {
            if (ListDisplayField.Year in availableFields) {
                AppOptionRow(
                    text = stringResource(CoreR.string.display_year),
                    onClick = { onToggle(ListDisplayField.Year) },
                    selected = ListDisplayField.Year in fields,
                    role = Role.Checkbox,
                )
            }
            if (ListDisplayField.CommunityRating in availableFields) {
                AppOptionRow(
                    text = stringResource(CoreR.string.display_rating),
                    onClick = { onToggle(ListDisplayField.CommunityRating) },
                    selected = ListDisplayField.CommunityRating in fields,
                    role = Role.Checkbox,
                )
            }
            if (ListDisplayField.AgeRating in availableFields) {
                AppOptionRow(
                    text = stringResource(CoreR.string.display_age_rating),
                    onClick = { onToggle(ListDisplayField.AgeRating) },
                    selected = ListDisplayField.AgeRating in fields,
                    role = Role.Checkbox,
                )
            }
        }
    }
}

@PreviewScreenSizes
@Composable
private fun LibraryScreenLayoutPreview() {
    FindroidTheme {
        LibraryScreenLayout(
            libraryName = "Movies",
            state = LibraryState(items = dummyMovies),
            onAction = {},
        )
    }
}
