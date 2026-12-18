package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidBoxSet
import dev.hdytrfli.onigiri.models.FindroidCollection
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidMovie
import dev.hdytrfli.onigiri.models.FindroidSeason
import dev.hdytrfli.onigiri.models.FindroidShow
import dev.hdytrfli.onigiri.models.FindroidVideo
import dev.hdytrfli.onigiri.models.isDownloaded
import dev.hdytrfli.onigiri.models.isDownloading
import dev.hdytrfli.onigiri.ui.components.AppOptionRow
import dev.hdytrfli.onigiri.ui.components.SheetGroup
import dev.hdytrfli.onigiri.ui.theme.Red
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemKind

enum class QuickActionGroup {
    ACTIONS,
    DETAILS,
    NAVIGATION,
}

enum class QuickActionId {
    PLAY,
    PLAY_NEXT,
    SHUFFLE,
    ADD_TO_QUEUE,
    TOGGLE_PLAYED,
    DOWNLOAD,
    FAVORITE,
    MEDIA_DETAILS,
    SHOW_DETAIL,
    SEASON_DETAIL,
    OPEN_ALBUM,
    OPEN_ARTIST,
}

/**
 * One action shared by the expandable header row and the press-and-hold sheet. The expandable row
 * shows the subset with [showInExpandable] (ordered by [expandableOrder]); the sheet shows every
 * action grouped by [group].
 */
data class QuickAction(
    val id: QuickActionId,
    val label: String,
    val iconRes: Int,
    val group: QuickActionGroup = QuickActionGroup.ACTIONS,
    val iconTint: Color? = null,
    val showInExpandable: Boolean = false,
    val expandableOrder: Int = 0,
    val onClick: () -> Unit,
)

internal fun FindroidItem.quickPlaybackKind(): BaseItemKind? =
    when (this) {
        is FindroidMovie -> BaseItemKind.MOVIE
        is FindroidShow -> BaseItemKind.SERIES
        is FindroidSeason -> BaseItemKind.SEASON
        is FindroidEpisode -> BaseItemKind.EPISODE
        is FindroidCollection,
        is FindroidBoxSet -> BaseItemKind.BOX_SET
        is FindroidVideo -> kind ?: BaseItemKind.VIDEO
        else -> null
    }

@Composable
fun itemQuickActions(
    item: FindroidItem,
    isFavorite: Boolean,
    isPlayed: Boolean,
    includeDownload: Boolean,
    onPlay: () -> Unit,
    onTogglePlayed: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onToggleFavorite: (Boolean) -> Unit,
    onMediaDetails: (() -> Unit)?,
    onOpenShow: ((UUID) -> Unit)? = null,
    onOpenSeason: ((UUID) -> Unit)? = null,
): List<QuickAction> = buildList {
    val book = item as? FindroidBook
    val canPlay = item.canPlay && item.quickPlaybackKind() != null
    if (canPlay || book != null) {
        add(
            QuickAction(
                id = QuickActionId.PLAY,
                label =
                    stringResource(
                        when {
                            book == null -> CoreR.string.play
                            book.isAudiobook -> CoreR.string.listen
                            else -> CoreR.string.read
                        }
                    ),
                iconRes =
                    when {
                        book == null -> CoreR.drawable.ic_play
                        book.isAudiobook -> CoreR.drawable.ic_headphones
                        else -> CoreR.drawable.ic_book_open
                    },
                onClick = onPlay,
            )
        )
    }
    add(
        QuickAction(
            id = QuickActionId.TOGGLE_PLAYED,
            label =
                stringResource(
                    when {
                        book?.isAudiobook == true ->
                            if (isPlayed) CoreR.string.unmark_as_listened
                            else CoreR.string.mark_as_listened
                        book != null ->
                            if (isPlayed) CoreR.string.unmark_as_read else CoreR.string.mark_as_read
                        else ->
                            if (isPlayed) CoreR.string.unmark_as_played
                            else CoreR.string.mark_as_played
                    }
                ),
            iconRes = CoreR.drawable.ic_check,
            iconTint = if (isPlayed) Red else null,
            showInExpandable = true,
            expandableOrder = 0,
            onClick = { onTogglePlayed(!isPlayed) },
        )
    )
    if (includeDownload && (item.canDownload || item.isDownloading() || item.isDownloaded())) {
        add(
            QuickAction(
                id = QuickActionId.DOWNLOAD,
                label =
                    stringResource(
                        when {
                            item.isDownloading() -> CoreR.string.cancel_download
                            item.isDownloaded() -> CoreR.string.delete_download
                            else -> CoreR.string.download
                        }
                    ),
                iconRes =
                    when {
                        item.isDownloading() -> CoreR.drawable.ic_x
                        item.isDownloaded() -> CoreR.drawable.ic_trash
                        else -> CoreR.drawable.ic_arrow_down_to_line
                    },
                showInExpandable = true,
                expandableOrder = 2,
                onClick = onDownload,
            )
        )
    }
    add(
        QuickAction(
            id = QuickActionId.FAVORITE,
            label =
                stringResource(
                    if (isFavorite) CoreR.string.remove_from_favorites
                    else CoreR.string.add_to_favorites
                ),
            iconRes = if (isFavorite) CoreR.drawable.ic_heart_filled else CoreR.drawable.ic_heart,
            iconTint = if (isFavorite) Red else null,
            showInExpandable = true,
            expandableOrder = 1,
            onClick = { onToggleFavorite(!isFavorite) },
        )
    )
    if (onMediaDetails != null) {
        add(
            QuickAction(
                id = QuickActionId.MEDIA_DETAILS,
                label = stringResource(CoreR.string.show_media_details),
                iconRes = CoreR.drawable.ic_notification_box,
                group = QuickActionGroup.DETAILS,
                showInExpandable = true,
                expandableOrder = 3,
                onClick = onMediaDetails,
            )
        )
    }
    val showId =
        when (item) {
            is FindroidEpisode -> item.seriesId
            is FindroidSeason -> item.seriesId
            else -> null
        }
    if (showId != null && onOpenShow != null) {
        add(
            QuickAction(
                id = QuickActionId.SHOW_DETAIL,
                label = stringResource(CoreR.string.show_detail),
                iconRes = CoreR.drawable.ic_tv,
                group = QuickActionGroup.NAVIGATION,
                onClick = { onOpenShow(showId) },
            )
        )
    }
    val seasonId = (item as? FindroidEpisode)?.seasonId
    if (seasonId != null && onOpenSeason != null) {
        add(
            QuickAction(
                id = QuickActionId.SEASON_DETAIL,
                label = stringResource(CoreR.string.season_detail),
                iconRes = CoreR.drawable.ic_tv,
                group = QuickActionGroup.NAVIGATION,
                onClick = { onOpenSeason(seasonId) },
            )
        )
    }
}

