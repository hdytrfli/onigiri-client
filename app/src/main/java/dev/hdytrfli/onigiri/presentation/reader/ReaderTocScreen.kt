package dev.hdytrfli.onigiri.presentation.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.R
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.AppSheetScaffold
import dev.hdytrfli.onigiri.ui.components.LocalSheetOptionRow
import dev.hdytrfli.onigiri.ui.components.SheetGroup
import dev.hdytrfli.onigiri.ui.theme.actionLabel
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.pressHighlight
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

/** A nested table-of-contents entry; [index] points into the flattened chapter list. */
private class TocNode(
    val index: Int,
    val chapter: ReaderChapter,
    val children: List<TocNode>,
)

private fun buildTocTree(chapters: List<ReaderChapter>): List<TocNode> {
    fun parse(start: Int, parentDepth: Int): Pair<List<TocNode>, Int> {
        val nodes = mutableListOf<TocNode>()
        var index = start
        while (index < chapters.size && chapters[index].depth > parentDepth) {
            val nodeIndex = index
            val (children, next) = parse(index + 1, chapters[nodeIndex].depth)
            nodes.add(TocNode(nodeIndex, chapters[nodeIndex], children))
            index = next
        }
        return nodes to index
    }
    return parse(0, -1).first
}

/**
 * The reader's Contents sheet, built on the overflow sheet's language: one flat overflow-sheet list
 * per hierarchy level. Tapping a chapter with children opens the next level in a fresh sheet, and
 * the bottom Primary button steps back (or closes the sheet at the root), so deep books never
 * depend on deep indentation.
 */
@Composable
fun ReaderTocScreen(
    chapters: List<ReaderChapter>,
    onBack: () -> Unit,
    onChapterClick: (ReaderChapter) -> Unit,
    pageNumbers: List<Int?> = emptyList(),
    bookTitle: String = "",
) {
    val roots = remember(chapters) { buildTocTree(chapters) }
    var path by remember(chapters) { mutableStateOf(emptyList<TocNode>()) }
    val current = path.lastOrNull()

    AppSheetScaffold(
        title =
            current?.chapter?.title ?: stringResource(R.string.reader_contents_title),
        description = bookTitle.takeIf { it.isNotBlank() },
        onDismissRequest = onBack,
        scrollable = true,
        footer = {
            AppButton(
                onClick = {
                    if (path.isEmpty()) onBack() else path = path.dropLast(1)
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            ) {
                Text(
                    text =
                        stringResource(
                            if (path.isEmpty()) {
                                CoreR.string.close
                            } else {
                                R.string.reader_contents_back
                            }
                        )
                )
            }
        },
    ) {
        CompositionLocalProvider(LocalSheetOptionRow provides true) {
            AnimatedContent(
                targetState = current,
                transitionSpec = {
                    fadeIn(AppMotion.fadeIn) togetherWith fadeOut(AppMotion.fadeOut)
                },
                label = "tocLevel",
            ) { level ->
                val entries = level?.children ?: roots
                val groupLabel =
                    if (level == null || level.chapter.depth == 0) {
                        stringResource(R.string.reader_contents_chapters)
                    } else {
                        stringResource(R.string.reader_contents_sections)
                    }
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (entries.isEmpty()) {
                        Text(
                            text = stringResource(R.string.reader_contents_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier =
                                Modifier.padding(
                                    horizontal = 24.dp,
                                    vertical = 16.dp,
                                ),
                        )
                    } else {
                        SheetGroup(label = groupLabel) {
                            entries.forEach { node ->
                                TocSheetRow(
                                    node = node,
                                    page = pageNumbers.getOrNull(node.index),
                                    onClick = {
                                        if (node.children.isEmpty()) {
                                            onChapterClick(node.chapter)
                                        } else {
                                            path = path + node
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TocSheetRow(
    node: TocNode,
    page: Int?,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hasChildren = node.children.isNotEmpty()
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 56.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .pressHighlight(interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = node.chapter.title,
            style = MaterialTheme.typography.actionLabel,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (page != null) {
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.reader_contents_page, page),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        if (hasChildren) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                painter = painterResource(CoreR.drawable.ic_lucide_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(AppIconSize),
            )
        }
    }
}
