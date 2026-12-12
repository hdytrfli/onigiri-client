package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowSizeClass
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.R as FilmR
import dev.hdytrfli.onigiri.feature.film.presentation.components.Direction
import dev.hdytrfli.onigiri.feature.film.presentation.components.FullPageError
import dev.hdytrfli.onigiri.feature.film.presentation.components.GridRows
import dev.hdytrfli.onigiri.feature.film.presentation.components.ItemCard
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.feature.film.presentation.person.PersonAction
import dev.hdytrfli.onigiri.feature.film.presentation.person.PersonState
import dev.hdytrfli.onigiri.feature.film.presentation.person.PersonViewModel
import dev.hdytrfli.onigiri.models.FindroidItem
import dev.hdytrfli.onigiri.models.FindroidPerson
import dev.hdytrfli.onigiri.models.FindroidVideo
import dev.hdytrfli.onigiri.ui.components.AppLoadingIndicator
import dev.hdytrfli.onigiri.ui.components.OfflineModeReload
import dev.hdytrfli.onigiri.ui.components.PageTopBar
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.preview.dummyMovies
import dev.hdytrfli.onigiri.ui.preview.dummyPersonDetail
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.GridSize
import dev.hdytrfli.onigiri.ui.utils.LocalPlaybackLauncher
import dev.hdytrfli.onigiri.ui.utils.gridColumns
import dev.hdytrfli.onigiri.ui.utils.rememberSafePadding
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.UUID
import org.jellyfin.sdk.model.api.BaseItemKind

@Composable
fun PersonScreen(
    personId: UUID,
    isAuthor: Boolean = false,
    navigateBack: () -> Unit,
    navigateHome: () -> Unit,
    navigateToItem: (item: FindroidItem) -> Unit,
    viewModel: PersonViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(true) { viewModel.loadPerson(personId) }
    OfflineModeReload { viewModel.loadPerson(personId) }

    PersonScreenLayout(
        state = state,
        isAuthor = isAuthor,
        onAction = { action ->
            when (action) {
                is PersonAction.NavigateBack -> navigateBack()
                is PersonAction.NavigateHome -> navigateHome()
                is PersonAction.NavigateToItem -> navigateToItem(action.item)
            }
        },
        onRetry = { viewModel.loadPerson(personId) },
    )
}

@Composable
private fun PersonScreenLayout(
    state: PersonState,
    isAuthor: Boolean = false,
    onAction: (PersonAction) -> Unit,
    onRetry: () -> Unit = {},
) {
    val safePadding = rememberSafePadding()
    val windowSizeClass = currentWindowAdaptiveInfo().windowSizeClass

    val paddingStart = safePadding.start + MaterialTheme.spacings.gutter
    // Home-style spine: status bar, 8dp, the floating action bar, 8dp, then content - the same
    // header gap RootPage uses, since PageTopBar floats at the top just like a header.
    val paddingTop =
        safePadding.top + MaterialTheme.spacings.gutter + 48.dp + MaterialTheme.spacings.gutter
    val paddingEnd = safePadding.end + MaterialTheme.spacings.gutter
    val paddingBottom = safePadding.bottom + MaterialTheme.spacings.gutter

    val itemsPadding = PaddingValues(start = paddingStart, end = paddingEnd)
    val playbackLauncher = LocalPlaybackLauncher.current
    // Trailers and music videos have no detail page: open them straight in the player instead.
    val openItem: (FindroidItem) -> Unit = { item ->
        if (item is FindroidVideo) {
            playbackLauncher.launch(
                item.id,
                item.kind ?: BaseItemKind.VIDEO,
                startFromBeginning = false,
            )
        } else {
            onAction(PersonAction.NavigateToItem(item))
        }
    }

    TopBarPageShell(
        topBar = {
            PageTopBar(
                title =
                    stringResource(
                        if (isAuthor) {
                            FilmR.string.author_title
                        } else {
                            CoreR.string.cast_amp_crew
                        }
                    ),
                onBack = { onAction(PersonAction.NavigateBack) },
            )
        }
    ) {
        state.person?.let { person ->
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(paddingTop))
                when {
                    windowSizeClass.isWidthAtLeastBreakpoint(
                        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND
                    ) -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(itemsPadding),
                            horizontalArrangement =
                                Arrangement.spacedBy(MaterialTheme.spacings.default),
                        ) {
                            PersonImage(person)
                            Column(
                                verticalArrangement =
                                    Arrangement.spacedBy(MaterialTheme.spacings.medium)
                            ) {
                                Text(
                                    text = person.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                )
                                PersonLifeDetails(person)
                                if (person.overview.isNotBlank()) {
                                    OverviewText(text = person.overview, maxCollapsedLines = 12)
                                }
                            }
                        }
                    }
                    else -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(itemsPadding),
                            verticalArrangement =
                                Arrangement.spacedBy(MaterialTheme.spacings.medium),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PersonImage(person)
                            Text(
                                text = person.name,
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            PersonLifeDetails(person)
                            if (person.overview.isNotBlank()) {
                                OverviewText(text = person.overview, maxCollapsedLines = 4)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(MaterialTheme.spacings.default))

                Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.default)) {
                    PersonSection(
                        title = stringResource(CoreR.string.movies_label),
                        items = state.starredInMovies,
                        thumbnail = false,
                        itemsPadding = itemsPadding,
                        onItemClick = openItem,
                    )
                    PersonSection(
                        title = stringResource(CoreR.string.shows_label),
                        items = state.starredInShows,
                        thumbnail = false,
                        itemsPadding = itemsPadding,
                        onItemClick = openItem,
                    )
                    PersonSection(
                        title = stringResource(CoreR.string.episodes_label),
                        items = state.starredInEpisodes,
                        thumbnail = true,
                        itemsPadding = itemsPadding,
                        onItemClick = openItem,
                    )
                    PersonSection(
                        title = stringResource(CoreR.string.trailers_label),
                        items = state.starredInTrailers,
                        thumbnail = true,
                        itemsPadding = itemsPadding,
                        onItemClick = openItem,
                    )
                    PersonSection(
                        title = stringResource(CoreR.string.music_videos_label),
                        items = state.starredInMusicVideos,
                        thumbnail = true,
                        itemsPadding = itemsPadding,
                        onItemClick = openItem,
                    )
                    PersonSection(
                        title = stringResource(CoreR.string.audiobooks_label),
                        items = state.audiobooks,
                        thumbnail = false,
                        itemsPadding = itemsPadding,
                        onItemClick = openItem,
                    )
                    PersonSection(
                        title = stringResource(CoreR.string.books_label),
                        items = state.books,
                        thumbnail = false,
                        itemsPadding = itemsPadding,
                        onItemClick = openItem,
                    )
                }

                Spacer(Modifier.height(paddingBottom))
            }
        }
            ?: run {
                val error = state.error
                if (error != null) {
                    FullPageError(onRefresh = onRetry, isRefreshing = false, error = error)
                } else {
                    AppLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }
            }
    }
}

