package dev.hdytrfli.onigiri.presentation.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCountBadge
import dev.hdytrfli.onigiri.feature.film.presentation.components.MusicRowAction
import dev.hdytrfli.onigiri.player.local.music.MusicPlaybackItem
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppDropdownMenu
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.AppSheetScaffold
import dev.hdytrfli.onigiri.ui.components.LabelSublabelDefaults
import dev.hdytrfli.onigiri.ui.components.MenuActionItem
import dev.hdytrfli.onigiri.ui.components.asLabelStyle
import dev.hdytrfli.onigiri.ui.components.asSublabelStyle
import dev.hdytrfli.onigiri.ui.components.rememberSheetBodyMaxHeight
import dev.hdytrfli.onigiri.ui.theme.Red
import dev.hdytrfli.onigiri.ui.theme.actionLabel
import dev.hdytrfli.onigiri.ui.utils.pressHighlight
import java.util.UUID
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private data class QueueSheetEntry(val key: Long, val item: MusicPlaybackItem)

/**
 * The playback queue as a bottom sheet over the player, matching the Contents sheet: overflow-sheet
 * rows in grouped cards, a Primary Close button, and long-press drag-and-drop reserved for
 * reordering the upcoming tracks.
 */
@Composable
fun QueueSheet(
    queue: List<MusicPlaybackItem>,
    currentIndex: Int,
    onDismissRequest: () -> Unit,
    onPlayNow: (Int) -> Unit,
    onJumpToItem: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    onToggleFavorite: (UUID) -> Unit,
    isShuffling: Boolean = false,
) {
    val listState = rememberLazyListState()
    val initialEntries = remember {
        queue.mapIndexed { index, item -> QueueSheetEntry(index.toLong(), item) }
    }
    var displayQueue by remember { mutableStateOf(initialEntries) }
    var nextKey by remember { mutableLongStateOf(initialEntries.size.toLong()) }
    val latestDisplayQueue by rememberUpdatedState(displayQueue)
    val latestCurrentIndex by rememberUpdatedState(currentIndex)
    val latestOnMove by rememberUpdatedState(onMove)

    LaunchedEffect(queue) {
        val keysById =
            displayQueue
                .groupBy { it.item.id }
                .mapValues { (_, entries) -> entries.map { it.key } }
        val occurrences = mutableMapOf<UUID, Int>()
        val updated =
            queue.map { item ->
                val occurrence = occurrences.getOrDefault(item.id, 0)
                occurrences[item.id] = occurrence + 1
                val key =
                    keysById[item.id]?.getOrNull(occurrence)
                        ?: nextKey.also { nextKey = it + 1 }
                QueueSheetEntry(key, item)
            }
        if (updated != displayQueue) {
            displayQueue = updated
        }
    }

    val reorderableState =
        rememberReorderableLazyListState(listState) { from, to ->
            val fromKey = from.key as? Long ?: return@rememberReorderableLazyListState
            val toKey = to.key as? Long ?: return@rememberReorderableLazyListState
            val current = latestDisplayQueue
            val fromIndex = current.indexOfFirst { it.key == fromKey }
            val toIndex = current.indexOfFirst { it.key == toKey }
            val firstUpNext = latestCurrentIndex + 1
            if (fromIndex < firstUpNext || toIndex < firstUpNext) {
                return@rememberReorderableLazyListState
            }
            displayQueue = current.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
            latestOnMove(fromIndex, toIndex)
        }

    val safeCurrentIndex = currentIndex.coerceIn(0, displayQueue.lastIndex.coerceAtLeast(0))
    val nowPlaying: Pair<Int, QueueSheetEntry>? =
        displayQueue.getOrNull(safeCurrentIndex)?.let { safeCurrentIndex to it }
    val currentQueue =
        if (displayQueue.isEmpty()) {
            emptyList()
        } else {
            ((safeCurrentIndex + 1) until displayQueue.size).map { it to displayQueue[it] }
        }
    val played =
        if (displayQueue.isEmpty()) {
            emptyList()
        } else {
            ((safeCurrentIndex - 1) downTo 0).map { it to displayQueue[it] }
        }

    var draggingKey by remember { mutableStateOf<Long?>(null) }
    val draggingPosition =
        currentQueue.indexOfFirst { it.second.key == draggingKey }.takeIf { it >= 0 }
    val maxListHeight = rememberSheetBodyMaxHeight()
    val groupCount =
        listOf(nowPlaying != null, currentQueue.isNotEmpty(), played.isNotEmpty()).count { it }
    val rowCount =
        (if (nowPlaying != null) 1 else 0) + currentQueue.size + played.size
    val spacerCount = (groupCount - 1).coerceAtLeast(0)
    val itemCount = groupCount + rowCount + spacerCount
    val desiredHeight =
        if (itemCount == 0) {
            0.dp
        } else {
            32.dp * groupCount.toFloat() +
                72.dp * rowCount.toFloat() +
                10.dp * spacerCount.toFloat() +
                1.dp * (itemCount - 1).coerceAtLeast(0).toFloat()
        }
    val listHeight: Dp = if (desiredHeight < maxListHeight) desiredHeight else maxListHeight

    val nowItem = displayQueue.getOrNull(safeCurrentIndex)?.item
    val nowSubtitle =
        nowItem?.album?.takeIf { it.isNotBlank() }
            ?: nowItem?.artist?.takeIf { it.isNotBlank() }
            ?: ""

    AppSheetScaffold(
        title = stringResource(FilmR.string.music_queue),
        description = nowSubtitle,
        onDismissRequest = onDismissRequest,
        scrollable = false,
        footer = {
            AppButton(
                onClick = onDismissRequest,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            ) {
                Text(text = stringResource(CoreR.string.close))
            }
        },
    ) {
        if (displayQueue.isEmpty()) {
            Text(
                text = stringResource(FilmR.string.music_empty_queue),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().height(listHeight),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                nowPlaying?.let { (index, entry) ->
                    item(key = "now-playing-header") {
                        QueueSectionHeader(
                            title = stringResource(FilmR.string.music_currently_playing),
                            count = 1,
                        )
                    }
                    item(key = "now-playing-row") {
                        QueueSheetRowItem(
                            item = entry.item,
                            queueIndex = index,
                            position = 0,
                            count = 1,
                            currentIndex = currentIndex,
                            dragging = false,
                            onPlayNow = onPlayNow,
                            onJumpToItem = { onJumpToItem(index) },
                            onPlayNext = {},
                            onRemove = onRemove,
                            onToggleFavorite = onToggleFavorite,
                        )
                    }
                }
                if (currentQueue.isNotEmpty()) {
                    if (nowPlaying != null) {
                        item(key = "current-queue-spacer") { Spacer(Modifier.height(10.dp)) }
                    }
                    item(key = "current-queue-header") {
                        QueueSectionHeader(
                            title = stringResource(FilmR.string.music_current_queue),
                            count = currentQueue.size,
                        )
                    }
                    itemsIndexed(
                        currentQueue,
                        key = { _, entry -> entry.second.key },
                    ) { position, entry ->
                        val index = entry.first
                        val item = entry.second.item
                        val jump: (Int) -> Unit = { onJumpToItem(it) }
                        val playNext: () -> Unit = {
                            val target =
                                (currentIndex + 1).coerceIn(0, displayQueue.lastIndex)
                            if (target != index) onMove(index, target)
                        }
                        ReorderableItem(reorderableState, key = entry.second.key) {
                            isDragging ->
                            LaunchedEffect(isDragging) {
                                if (isDragging) {
                                    draggingKey = entry.second.key
                                } else if (draggingKey == entry.second.key) {
                                    draggingKey = null
                                }
                            }
                            QueueSheetRowItem(
                                item = item,
                                queueIndex = index,
                                position = position,
                                count = currentQueue.size,
                                currentIndex = currentIndex,
                                dragging = isDragging,
                                draggingPosition = draggingPosition,
                                dragHandleModifier = Modifier.longPressDraggableHandle(),
                                onPlayNow = onPlayNow,
                                onJumpToItem = jump,
                                onPlayNext = playNext,
                                onRemove = onRemove,
                                onToggleFavorite = onToggleFavorite,
                            )
                        }
                    }
                }
                if (played.isNotEmpty()) {
                    if (nowPlaying != null || currentQueue.isNotEmpty()) {
                        item(key = "played-spacer") { Spacer(Modifier.height(10.dp)) }
                    }
                    item(key = "played-header") {
                        QueueSectionHeader(
                            title = stringResource(FilmR.string.music_played),
                            count = played.size,
                        )
                    }
                    itemsIndexed(
                        played,
                        key = { _, entry -> entry.second.key },
                    ) { position, entry ->
                        val index = entry.first
                        QueueSheetRowItem(
                            item = entry.second.item,
                            queueIndex = index,
                            position = position,
                            count = played.size,
                            currentIndex = currentIndex,
                            dragging = false,
                            onPlayNow = onPlayNow,
                            onJumpToItem = onJumpToItem,
                            onPlayNext = {
                                val target =
                                    (currentIndex + 1)
                                        .coerceIn(0, displayQueue.lastIndex)
                                if (target != index) onMove(index, target)
                            },
                            onRemove = onRemove,
                            onToggleFavorite = onToggleFavorite,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueSectionHeader(
    title: String,
    count: Int,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(start = 24.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        ItemCountBadge(count = count)
    }
}

@Composable
private fun QueueSheetRowItem(
    item: MusicPlaybackItem,
    queueIndex: Int,
    position: Int,
    count: Int,
    currentIndex: Int,
    dragging: Boolean,
    onPlayNow: (Int) -> Unit,
    onJumpToItem: (Int) -> Unit,
    onPlayNext: () -> Unit,
    onRemove: (Int) -> Unit,
    onToggleFavorite: (UUID) -> Unit,
    draggingPosition: Int? = null,
    dragHandleModifier: Modifier = Modifier,
) {
    val shape =
        if (dragging) {
            RoundedCornerShape(16.dp)
        } else {
            // While a row is lifted, the rows around its slot round the corners that become
            // exposed at the gap so the card never shows a hard corner.
            val gapAfter = draggingPosition != null && position == draggingPosition + 1
            val gapBefore = draggingPosition != null && position == draggingPosition - 1
            RoundedCornerShape(
                topStart = if (position == 0 || gapAfter) 16.dp else 0.dp,
                topEnd = if (position == 0 || gapAfter) 16.dp else 0.dp,
                bottomStart = if (position == count - 1 || gapBefore) 16.dp else 0.dp,
                bottomEnd = if (position == count - 1 || gapBefore) 16.dp else 0.dp,
            )
        }
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        QueueSheetRow(
            item = item,
            isCurrent = queueIndex == currentIndex,
            dragging = dragging,
            shape = shape,
            dragHandleModifier = dragHandleModifier,
            onClick = { onPlayNow(queueIndex) },
            onJumpToItem = { onJumpToItem(queueIndex) },
            onPlayNext = onPlayNext,
            onRemove = { onRemove(queueIndex) },
            onToggleFavorite = { onToggleFavorite(item.id) },
        )
    }
}

@Composable
private fun QueueSheetRow(
    item: MusicPlaybackItem,
    isCurrent: Boolean,
    dragging: Boolean,
    shape: RoundedCornerShape,
    dragHandleModifier: Modifier,
    onClick: () -> Unit,
    onJumpToItem: () -> Unit,
    onPlayNext: () -> Unit,
    onRemove: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val rowColor =
        when {
            dragging -> MaterialTheme.colorScheme.surfaceContainerHighest
            isCurrent -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surfaceContainer
        }
    val jumpLabel = stringResource(FilmR.string.music_jump_to_here)
    val playNextLabel = stringResource(FilmR.string.music_play_next)
    val removeLabel = stringResource(FilmR.string.music_remove_from_queue)
    val favoriteLabel =
        stringResource(
            if (item.favorite) CoreR.string.remove_from_favorites
            else CoreR.string.add_to_favorites
        )
    val actions =
        listOf(
            MusicRowAction(
                label = jumpLabel,
                icon = CoreR.drawable.ic_play,
                enabled = !isCurrent,
                onClick = onJumpToItem,
            ),
            MusicRowAction(
                label = playNextLabel,
                icon = CoreR.drawable.ic_skip_forward,
                enabled = !isCurrent,
                onClick = onPlayNext,
            ),
            MusicRowAction(
                label = removeLabel,
                icon = CoreR.drawable.ic_x,
                onClick = onRemove,
            ),
            MusicRowAction(
                label = favoriteLabel,
                icon =
                    if (item.favorite) CoreR.drawable.ic_heart_filled
                    else CoreR.drawable.ic_heart,
                iconTint = if (item.favorite) Red else null,
                dismissOnClick = false,
                onClick = onToggleFavorite,
            ),
        )
    val subtitle = listOfNotNull(item.artist, item.album).joinToString(" · ")

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(72.dp)
                .clip(shape)
                .background(rowColor)
                .pressHighlight(interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .then(dragHandleModifier)
                .padding(start = 16.dp, end = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier.size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            if (item.imageUri != null) {
                AsyncImage(
                    model = item.imageUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            } else {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_music),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(AppIconSize),
                )
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.actionLabel.asLabelStyle(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(LabelSublabelDefaults.Gap)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.asSublabelStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            AppIconButton(
                onClick = { menuExpanded = true },
                variant = AppButtonVariant.Ghost,
                content = {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_ellipsis),
                        contentDescription = stringResource(CoreR.string.more_options),
                        modifier = Modifier.size(AppIconSize),
                    )
                },
            )
            AppDropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                actions.forEach { action ->
                    MenuActionItem(
                        label = action.label,
                        icon = action.icon,
                        enabled = action.enabled,
                        iconTint = action.iconTint,
                        onClick = {
                            if (action.dismissOnClick) {
                                menuExpanded = false
                            }
                            action.onClick()
                        },
                    )
                }
            }
        }
    }
}
