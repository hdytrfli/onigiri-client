package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.window.core.layout.WindowSizeClass
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.components.AnimatedIconSwap
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.preview.dummyEpisode
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.Red
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion

@Composable
fun ItemButtonsBar(
    item: FindroidItem,
    onPlayClick: (startFromBeginning: Boolean) -> Unit,
    onMarkAsPlayedClick: () -> Unit,
    onMarkAsFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    onShuffleClick: (() -> Unit)? = null,
    onToggleDetails: (() -> Unit)? = null,
    detailsVisible: Boolean = false,
    canPlay: Boolean = true,
    playLabel: String? = null,
    @DrawableRes playIconRes: Int = CoreR.drawable.ic_play,
    showRestartButton: Boolean = true,
    hasProgress: Boolean = item.playbackPositionTicks > 0,
    forcePlayEnabled: Boolean = false,
) {
    val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
    ) {
        if (
            !windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small)) {
                PlayButton(
                    item = item,
                    onClick = { onPlayClick(false) },
                    modifier = Modifier.weight(weight = 1f, fill = true),
                    enabled = (item.canPlay || forcePlayEnabled) && canPlay,
                    label = playLabel,
                    iconRes = playIconRes,
                )
                if (showRestartButton && hasProgress) {
                    AppIconButton(
                        onClick = { onPlayClick(true) },
                        content = {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_rotate_ccw),
                                contentDescription = null,
                            )
                        },
                    )
                }
                onShuffleClick?.let { shuffleClick ->
                    AppIconButton(
                        onClick = shuffleClick,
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
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small)) {
            if (
                windowSizeClass.isWidthAtLeastBreakpoint(
                    WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND
                )
            ) {
                PlayButton(
                    item = item,
                    onClick = { onPlayClick(false) },
                    enabled = (item.canPlay || forcePlayEnabled) && canPlay,
                    label = playLabel,
                    iconRes = playIconRes,
                )
                if (showRestartButton && hasProgress) {
                    AppIconButton(
                        onClick = { onPlayClick(true) },
                        content = {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_rotate_ccw),
                                contentDescription = null,
                            )
                        },
                    )
                }
                onShuffleClick?.let { shuffleClick ->
                    AppIconButton(
                        onClick = shuffleClick,
                        content = {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_shuffle),
                                contentDescription = stringResource(CoreR.string.shuffle),
                            )
                        },
                    )
                }
            }
            AppIconButton(
                onClick = onMarkAsPlayedClick,
                content = {
                    val playedTint by
                        animateColorAsState(
                            targetValue = if (item.played) Red else LocalContentColor.current,
                            animationSpec = AppMotion.defaultEffects(),
                            label = "playedTint",
                        )
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_check),
                        contentDescription = null,
                        tint = playedTint,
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
            onToggleDetails?.let { toggle ->
                AppIconButton(
                    onClick = toggle,
                    content = {
                        val detailsTint by
                            animateColorAsState(
                                targetValue =
                                    if (detailsVisible) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        LocalContentColor.current
                                    },
                                animationSpec = AppMotion.defaultEffects(),
                                label = "detailsTint",
                            )
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_info),
                            contentDescription = stringResource(CoreR.string.media_details),
                            tint = detailsTint,
                        )
                    },
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ItemButtonsBarPreview() {
    FindroidTheme {
        ItemButtonsBar(
            item = dummyEpisode,
            onPlayClick = {},
            onMarkAsPlayedClick = {},
            onMarkAsFavoriteClick = {},
        )
    }
}
