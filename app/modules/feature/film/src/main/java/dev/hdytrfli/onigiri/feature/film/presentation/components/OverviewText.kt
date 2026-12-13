package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.hdytrfli.onigiri.ui.preview.dummyMovie
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme

/**
 * Overview copy that shows [maxCollapsedLines] lines, expands to at most [maxExpandedLines] lines
 * with an animated height, and scrolls inside that expanded box when there is more text.
 */
@Composable
fun OverviewText(
    text: String,
    modifier: Modifier = Modifier,
    maxCollapsedLines: Int = Int.MAX_VALUE,
    maxExpandedLines: Int? = null,
) {
    var isExpandable by remember { mutableStateOf(false) }
    var isExpanded by remember { mutableStateOf(false) }

    val expandedLines =
        maxExpandedLines
            ?: if (
                androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp >= 600
            )
                8
            else 6
    val typography = MaterialTheme.typography.bodyMedium
    val expandedHeight =
        with(LocalDensity.current) { (typography.fontSize * 1.3f * expandedLines).toDp() }

    Box(
        modifier =
            modifier
                .then(
                    if (isExpandable) Modifier.clickable { isExpanded = !isExpanded } else Modifier
                )
                .animateContentSize()
                .then(
                    if (isExpanded) {
                        Modifier.heightIn(max = expandedHeight)
                            .verticalScroll(rememberScrollState())
                    } else {
                        Modifier
                    }
                )
    ) {
        Text(
            text = text,
            overflow = if (isExpanded) TextOverflow.Clip else TextOverflow.Ellipsis,
            maxLines = if (isExpanded) Int.MAX_VALUE else maxCollapsedLines,
            onTextLayout = { result -> if (!isExpanded) isExpandable = result.hasVisualOverflow },
            style = typography,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
@Preview(showBackground = true)
private fun OverviewTextPreview() {
    FindroidTheme { OverviewText(text = dummyMovie.overview, maxCollapsedLines = 3) }
}
