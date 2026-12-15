package dev.hdytrfli.onigiri.presentation.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.R
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.ui.components.AppButtonSize
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.LocalRootPageContentInset
import dev.hdytrfli.onigiri.ui.components.PageTopBar
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.theme.Dimens
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.plus
import dev.hdytrfli.onigiri.ui.utils.pressScale
import org.readium.r2.shared.publication.Link

/** One table-of-contents entry, keeping its original Readium link for navigation. */
data class ReaderChapter(
    val title: String,
    val link: Link,
    val depth: Int = 0,
)

fun List<Link>.toReaderChapters(depth: Int = 0): List<ReaderChapter> = flatMap { link ->
    listOf(
        ReaderChapter(
            title = link.title?.takeIf { it.isNotBlank() } ?: link.href.toString(),
            link = link,
            depth = depth,
        )
    ) + link.children.toReaderChapters(depth + 1)
}

/** The reader's full-screen Contents page, matching the Reader settings page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderTocScreen(
    chapters: List<ReaderChapter>,
    onBack: () -> Unit,
    onChapterClick: (ReaderChapter) -> Unit,
) {
    val contentPadding = PaddingValues(all = MaterialTheme.spacings.gutter)
    val hasChildren =
        remember(chapters) {
            BooleanArray(chapters.size) { index ->
                index + 1 < chapters.size && chapters[index + 1].depth > chapters[index].depth
            }
        }
    val ancestors =
        remember(chapters) {
            val result = Array(chapters.size) { emptyList<Int>() }
            val stack = ArrayDeque<Int>()
            chapters.indices.forEach { index ->
                val depth = chapters[index].depth
                while (stack.isNotEmpty() && chapters[stack.last()].depth >= depth) {
                    stack.removeLast()
                }
                result[index] = stack.toList()
                stack.addLast(index)
            }
            result
        }
    var collapsed by remember(chapters) { mutableStateOf(emptySet<Int>()) }
    val hidden =
        remember(ancestors, collapsed) {
            BooleanArray(chapters.size) { index ->
                ancestors[index].any { ancestor -> ancestor in collapsed }
            }
        }

    TopBarPageShell(
        topBar = {
            PageTopBar(
                title = stringResource(R.string.reader_contents_title),
                onBack = onBack,
            )
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                contentPadding + PaddingValues(top = LocalRootPageContentInset.current),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (chapters.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.reader_contents_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item {
                    Card(
                        modifier = Modifier.widthIn(max = Dimens.contentMaxWidth).appearOnLoad(0),
                        colors =
                            CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer
                            ),
                    ) {
                        chapters.forEachIndexed { index, chapter ->
                            val expanded = index !in collapsed
                            AnimatedVisibility(
                                visible = !hidden[index],
                                enter =
                                    expandVertically(animationSpec = AppMotion.defaultSpatial()) +
                                        fadeIn(AppMotion.fadeIn),
                                exit =
                                    shrinkVertically(animationSpec = AppMotion.fastSpatial()) +
                                        fadeOut(AppMotion.fadeOut),
                            ) {
                                Column {
                                    ReaderChapterRow(
                                        chapter = chapter,
                                        hasChildren = hasChildren[index],
                                        expanded = expanded,
                                        onClick = { onChapterClick(chapter) },
                                        onToggle = {
                                            collapsed =
                                                if (expanded) collapsed + index
                                                else collapsed - index
                                        },
                                    )
                                    if (index < chapters.lastIndex) {
                                        HorizontalDivider(
                                            color = DividerDefaults.color.copy(alpha = 0.2f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderChapterRow(
    chapter: ReaderChapter,
    hasChildren: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
    onToggle: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val rotation by
        animateFloatAsState(
            targetValue = if (expanded) 90f else 0f,
            animationSpec = AppMotion.fastSpatial(),
            label = "toc-chevron-rotation",
        )
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .pressScale(interactionSource, pressedScale = 0.985f)
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                )
                .padding(
                    start = MaterialTheme.spacings.medium + (chapter.depth * 16).dp,
                    top = MaterialTheme.spacings.medium,
                    end = MaterialTheme.spacings.small,
                    bottom = MaterialTheme.spacings.medium,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = chapter.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (hasChildren) {
            AppIconButton(
                onClick = onToggle,
                size = AppButtonSize.Decorator,
                variant = AppButtonVariant.Ghost,
            ) {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_lucide_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = rotation },
                )
            }
        }
    }
}
