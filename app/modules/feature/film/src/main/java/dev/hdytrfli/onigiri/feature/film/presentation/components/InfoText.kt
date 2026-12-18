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
import androidx.compose.foundation.layout.widthIn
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
import java.util.Locale

private val InfoRowsResizeSpec =
    spring<IntSize>(
        dampingRatio = 0.8f,
        stiffness = 380f,
        visibilityThreshold = IntSize.VisibilityThreshold,
    )

/** Keep the short info list phone-sized on wide screens so keys and values stay close. */
private val ShortInfoListMaxWidth = 420.dp

@Composable
fun InfoText(
    directors: List<FindroidItemPerson>,
    writers: List<FindroidItemPerson>,
    studios: List<String>,
    originalLanguage: String?,
    modifier: Modifier = Modifier,
) {
    val directorNames = directors.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct()
    val writerNames = writers.map { it.name.trim() }.filter { it.isNotEmpty() }.distinct()
    val studioNames = studios.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val rows = buildList {
        if (directorNames.isNotEmpty()) {
            add(stringResource(CoreR.string.director) to directorNames)
        }
        if (writerNames.isNotEmpty()) {
            add(stringResource(CoreR.string.writers) to writerNames)
        }
        if (studioNames.isNotEmpty()) {
            add(stringResource(CoreR.string.media_info_studio) to studioNames)
        }
        languageDisplayName(originalLanguage)?.let {
            add(stringResource(CoreR.string.media_info_original_language) to listOf(it))
        }
    }
    if (rows.isEmpty()) return

    // Rows can stream in after the main item (director/writers); animating the column's size keeps
    // the sections below from snapping to their new position.
    Column(
        modifier =
            modifier.widthIn(max = ShortInfoListMaxWidth).animateContentSize(InfoRowsResizeSpec),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
    ) {
        rows.forEach { (label, values) -> ShortInfoRow(label = label, values = values) }
    }
}

@Composable
private fun ShortInfoRow(
    label: String,
    values: List<String>,
) {
    val more = (values.size - 1).coerceAtLeast(0)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = values.first(),
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (more > 0) {
                Spacer(modifier = Modifier.width(MaterialTheme.spacings.small))
                MoreCountBadge(more = more)
            }
        }
    }
}

internal fun languageDisplayName(code: String?): String? {
    if (code.isNullOrBlank() || code.equals("und", ignoreCase = true)) return null
    val name = Locale.forLanguageTag(code).displayLanguage
    return if (name.isBlank() || name.equals(code, ignoreCase = true)) code else name
}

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
                text = "%.1f".format(Locale.getDefault(), rating),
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
