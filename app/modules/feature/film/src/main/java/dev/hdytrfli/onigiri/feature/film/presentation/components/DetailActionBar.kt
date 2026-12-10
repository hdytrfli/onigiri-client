package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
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
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.theme.Red
import dev.hdytrfli.onigiri.ui.theme.spacings

/**
 * The detail-page action row, Jellyfin-style: Play and a "more" circle by default. Tapping more
 * expands the extra actions (watched, favorite, details) horizontally, centred around the row.
 */
@Composable
fun DetailActionBar(
    item: FindroidItem,
    onPlayClick: (startFromBeginning: Boolean) -> Unit,
    onMarkAsPlayedClick: () -> Unit,
    onMarkAsFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleDetails: (() -> Unit)? = null,
    detailsVisible: Boolean = false,
    playLabel: String? = null,
    canPlay: Boolean = true,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayButton(
            item = item,
            onClick = { onPlayClick(false) },
            modifier = Modifier.weight(1f),
            enabled = item.canPlay && canPlay,
            label = playLabel,
        )
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconButton(
                    onClick = onMarkAsPlayedClick,
                    content = {
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_check),
                            contentDescription = null,
                            tint = if (item.played) Red else LocalContentColor.current,
                        )
                    },
                )
                AppIconButton(
                    onClick = onMarkAsFavoriteClick,
                    content = {
                        when (item.favorite) {
                            true ->
                                Icon(
                                    painter = painterResource(CoreR.drawable.ic_heart_filled),
                                    contentDescription = null,
                                    tint = Red,
                                )
                            false ->
                                Icon(
                                    painter = painterResource(CoreR.drawable.ic_heart),
                                    contentDescription = null,
                                )
                        }
                    },
                )
                onToggleDetails?.let { toggle ->
                    AppIconButton(
                        onClick = toggle,
                        content = {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_info),
                                contentDescription = stringResource(CoreR.string.media_details),
                                tint =
                                    if (detailsVisible) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        LocalContentColor.current
                                    },
                            )
                        },
                    )
                }
            }
        }
        AppIconButton(
            onClick = { expanded = !expanded },
            content = {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_ellipsis),
                    contentDescription = stringResource(CoreR.string.more_options),
                )
            },
        )
    }
}
