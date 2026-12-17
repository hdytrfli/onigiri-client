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
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.ui.components.AnimatedIconSwap
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.theme.Red
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion

/**
 * The artist/album action row, matching the home hero and video detail pages: a Play pill and an
 * icon-only More button. More reveals the extra actions (shuffle, favourite, queue) inline between
 * the two, instead of adding a second row below.
 */
@Composable
fun MusicActionsBar(
    favorite: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        AppButton(onClick = onPlay) {
            Icon(
                painter = painterResource(CoreR.drawable.ic_play),
                contentDescription = null,
                modifier = Modifier.size(AppIconSize),
            )
            Text(text = stringResource(CoreR.string.play))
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
                    ShuffleButton(onShuffle = onShuffle)
                    FavoriteButton(favorite = favorite, onFavorite = onFavorite)
                    // The queue actions are inline icons: the row already has a More button, so a
                    // second menu button here would be confusing.
                    AppIconButton(
                        onClick = onPlayNext,
                        content = {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_skip_forward),
                                contentDescription = stringResource(FilmR.string.music_play_next),
                                modifier = Modifier.size(AppIconSize),
                            )
                        },
                    )
                    AppIconButton(
                        onClick = onAddToQueue,
                        content = {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_plus),
                                contentDescription =
                                    stringResource(FilmR.string.music_add_to_queue),
                                modifier = Modifier.size(AppIconSize),
                            )
                        },
                    )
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

@Composable
private fun ShuffleButton(onShuffle: () -> Unit) {
    AppIconButton(
        onClick = onShuffle,
        content = {
            Icon(
                painter = painterResource(CoreR.drawable.ic_shuffle),
                contentDescription = stringResource(FilmR.string.music_shuffle),
                modifier = Modifier.size(AppIconSize),
            )
        },
    )
}

@Composable
private fun FavoriteButton(favorite: Boolean, onFavorite: () -> Unit) {
    AppIconButton(
        onClick = onFavorite,
        content = {
            Icon(
                painter =
                    painterResource(
                        if (favorite) CoreR.drawable.ic_heart_filled else CoreR.drawable.ic_heart
                    ),
                contentDescription = stringResource(CoreR.string.favorite_button_description),
                tint = if (favorite) Red else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(AppIconSize),
            )
        },
    )
}
