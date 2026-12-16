package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import dev.hdytrfli.onigiri.ui.preview.dummyMovie
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme

// Same spring values as AppMotion.defaultSpatial(), with the visibility threshold that
// animateContentSize needs to settle cleanly on IntSize changes.
private val OverviewResizeSpec =
    spring<IntSize>(
        dampingRatio = 0.8f,
        stiffness = 380f,
        visibilityThreshold = IntSize.VisibilityThreshold,
    )

/**
 * Overview copy that shows [maxCollapsedLines] lines and expands when clicked. By default the
 * expanded view grows to the full text; pass [maxExpandedLines] to cap it (the player does this) -
 * a shorter overview still only grows to the lines it actually needs, and longer text scrolls
 * inside the cap.
 */
@Composable
fun OverviewText(
    text: String,
    modifier: Modifier = Modifier,
    maxCollapsedLines: Int = Int.MAX_VALUE,
    maxExpandedLines: Int? = null,
) {
    var isExpandable by remember(text) { mutableStateOf(false) }
    var isExpanded by remember(text) { mutableStateOf(false) }
    var fullLineCount by remember(text) { mutableIntStateOf(0) }

    val typography = MaterialTheme.typography.bodyMedium
    val lineHeightDp =
        with(LocalDensity.current) {
            val styleLineHeight = typography.lineHeight
            val lineHeight =
                if (styleLineHeight.value > 0f) styleLineHeight else typography.fontSize * 1.3f
            lineHeight.toDp()
        }
    val limit = maxExpandedLines
    val cappedLines = limit?.let { max ->
        if (fullLineCount > 0) minOf(fullLineCount, max) else max
    }
    val needsInnerScroll = limit != null && (fullLineCount == 0 || fullLineCount > limit)
    val scrollState = rememberScrollState()
    val interactionSource = remember { MutableInteractionSource() }
    LaunchedEffect(isExpanded) { if (!isExpanded) scrollState.scrollTo(0) }

    Box(
        modifier =
            modifier
                .then(
                    if (isExpandable) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) {
                            isExpanded = !isExpanded
                        }
                    } else {
                        Modifier
                    }
                )
                .animateContentSize(animationSpec = OverviewResizeSpec)
                .then(
                    if (isExpanded && cappedLines != null) {
                        Modifier.heightIn(max = lineHeightDp * cappedLines)
                            .then(
                                if (needsInnerScroll) Modifier.verticalScroll(scrollState)
                                else Modifier
                            )
                    } else {
                        Modifier
                    }
                )
    ) {
        Text(
            text = text,
            overflow = if (isExpanded) TextOverflow.Clip else TextOverflow.Ellipsis,
            maxLines = if (isExpanded) Int.MAX_VALUE else maxCollapsedLines,
            onTextLayout = { result ->
                if (isExpanded) fullLineCount = result.lineCount
                else isExpandable = result.hasVisualOverflow
            },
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
