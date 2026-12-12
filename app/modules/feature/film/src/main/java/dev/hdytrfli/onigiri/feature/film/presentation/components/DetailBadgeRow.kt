package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.ui.theme.Yellow
import dev.hdytrfli.onigiri.ui.theme.spacings

/** Badge row shared by every detail header: up to three genres, age rating and community rating. */
@Composable
fun DetailBadgeRow(
    labels: List<String>,
    modifier: Modifier = Modifier,
    ageRating: String? = null,
    rating: Float? = null,
) {
    // Even an unrated item gets a badge: an empty row makes headers look unfinished.

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.take(3).forEach { GenreBadge(genre = it) }
        if (!ageRating.isNullOrBlank()) {
            AgeRatingBadge(rating = ageRating)
        }
        if (rating == null && ageRating.isNullOrBlank()) {
            GenreBadge(genre = stringResource(CoreR.string.not_rated))
        }
        if (rating != null) {
            Icon(
                painter = painterResource(CoreR.drawable.ic_star),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = Yellow,
            )
            Text(
                text = "%.1f".format(rating),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            )
        }
    }
}
