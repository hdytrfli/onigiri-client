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
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.theme.Red
import dev.hdytrfli.onigiri.ui.theme.spacings

/**
 * The detail-page action row, matching the home hero: two equal pills, the primary action and
 * "More". Tapping More reveals the extra actions (watched, favourite, details, shuffle) in a row
 * below with an expand animation.
 */
@Composable
fun DetailActionBar(
    item: FindroidItem,
    onPlayClick: (startFromBeginning: Boolean) -> Unit,
    onMarkAsPlayedClick: () -> Unit,
    onMarkAsFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    onShuffleClick: (() -> Unit)? = null,
    playLabel: String? = null,
    playIconRes: Int = CoreR.drawable.ic_play,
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
            iconRes = playIconRes,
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
                onShuffleClick?.let { shuffle ->
                    AppIconButton(
                        onClick = shuffle,
                        content = {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_shuffle),
                                contentDescription = stringResource(CoreR.string.shuffle),
                            )
                        },
                    )
                }
            }
        }
        AppIconButton(
            onClick = { expanded = !expanded },
            variant = AppButtonVariant.Secondary,
            content = {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_ellipsis),
                    contentDescription = stringResource(CoreR.string.more),
                )
            },
        )
    }
}
