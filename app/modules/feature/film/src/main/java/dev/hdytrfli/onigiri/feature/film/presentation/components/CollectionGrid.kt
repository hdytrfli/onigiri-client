package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.hdytrfli.onigiri.feature.film.presentation.collection.CollectionAction
import dev.hdytrfli.onigiri.feature.film.presentation.library.ListDisplayField
import dev.hdytrfli.onigiri.models.CollectionSection
import dev.hdytrfli.onigiri.models.FindroidEpisode
import dev.hdytrfli.onigiri.models.FindroidMusicFavorite
import dev.hdytrfli.onigiri.models.MusicFavoriteKind
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalGridGap
import dev.hdytrfli.onigiri.ui.utils.gridColumns

/**
 * A poster grid of titled [sections]. The titles are [section] items, so they scroll with the
 * content like every other section title in the app. [innerPadding] is layout padding around the
 * grid; [contentPadding] is the scroll inset, owned by the caller, so each page decides where the
 * grid starts below the floating header and how far it sits inside the safe area.
 */
@Composable
fun CollectionGrid(
    sections: List<CollectionSection>,
    contentPadding: PaddingValues,
    onAction: (CollectionAction) -> Unit,
    displayFields: Set<ListDisplayField> = emptySet(),
    musicFavoriteContent: (@Composable (FindroidMusicFavorite) -> Unit)? = null,
) {
    // asString() is composable but the grid's content lambda is not, so every title
    // is resolved before the grid starts.
    val titles = sections.map { it.name.asString() }

    // One grid serves both tile shapes: a row fits posterColumns posters or thumbnailColumns
    // episode thumbnails, so the grid takes the least common multiple of the two as its column
    // count and every item spans the cells its shape needs.
    val posterColumns = gridColumns(GridSize.POSTER)
    val thumbnailColumns = gridColumns(GridSize.THUMBNAIL)
    val columns = leastCommonMultiple(posterColumns, thumbnailColumns)
    val posterSpan = columns / posterColumns
    val episodeSpan = columns / thumbnailColumns

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(LocalGridGap.current),
        verticalArrangement = Arrangement.spacedBy(LocalGridGap.current),
    ) {
        sections.forEachIndexed { index, section ->
            section(title = titles[index]) {
                itemsIndexed(
                    items = section.items,
                    key = { index, item -> "${item.id}-$index" },
                    span = { _, item ->
                        when {
                            item is FindroidMusicFavorite && item.kind == MusicFavoriteKind.Song ->
                                GridItemSpan(columns)
                            item is FindroidEpisode -> GridItemSpan(episodeSpan)
                            else -> GridItemSpan(posterSpan)
                        }
                    },
                ) { _, item ->
                    if (item is FindroidMusicFavorite && musicFavoriteContent != null) {
                        musicFavoriteContent(item)
                    } else {
                        ItemCard(
                            item = item,
                            direction =
                                if (item is FindroidEpisode) {
                                    Direction.HORIZONTAL
                                } else {
                                    Direction.VERTICAL
                                },
                            onClick = { onAction(CollectionAction.OnItemClick(item)) },
                            modifier = Modifier.animateItem(),
                            fillWidth = true,
                            showYear = ListDisplayField.Year in displayFields,
                            showCommunityRating = ListDisplayField.CommunityRating in displayFields,
                            showAgeRating = ListDisplayField.AgeRating in displayFields,
                        )
                    }
                }
            }
        }
    }
}

/** The least common multiple of two column counts, merging a poster and a thumbnail grid. */
private fun leastCommonMultiple(a: Int, b: Int): Int {
    fun greatestCommonDivisor(x: Int, y: Int): Int =
        if (y == 0) x else greatestCommonDivisor(y, x % y)

    return a / greatestCommonDivisor(a, b) * b
}
