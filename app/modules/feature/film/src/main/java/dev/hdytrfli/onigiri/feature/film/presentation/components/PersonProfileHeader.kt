package dev.hdytrfli.onigiri.feature.film.presentation.components

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.FindroidPerson
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonLineShape
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.components.skeletonBackdrop
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalBackdropRatios
import dev.hdytrfli.onigiri.ui.utils.parallaxLayoutModifier
import dev.hdytrfli.onigiri.ui.utils.pullOverscrollHeight

private const val WideLayoutBreakpointDp = 600

/** Optional credit counts shown as the person header's badge row. */
data class PersonCreditStats(
    val movies: Int? = null,
    val shows: Int? = null,
    val episodes: Int? = null,
    val books: Int? = null,
    val audiobooks: Int? = null,
)

/**
 * A deliberately plain person header, using the same backdrop/title/facts/badges language as the
 * movie and show detail pages. There is no portrait card, glass fact grid or stats strip: the
 * backdrop is the hero, the name is the title, life dates/birthplace form the metadata line and
 * credit counts use the standard badge row.
 */
@Composable
fun PersonProfileHeader(
    person: FindroidPerson,
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = MaterialTheme.spacings.gutter),
    creditStats: PersonCreditStats? = null,
    isAuthor: Boolean = false,
    scrollState: ScrollState? = null,
    wideLayout: Boolean? = null,
) {
    val configuration = LocalConfiguration.current
    val wide = wideLayout ?: (configuration.screenWidthDp >= WideLayoutBreakpointDp)
    val backgroundColor = MaterialTheme.colorScheme.background
    val headerHeight =
        configuration.screenHeightDp.dp * LocalBackdropRatios.current.heightFraction()
    val heroUri = person.images.backdrop ?: person.images.primary
    val heroBlurHash =
        if (person.images.backdrop != null) {
            person.images.backdropBlurHash
        } else {
            person.images.primaryBlurHash
        }
    val facts = personFactsLine(person)
    val factBadges = creditBadges(creditStats, isAuthor)

    Box(modifier = modifier.fillMaxWidth().pullOverscrollHeight(headerHeight).clipToBounds()) {
        Box(modifier = Modifier.fillMaxSize().backdropScrim(backgroundColor, wide)) {
            PersonBackdropImage(
                uri = heroUri,
                blurHash = heroBlurHash,
                scrollState = scrollState,
            )
        }
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .padding(top = topPadding)
                    .padding(contentPadding)
                    .padding(bottom = MaterialTheme.spacings.default),
            contentAlignment = if (wide) Alignment.BottomStart else Alignment.BottomCenter,
        ) {
            Column(
                horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally
            ) {
                ItemTitle(
                    title = person.name,
                    logoUri = person.images.logo,
                    alignStart = wide,
                )
                if (facts.isNotBlank()) {
                    Spacer(Modifier.height(MaterialTheme.spacings.small))
                    Text(
                        text = facts,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    )
                }
                if (factBadges.isNotEmpty()) {
                    Spacer(Modifier.height(MaterialTheme.spacings.small))
                    DetailBadgeRow(labels = factBadges)
                }
            }
        }
    }
}

/** Matching flat silhouette for [PersonProfileHeader]. */
@Composable
fun PersonProfileSkeleton(
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = MaterialTheme.spacings.gutter),
    wideLayout: Boolean? = null,
) {
    val configuration = LocalConfiguration.current
    val wide = wideLayout ?: (configuration.screenWidthDp >= WideLayoutBreakpointDp)
    val skeleton = rememberSkeletonStyle()
    val headerHeight =
        configuration.screenHeightDp.dp * LocalBackdropRatios.current.heightFraction()

    Box(modifier = modifier.fillMaxWidth().pullOverscrollHeight(headerHeight).clipToBounds()) {
        Box(modifier = Modifier.fillMaxSize().skeletonBackdrop(skeleton))
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .padding(top = topPadding)
                    .padding(contentPadding)
                    .padding(bottom = MaterialTheme.spacings.default),
            contentAlignment = if (wide) Alignment.BottomStart else Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier.width(if (wide) 340.dp else 260.dp),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                horizontalAlignment = if (wide) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth(0.9f).height(34.dp),
                    style = skeleton,
                )
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth(0.55f).height(14.dp),
                    style = skeleton,
                    shape = SkeletonLineShape,
                )
                SkeletonBox(
                    modifier = Modifier.fillMaxWidth(0.7f).height(24.dp),
                    style = skeleton,
                    shape = MaterialTheme.shapes.large,
                )
            }
        }
    }
}

