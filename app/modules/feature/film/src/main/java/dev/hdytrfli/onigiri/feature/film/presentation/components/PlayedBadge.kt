package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings

@Composable
fun PlayedBadge(modifier: Modifier = Modifier) {
    BaseBadge(modifier = modifier) {
        Icon(
            painter = painterResource(CoreR.drawable.ic_check),
            contentDescription = "",
            modifier = Modifier.size(16.dp).align(Alignment.Center),
        )
    }
}

/**
 * One status badge whose content swaps in place: a played check replaces the unplayed episode count
 * (and appears on its own for movies/episodes) instead of animating as a second sibling badge
 * beside the count.
 */
@Composable
fun MediaStatusBadge(
    played: Boolean,
    count: Int?,
    modifier: Modifier = Modifier,
) {
    val showCount = count != null && count > 0
    if (!played && !showCount) return
    BaseBadge(modifier = modifier) {
        if (played) {
            Icon(
                painter = painterResource(CoreR.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(16.dp).align(Alignment.Center),
            )
        } else {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                modifier =
                    Modifier.align(Alignment.Center)
                        .padding(horizontal = MaterialTheme.spacings.extraSmall),
            )
        }
    }
}

@Composable
@Preview
private fun PlayedBadgePreview() {
    FindroidTheme { PlayedBadge() }
}
