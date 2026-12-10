package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.components.AppButton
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
    onToggleDetails: (() -> Unit)? = null,
    detailsVisible: Boolean = false,
    onShuffleClick: (() -> Unit)? = null,
    playLabel: String? = null,
    playIconRes: Int = CoreR.drawable.ic_play,
    canPlay: Boolean = true,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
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
            AppButton(
                onClick = { expanded = !expanded },
                variant = AppButtonVariant.Secondary,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_ellipsis),
                    contentDescription = null,
                )
                Text(stringResource(CoreR.string.more))
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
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
    }
}
