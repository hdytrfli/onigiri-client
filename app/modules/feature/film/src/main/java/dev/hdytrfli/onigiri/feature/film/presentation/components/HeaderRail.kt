package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.hdytrfli.onigiri.core.R as CoreR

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