@Composable
private fun PersonBackdropImage(uri: Uri?, blurHash: String?, scrollState: ScrollState?) {
    val background = MaterialTheme.colorScheme.background
    if (uri == null) {
        Box(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)
        )
        return
    }
    val context = LocalContext.current
    val model =
        remember(context, uri) {
            ImageRequest.Builder(context)
                .data(resolvePersonImageUri(context, uri))
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
        }
    val placeholder =
        rememberBlurHashPainter(
            hash = blurHash,
            width = BLUR_HASH_LANDSCAPE_WIDTH,
            height = BLUR_HASH_LANDSCAPE_HEIGHT,
        )
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        placeholder = placeholder ?: ColorPainter(background),
        modifier =
            if (scrollState != null) {
                Modifier.fillMaxSize().parallaxLayoutModifier(scrollState, rate = 2)
            } else {
                Modifier.fillMaxSize()
            },
    )
}

@Composable
private fun personFactsLine(person: FindroidPerson): String {
    val bornYear = person.birthDate?.year
    val diedYear = person.deathDate?.year
    val bornLabel = stringResource(CoreR.string.person_fact_born)
    val diedLabel = stringResource(CoreR.string.person_fact_died)
    val lifeYears =
        when {
            bornYear != null && diedYear != null -> "$bornYear – $diedYear"
            bornYear != null -> "$bornLabel $bornYear"
            diedYear != null -> "$diedLabel $diedYear"
            else -> null
        }
    return listOfNotNull(lifeYears, person.birthPlace?.takeIf { it.isNotBlank() })
        .joinToString(" • ")
}

@Composable
private fun creditBadges(stats: PersonCreditStats?, isAuthor: Boolean): List<String> {
    if (stats == null) return emptyList()
    val entries =
        listOfNotNull(
            stats.movies
                ?.takeIf { it > 0 }
                ?.let { count -> count to stringResource(CoreR.string.person_credits_movies) },
            stats.shows
                ?.takeIf { it > 0 }
                ?.let { count -> count to stringResource(CoreR.string.person_credits_shows) },
            stats.episodes
                ?.takeIf { it > 0 }
                ?.let { count -> count to stringResource(CoreR.string.person_credits_episodes) },
            stats.books
                ?.takeIf { it > 0 }
                ?.let { count -> count to stringResource(CoreR.string.person_credits_books) },
            stats.audiobooks
                ?.takeIf { it > 0 }
                ?.let { count -> count to stringResource(CoreR.string.person_credits_audiobooks) },
        )
    val ordered =
        if (isAuthor) {
            entries.filter { it.second in literatureLabels() } +
                entries.filterNot { it.second in literatureLabels() }
        } else {
            entries
        }
    return ordered.take(3).map { (count, label) -> "$count $label" }
}

@Composable
private fun literatureLabels(): Set<String> =
    setOf(
        stringResource(CoreR.string.person_credits_books),
        stringResource(CoreR.string.person_credits_audiobooks),
    )

private fun resolvePersonImageUri(context: Context, uri: Uri): Uri =
    if (uri.scheme == null) {
        Uri.Builder()
            .appendEncodedPath(context.filesDir.path)
            .appendEncodedPath(uri.path.orEmpty())
            .build()
    } else {
        uri
    }