@Composable
private fun PersonSection(
    title: String,
    items: List<FindroidItem>,
    thumbnail: Boolean,
    itemsPadding: PaddingValues,
    onItemClick: (FindroidItem) -> Unit,
) {
    if (items.isEmpty()) return
    Column {
        Text(
            text = title,
            modifier = Modifier.padding(itemsPadding),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacings.extraSmall))
        GridRows(
            items = items,
            columns = gridColumns(if (thumbnail) GridSize.THUMBNAIL else GridSize.POSTER),
            modifier = Modifier.padding(itemsPadding),
        ) { item ->
            ItemCard(
                item = item,
                direction = Direction.VERTICAL,
                onClick = { onItemClick(item) },
                fillWidth = true,
                thumbnail = thumbnail,
            )
        }
    }
}

/** Birth date, death date and birth place, the way Jellyfin shows them on a person page. */
@Composable
private fun PersonLifeDetails(person: FindroidPerson, modifier: Modifier = Modifier) {
    val birth = person.birthDate?.toLocalDate()
    val death = person.deathDate?.toLocalDate()
    if (birth == null && death == null && person.birthPlace == null) return

    val formatter = remember {
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.extraSmall),
    ) {
        birth?.let {
            val age = Period.between(it, death ?: LocalDate.now()).years
            PersonLifeLine(
                text = stringResource(CoreR.string.person_born, it.format(formatter)),
                age = age,
            )
        }
        death?.let {
            val age = birth?.let { born -> Period.between(born, it).years }
            PersonLifeLine(
                text = stringResource(CoreR.string.person_died, it.format(formatter)),
                age = age,
            )
        }
        person.birthPlace?.let {
            Text(
                text = stringResource(CoreR.string.person_birth_place, it),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PersonLifeLine(text: String, age: Int?) {
    Text(
        text =
            if (age != null) {
                "$text (${stringResource(CoreR.string.person_age, age)})"
            } else {
                text
            },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun PersonImage(person: FindroidPerson, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val portrait =
        remember(context, person.images.primary) {
            ImageRequest.Builder(context)
                .data(person.images.primary)
                // The person page portrait is a one-off large image: keep it out of the shared
                // bitmap pool and let the disk cache serve it.
                .memoryCachePolicy(CachePolicy.DISABLED)
                .build()
        }
    AsyncImage(
        model = portrait,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier =
            modifier
                .height(200.dp)
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainer),
    )
}

@PreviewScreenSizes
@Composable
private fun PersonScreenLayoutPreview() {
    FindroidTheme {
        PersonScreenLayout(
            state = PersonState(person = dummyPersonDetail, starredInMovies = dummyMovies),
            onAction = {},
        )
    }
}
