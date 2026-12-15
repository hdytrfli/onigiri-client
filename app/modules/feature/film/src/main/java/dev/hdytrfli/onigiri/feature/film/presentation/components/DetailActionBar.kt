package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.components.AnimatedIconSwap
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.theme.Red
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion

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
    downloadButton: (@Composable () -> Unit)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    // No spacedBy here: the gap between Play and the expanded buttons lives inside the animated
    // container, so it collapses with them. A separate constant gap before More keeps the
    // collapsed row spaced correctly, with no leftover gap snapping away at the end of the exit.
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayButton(
            item = item,
            onClick = { onPlayClick(false) },
            enabled = item.canPlay && canPlay,
            label = playLabel,
            iconRes = playIconRes,
        )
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
                    AppIconButton(
                        onClick = onMarkAsPlayedClick,
                        content = {
                            val playedTint by
                                animateColorAsState(
                                    targetValue =
                                        if (item.played) Red else LocalContentColor.current,
                                    animationSpec = AppMotion.defaultEffects(),
                                    label = "playedTint",
                                )
                            val checkScale = remember { Animatable(1f) }
                            val wasPlayed = remember { mutableStateOf(item.played) }
                            LaunchedEffect(item.played) {
                                if (item.played && !wasPlayed.value) {
                                    checkScale.snapTo(0.72f)
                                    checkScale.animateTo(
                                        targetValue = 1f,
                                        animationSpec = AppMotion.defaultSpatial(),
                                    )
                                }
                                wasPlayed.value = item.played
                            }
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_check),
                                contentDescription = null,
                                tint = playedTint,
                                modifier =
                                    Modifier.graphicsLayer {
                                        scaleX = checkScale.value
                                        scaleY = checkScale.value
                                    },
                            )
                        },
                    )
                    AppIconButton(
                        onClick = onMarkAsFavoriteClick,
                        content = {
                            AnimatedIconSwap(targetState = item.favorite) { favorite ->
                                if (favorite) {
                                    Icon(
                                        painter = painterResource(CoreR.drawable.ic_heart_filled),
                                        contentDescription = null,
                                        tint = Red,
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(CoreR.drawable.ic_heart),
                                        contentDescription = null,
                                    )
                                }
                            }
                        },
                    )
                    downloadButton?.invoke()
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
                    )
                }
            },
        )
    }
}
