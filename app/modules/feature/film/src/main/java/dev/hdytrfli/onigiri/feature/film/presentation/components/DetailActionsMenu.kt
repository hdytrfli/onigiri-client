package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.IdentifyViewModel
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.SubtitleSearchViewModel
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppDropdownMenu
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppLoadingIndicator
import dev.hdytrfli.onigiri.ui.components.MenuActionItem
import dev.hdytrfli.onigiri.ui.utils.LocalOfflineMode
import java.util.UUID

/** The item-kind dependent actions a detail page can offer in its overflow menu. */
enum class DetailAction {
    SUBTITLE_SEARCH,
    IDENTIFY,
    REFRESH_METADATA,
    MEDIA_DETAILS,
    EDIT_IMAGES,
}

/**
 * The detail pages' overflow menu: a single button listing the actions relevant to the item's kind
 * ([actions]), each shown only while it applies. Subtitle search and identify/edit images are
 * admin-only, gated on the policy loaded by the subtitle/identify view models.
 */
@Composable
fun DetailActionsMenu(
    itemId: UUID,
    actions: Set<DetailAction>,
    modifier: Modifier = Modifier,
    onSubtitleSearch: () -> Unit = {},
    onIdentify: () -> Unit = {},
    onIdentifyApplied: () -> Unit = {},
    onEditImages: () -> Unit = {},
    onDeleted: () -> Unit = {},
    /** When set, a local "Display info" entry is added to the same menu. */
    onDisplayInfoClick: (() -> Unit)? = null,
    /** When set, a "Media details" entry opens a dialog to show/hide the extra info. */
    mediaDetailsVisible: Boolean = false,
    onToggleMediaDetails: (() -> Unit)? = null,
    identifyViewModel: IdentifyViewModel = hiltViewModel(),
    subtitleViewModel: SubtitleSearchViewModel = hiltViewModel(),
) {
    val identifyState by identifyViewModel.state.collectAsStateWithLifecycle()
    val subtitleState by subtitleViewModel.state.collectAsStateWithLifecycle()
    val deleteController = rememberMediaDeleteController()

    var menuOpen by remember { mutableStateOf(false) }
    var refreshOpen by remember { mutableStateOf(false) }
    var mediaDetailsOpen by remember { mutableStateOf(false) }
    var wasApplying by remember { mutableStateOf(false) }

    LaunchedEffect(itemId, actions) {
        if (
            DetailAction.IDENTIFY in actions ||
                DetailAction.REFRESH_METADATA in actions ||
                DetailAction.EDIT_IMAGES in actions
        ) {
            identifyViewModel.loadAdmin()
        }
        if (DetailAction.SUBTITLE_SEARCH in actions) {
            subtitleViewModel.loadAdmin()
        }
    }

    // Identify runs on its own results screen; refresh this page once applying finishes.
    LaunchedEffect(identifyState.isApplying) {
        if (wasApplying && !identifyState.isApplying) onIdentifyApplied()
        wasApplying = identifyState.isApplying
    }

    val online = !LocalOfflineMode.current
    val showSubtitleSearch =
        online && DetailAction.SUBTITLE_SEARCH in actions && subtitleState.canManageSubtitles
    val showIdentify = online && DetailAction.IDENTIFY in actions && identifyState.canManage
    val showRefreshMetadata =
        online && DetailAction.REFRESH_METADATA in actions && identifyState.canManage
    val showEditImages = online && DetailAction.EDIT_IMAGES in actions && identifyState.canManage
    val showDelete = online && deleteController.canDelete

    // Display info is local, so it stays available offline; every other action needs the server.
    val showDisplayInfo = onDisplayInfoClick != null
    val showMediaDetails = onToggleMediaDetails != null
    if (!showDisplayInfo && !showMediaDetails && !online) return
    if (
        !showDisplayInfo &&
            !showMediaDetails &&
            !showSubtitleSearch &&
            !showIdentify &&
            !showRefreshMetadata &&
            !showEditImages &&
            !showDelete
    )
        return

    Box(modifier = modifier) {
        AppIconButton(
            onClick = { menuOpen = true },
            variant = AppButtonVariant.Secondary,
            content = {
                if (identifyState.isApplying) {
                    AppLoadingIndicator(modifier = Modifier.size(20.dp))
                } else {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_ellipsis),
                        contentDescription = stringResource(CoreR.string.more_options),
                    )
                }
            },
        )
        AppDropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            if (showDisplayInfo) {
                MenuActionItem(
                    icon = CoreR.drawable.ic_tv_minimal,
                    label = stringResource(CoreR.string.display_info),
                    onClick = {
                        menuOpen = false
                        onDisplayInfoClick?.invoke()
                    },
                )
            }
            if (showMediaDetails) {
                MenuActionItem(
                    icon = CoreR.drawable.ic_info,
                    label = stringResource(CoreR.string.media_details),
                    onClick = {
                        menuOpen = false
                        mediaDetailsOpen = true
                    },
                )
            }
            if (showSubtitleSearch) {
                MenuActionItem(
                    icon = CoreR.drawable.ic_case_sensitive,
                    label = stringResource(CoreR.string.search_subtitles),
                    onClick = {
                        menuOpen = false
                        onSubtitleSearch()
                    },
                )
            }
            if (showIdentify) {
                MenuActionItem(
                    icon = CoreR.drawable.ic_text_search,
                    label = stringResource(CoreR.string.identify),
                    onClick = {
                        menuOpen = false
                        onIdentify()
                    },
                )
            }
            if (showRefreshMetadata) {
                MenuActionItem(
                    icon = CoreR.drawable.ic_refresh,
                    label = stringResource(CoreR.string.refresh_metadata),
                    onClick = {
                        menuOpen = false
                        refreshOpen = true
                    },
                )
            }
            if (showEditImages) {
                MenuActionItem(
                    icon = CoreR.drawable.ic_gallery_thumbnails,
                    label = stringResource(CoreR.string.edit_images),
                    onClick = {
                        menuOpen = false
                        onEditImages()
                    },
                )
            }
            if (showDelete) {
                MenuActionItem(
                    icon = CoreR.drawable.ic_lucide_trash,
                    label = stringResource(FilmR.string.delete_media_action),
                    onClick = {
                        menuOpen = false
                        deleteController.request(itemId, onDeleted = onDeleted)
                    },
                )
            }
        }
    }

    if (refreshOpen) {
        RefreshMetadataDialog(itemId = itemId, onDismiss = { refreshOpen = false })
    }

    if (mediaDetailsOpen) {
        ToggleDialog(
            title = stringResource(CoreR.string.media_details),
            label = stringResource(CoreR.string.show_media_details),
            checked = mediaDetailsVisible,
            onCheckedChange = { onToggleMediaDetails?.invoke() },
            onDismiss = { mediaDetailsOpen = false },
        )
    }
}
