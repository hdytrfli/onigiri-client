package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.LocalIndication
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.isDownloaded
import dev.hdytrfli.onigiri.ui.preview.dummyEpisode
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.pressScale

@Composable
fun EpisodeGridCard(episode: FindroidEpisode, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier =
            modifier
                .pressScale(interactionSource, pressedScale = 0.97f)
                .clip(MaterialTheme.shapes.medium)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                )
    ) {
        Box {
            ItemPoster(
                item = episode,
                direction = Direction.HORIZONTAL,
                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small),
            )
            Row(
                modifier = Modifier.align(Alignment.TopEnd).padding(MaterialTheme.spacings.small),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            ) {
                AnimatedVisibility(
                    visible = episode.isDownloaded(),
                    enter =
                        scaleIn(AppMotion.fastSpatial(), initialScale = 0.6f) +
                            fadeIn(AppMotion.fadeIn),
                    exit =
                        scaleOut(AppMotion.fastEffects(), targetScale = 0.6f) +
                            fadeOut(AppMotion.fadeOut),
                ) {
                    DownloadedBadge()
                }
                AnimatedVisibility(
                    visible = episode.played,
                    enter =
                        scaleIn(AppMotion.fastSpatial(), initialScale = 0.6f) +
                            fadeIn(AppMotion.fadeIn),
                    exit =
                        scaleOut(AppMotion.fastEffects(), targetScale = 0.6f) +
                            fadeOut(AppMotion.fadeOut),
                ) {
                    PlayedBadge()
                }
            }
        }
        Spacer(Modifier.height(MaterialTheme.spacings.extraSmall))
        Text(
            text = stringResource(CoreR.string.episode_name, episode.indexNumber, episode.name),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (episode.overview.isNotBlank()) {
            Text(
                text = episode.overview,
                modifier = Modifier.alpha(0.7f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EpisodeGridCardPreview() {
    FindroidTheme { EpisodeGridCard(episode = dummyEpisode, onClick = {}) }
}
