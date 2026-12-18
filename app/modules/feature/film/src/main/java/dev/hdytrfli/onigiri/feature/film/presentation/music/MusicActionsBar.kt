package dev.hdytrfli.onigiri.feature.film.presentation.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.components.QuickActionId
import dev.hdytrfli.onigiri.feature.film.presentation.components.musicQuickActions
import dev.hdytrfli.onigiri.ui.components.AnimatedIconSwap
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion

/**
 * The artist/album action row, matching the home hero and video detail pages: a Play pill and an
 * icon-only More button. More reveals the expandable subset of the shared music actions inline
 * between the two, instead of adding a second row below.
 */
@Composable
fun MusicActionsBar(
    favorite: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onFavorite: () -> Unit,
    onMediaDetailsClick: () -> Unit,
    onAddToQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val actions =
        musicQuickActions(
            favorite = favorite,
            onPlay = onPlay,
            onFavorite = { onFavorite() },
            onMediaDetails = onMediaDetailsClick,
            onShuffle = onShuffle,
            onAddToQueue = onAddToQueue,
        )
    val playAction = actions.first { it.id == QuickActionId.PLAY }
    val expandedActions = actions.filter { it.showInExpandable }.sortedBy { it.expandableOrder }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        AppButton(onClick = playAction.onClick) {
            Icon(
                painter = painterResource(playAction.iconRes),
                contentDescription = null,
                modifier = Modifier.size(AppIconSize),
            )
            Text(text = playAction.label)
        }
        AnimatedVisibility(
            visible = expanded,
            enter =
                fadeIn(AppMotion.fadeIn) +
                    expandHorizontally(
                        animationSpec = AppMotion.fastSpatial(),
                        expandFrom = Alignment.End,
                    ),
            exit =
                fadeOut(AppMotion.fadeOut) +
                    shrinkHorizontally(
                        animationSpec = AppMotion.fastSpatial(),
                        shrinkTowards = Alignment.End,
                    ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(MaterialTheme.spacings.small))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    expandedActions.forEach { action ->
                        AppIconButton(
                            onClick = action.onClick,
                            content = {
                                Icon(
                                    painter = painterResource(action.iconRes),
                                    contentDescription = action.label,
                                    tint = action.iconTint ?: LocalContentColor.current,
                                    modifier = Modifier.size(AppIconSize),
                                )
                            },
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(MaterialTheme.spacings.small))
        AppIconButton(
            onClick = { expanded = !expanded },
            variant = AppButtonVariant.Secondary,
            content = {
                AnimatedIconSwap(targetState = expanded) { open ->
                    Icon(
                        painter =
                            painterResource(
                                if (open) CoreR.drawable.ic_x else CoreR.drawable.ic_ellipsis
                            ),
                        contentDescription =
                            stringResource(if (open) CoreR.string.close else CoreR.string.more),
                        modifier = Modifier.size(AppIconSize),
                    )
                }
            },
        )
    }
}
