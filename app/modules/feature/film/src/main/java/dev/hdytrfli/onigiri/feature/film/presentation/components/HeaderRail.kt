package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight

/**
 * The strip under the actions of a detail header, matching where the home hero draws its page dots.
 * The art and action row above it line up between the two screens; this fills the reserved space
 * with the runtime, or how much is left when the item is partially watched.
 */
@Composable
fun HeaderRail(item: FindroidItem, modifier: Modifier = Modifier) {
    val text =
        when {
            item.runtimeTicks <= 0 -> null
            item.playbackPositionTicks > 0 -> {
                val remainingMinutes =
                    ((item.runtimeTicks - item.playbackPositionTicks) / 600_000_000).toInt()
                if (remainingMinutes > 0) {
                    stringResource(CoreR.string.runtime_minutes_left, remainingMinutes)
                } else {
                    null
                }
            }
            else -> formatRuntime(item.runtimeTicks)
        }

    Box(
        modifier = modifier.fillMaxWidth().height(HeaderRailHeight),
        contentAlignment = Alignment.Center,
    ) {
        if (text != null) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                maxLines = 1,
            )
        }
    }
}

/** "2h 6m" for an hour or more, "48m" otherwise. */
@Composable
fun formatRuntime(runtimeTicks: Long): String? {
    val minutes = (runtimeTicks / 600_000_000).toInt()
    if (minutes <= 0) return null
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours > 0 && rest > 0 -> stringResource(CoreR.string.hero_runtime_hours, hours, rest)
        hours > 0 -> stringResource(CoreR.string.hero_runtime_hours_only, hours)
        else -> stringResource(CoreR.string.hero_runtime_minutes, minutes)
    }
}
