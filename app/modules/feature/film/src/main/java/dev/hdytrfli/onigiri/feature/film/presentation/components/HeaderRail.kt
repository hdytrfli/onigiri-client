package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.ui.utils.HeaderRailHeight

/**
 * The rail under the actions of a detail header, matching where the home hero draws its page dots.
 * Detail pages have one backdrop today, so they show a single dot; the count can grow later.
 */
@Composable
fun HeaderRail(modifier: Modifier = Modifier, count: Int = 1) {
    if (count <= 0) return
    val color = MaterialTheme.colorScheme.onBackground
    Box(
        modifier = modifier.height(HeaderRailHeight),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(count) { index ->
                val selected = index == 0
                Box(
                    modifier =
                        Modifier.then(
                                if (selected && count > 1) {
                                    Modifier.width(18.dp).height(8.dp)
                                } else {
                                    Modifier.size(8.dp)
                                }
                            )
                            .clip(CircleShape)
                            .background(if (selected) color else color.copy(alpha = 0.35f))
                )
            }
        }
    }
}

/** "1 hour 21 minutes", "2 hours" or "59 minutes". */
@Composable
fun formatDuration(runtimeTicks: Long): String? {
    val minutes = (runtimeTicks / 600_000_000).toInt()
    if (minutes <= 0) return null
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours > 0 && rest > 0 ->
            if (hours == 1) {
                stringResource(CoreR.string.duration_hour_minutes, rest)
            } else {
                stringResource(CoreR.string.duration_hours_minutes, hours, rest)
            }
        hours > 0 ->
            if (hours == 1) {
                stringResource(CoreR.string.duration_hour)
            } else {
                stringResource(CoreR.string.duration_hours, hours)
            }
        else ->
            if (minutes == 1) {
                stringResource(CoreR.string.duration_minute)
            } else {
                stringResource(CoreR.string.duration_minutes, minutes)
            }
    }
}