@Composable
fun musicQuickActions(
    favorite: Boolean,
    onPlay: () -> Unit,
    onFavorite: (Boolean) -> Unit,
    onMediaDetails: () -> Unit,
    onPlayNext: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onOpenAlbum: (() -> Unit)? = null,
    onOpenArtist: (() -> Unit)? = null,
): List<QuickAction> = buildList {
    add(
        QuickAction(
            id = QuickActionId.PLAY,
            label = stringResource(CoreR.string.play),
            iconRes = CoreR.drawable.ic_play,
            onClick = onPlay,
        )
    )
    onPlayNext?.let { click ->
        add(
            QuickAction(
                id = QuickActionId.PLAY_NEXT,
                label = stringResource(FilmR.string.music_play_next),
                iconRes = CoreR.drawable.ic_skip_forward,
                onClick = click,
            )
        )
    }
    onShuffle?.let { click ->
        add(
            QuickAction(
                id = QuickActionId.SHUFFLE,
                label = stringResource(FilmR.string.music_shuffle),
                iconRes = CoreR.drawable.ic_shuffle,
                showInExpandable = true,
                expandableOrder = 0,
                onClick = click,
            )
        )
    }
    onAddToQueue?.let { click ->
        add(
            QuickAction(
                id = QuickActionId.ADD_TO_QUEUE,
                label = stringResource(FilmR.string.music_add_to_queue),
                iconRes = CoreR.drawable.ic_plus,
                showInExpandable = true,
                expandableOrder = 3,
                onClick = click,
            )
        )
    }
    add(
        QuickAction(
            id = QuickActionId.FAVORITE,
            label =
                stringResource(
                    if (favorite) CoreR.string.remove_from_favorites
                    else CoreR.string.add_to_favorites
                ),
            iconRes = if (favorite) CoreR.drawable.ic_heart_filled else CoreR.drawable.ic_heart,
            iconTint = if (favorite) Red else null,
            showInExpandable = true,
            expandableOrder = 1,
            onClick = { onFavorite(!favorite) },
        )
    )
    add(
        QuickAction(
            id = QuickActionId.MEDIA_DETAILS,
            label = stringResource(CoreR.string.show_media_details),
            iconRes = CoreR.drawable.ic_notification_box,
            group = QuickActionGroup.DETAILS,
            showInExpandable = true,
            expandableOrder = 2,
            onClick = onMediaDetails,
        )
    )
    onOpenAlbum?.let { click ->
        add(
            QuickAction(
                id = QuickActionId.OPEN_ALBUM,
                label = stringResource(FilmR.string.music_view_album),
                iconRes = CoreR.drawable.ic_lucide_disc,
                group = QuickActionGroup.NAVIGATION,
                onClick = click,
            )
        )
    }
    onOpenArtist?.let { click ->
        add(
            QuickAction(
                id = QuickActionId.OPEN_ARTIST,
                label = stringResource(FilmR.string.music_view_artist),
                iconRes = CoreR.drawable.ic_user,
                group = QuickActionGroup.NAVIGATION,
                onClick = click,
            )
        )
    }
}

/** Renders all actions as grouped press-and-hold sheet cards. */
@Composable
fun QuickActionSheetGroups(actions: List<QuickAction>) {
    QuickActionGroup.entries.forEach { group ->
        val groupActions = actions.filter { it.group == group }
        if (groupActions.isNotEmpty()) {
            SheetGroup(
                label =
                    stringResource(
                        when (group) {
                            QuickActionGroup.ACTIONS -> CoreR.string.item_actions_group
                            QuickActionGroup.DETAILS -> CoreR.string.item_details_group
                            QuickActionGroup.NAVIGATION -> CoreR.string.item_navigation_group
                        }
                    )
            ) {
                groupActions.forEach { action ->
                    AppOptionRow(
                        text = action.label,
                        onClick = action.onClick,
                        showCheck = false,
                        iconDrawableId = action.iconRes,
                        iconTint = action.iconTint,
                    )
                }
            }
        }
    }
}
