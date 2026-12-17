package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidItemPerson
import dev.hdytrfli.onigiri.ui.theme.Yellow
import dev.hdytrfli.onigiri.ui.theme.spacings

private val InfoRowsResizeSpec =
    spring<IntSize>(
        dampingRatio = 0.8f,
        stiffness = 380f,
        visibilityThreshold = IntSize.VisibilityThreshold,
    )

@Composable
fun InfoText(
    genres: List<String>,
    director: FindroidItemPerson?,
    writers: List<FindroidItemPerson>,
    modifier: Modifier = Modifier,
) {
    val genresLabel = stringResource(CoreR.string.genres)
    val directorLabel = stringResource(CoreR.string.director)
    val writersLabel = stringResource(CoreR.string.writers)

    // Rows can stream in after the main item (director/writers); animating the column's size keeps
    // the sections below from snapping to their new position.
    Column(
        modifier = modifier.animateContentSize(animationSpec = InfoRowsResizeSpec),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        genres
            .filter { it.isNotBlank() }
            .distinct()
            .forEachIndexed { index, genre ->
                InfoRow(label = if (index == 0) genresLabel else "", value = genre)
            }
        director?.let { InfoRow(label = directorLabel, value = it.name) }
        // A film can credit a dozen writers; show the first and count the rest so the row stays
        // one line tall.
        if (writers.isNotEmpty()) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = writersLabel,
                    modifier = Modifier.width(LabelWidth),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = writers.first().name,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (writers.size > 1) {
                        Spacer(modifier = Modifier.width(MaterialTheme.spacings.small))
                        MoreCountBadge(more = writers.size - 1)
                    }
                }
            }
        }
    }
}

private val LabelWidth = 150.dp

/** Generic label/value metadata rows, shared by every detail page. */
@Composable
fun InfoRows(rows: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.animateContentSize(animationSpec = InfoRowsResizeSpec),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        rows.forEach { (label, value) ->
            if (value.isNotBlank()) {
                InfoRow(label = label, value = value)
            }
        }
    }
}

/** Rating row using the same star + value treatment as the detail header badges. */
@Composable
fun InfoRatingRow(
    label: String,
    rating: Float,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(MaterialTheme.spacings.medium))
        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(CoreR.drawable.ic_star),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = Yellow,
            )
            Text(
                text = "%.1f".format(java.util.Locale.getDefault(), rating),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(MaterialTheme.spacings.medium))
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
