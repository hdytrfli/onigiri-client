package dev.hdytrfli.onigiri.feature.film.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.components.OfflineNotice
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.IdentifyState
import dev.hdytrfli.onigiri.feature.film.presentation.mediadetail.IdentifyViewModel
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.AppSwitch
import dev.hdytrfli.onigiri.ui.components.AppTextField
import dev.hdytrfli.onigiri.ui.components.LabelSublabelDefaults
import dev.hdytrfli.onigiri.ui.components.LocalRootPageContentInset
import dev.hdytrfli.onigiri.ui.components.PageContent
import dev.hdytrfli.onigiri.ui.components.PageTopBar
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.components.asLabelStyle
import dev.hdytrfli.onigiri.ui.components.asSublabelStyle
import dev.hdytrfli.onigiri.ui.theme.Dimens
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.LocalOfflineMode
import java.util.UUID

/**
 * The Identify search form: the title and the "advanced" switch share a group, and the advanced
 * fields (year and provider IDs) live in their own group. Searching opens the results page.
 */
@Composable
fun IdentifyScreen(
    itemId: UUID,
    navigateBack: () -> Unit,
    musicKind: String? = null,
    onSearch:
        (
            query: String,
            year: String,
            imdbId: String,
            tmdbId: String,
            tvdbId: String,
            musicBrainzId: String,
            discogsId: String,
        ) -> Unit,
    viewModel: IdentifyViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(itemId) { viewModel.prefillQuery(itemId) }

    IdentifyScreenLayout(
        state = state,
        musicKind = musicKind,
        onQueryChange = viewModel::setQuery,
        onYearChange = viewModel::setYear,
        onImdbChange = viewModel::setImdbId,
        onTmdbChange = viewModel::setTmdbId,
        onTvdbChange = viewModel::setTvdbId,
        onMusicBrainzChange = viewModel::setMusicBrainzId,
        onDiscogsChange = viewModel::setDiscogsId,
        onAdvancedChange = viewModel::setAdvanced,
        onSearch = {
            // Ignore the advanced fields when the switch is off, so a stale value cannot
            // silently narrow the search.
            if (state.advanced) {
                onSearch(
                    state.query,
                    state.year,
                    state.imdbId,
                    state.tmdbId,
                    state.tvdbId,
                    state.musicBrainzId,
                    state.discogsId,
                )
            } else {
                onSearch(state.query, "", "", "", "", "", "")
            }
        },
        navigateBack = navigateBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IdentifyScreenLayout(
    state: IdentifyState,
    musicKind: String?,
    onQueryChange: (String) -> Unit,
    onYearChange: (String) -> Unit,
    onImdbChange: (String) -> Unit,
    onTmdbChange: (String) -> Unit,
    onTvdbChange: (String) -> Unit,
    onMusicBrainzChange: (String) -> Unit,
    onDiscogsChange: (String) -> Unit,
    onAdvancedChange: (Boolean) -> Unit,
    onSearch: () -> Unit,
    navigateBack: () -> Unit,
) {
    TopBarPageShell(
        topBar = {
            PageTopBar(
                title = stringResource(CoreR.string.identify),
                onBack = navigateBack,
            )
        }
    ) {
        if (LocalOfflineMode.current) {
            OfflineNotice(modifier = Modifier.padding(top = LocalRootPageContentInset.current))
            return@TopBarPageShell
        }
        PageContent {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        top = LocalRootPageContentInset.current + MaterialTheme.spacings.gutter,
                        bottom = MaterialTheme.spacings.gutter,
                    ),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item {
                    Column(
                        modifier = Modifier.widthIn(max = Dimens.contentMaxWidth).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
                    ) {
                        IdentifyField(
                            label = stringResource(CoreR.string.identify_name),
                            hint =
                                when (musicKind) {
                                    "artist" ->
                                        stringResource(CoreR.string.identify_music_artist_hint)
                                    "album" ->
                                        stringResource(CoreR.string.identify_music_album_hint)
                                    else -> stringResource(CoreR.string.identify_name_hint)
                                },
                            icon =
                                if (musicKind == null) CoreR.drawable.ic_film
                                else CoreR.drawable.ic_music,
                            value = state.query,
                            onValueChange = onQueryChange,
                        )
                        AdvancedRow(
                            checked = state.advanced,
                            onCheckedChange = onAdvancedChange,
                        )
                        // Advanced fields stay outside any outer card so the form reads as a
                        // stack of fields. Music providers use their own metadata IDs.
                        AnimatedVisibility(visible = state.advanced) {
                            Column(
                                verticalArrangement =
                                    Arrangement.spacedBy(MaterialTheme.spacings.medium)
                            ) {
                                IdentifyField(
                                    label = stringResource(CoreR.string.identify_year),
                                    hint = stringResource(CoreR.string.identify_year_field_hint),
                                    icon = CoreR.drawable.ic_calendar,
                                    value = state.year,
                                    onValueChange = onYearChange,
                                    keyboardType = KeyboardType.Number,
                                )
                                if (musicKind == null) {
                                    IdentifyField(
                                        label = stringResource(CoreR.string.identify_imdb),
                                        hint = stringResource(CoreR.string.identify_imdb_hint),
                                        icon = CoreR.drawable.ic_lucide_asterisk,
                                        value = state.imdbId,
                                        onValueChange = onImdbChange,
                                    )
                                    IdentifyField(
                                        label = stringResource(CoreR.string.identify_tmdb),
                                        hint = stringResource(CoreR.string.identify_tmdb_hint),
                                        icon = CoreR.drawable.ic_lucide_asterisk,
                                        value = state.tmdbId,
                                        onValueChange = onTmdbChange,
                                        keyboardType = KeyboardType.Number,
                                    )
                                    IdentifyField(
                                        label = stringResource(CoreR.string.identify_tvdb),
                                        hint = stringResource(CoreR.string.identify_tvdb_hint),
                                        icon = CoreR.drawable.ic_lucide_asterisk,
                                        value = state.tvdbId,
                                        onValueChange = onTvdbChange,
                                        keyboardType = KeyboardType.Number,
                                    )
                                } else {
                                    IdentifyField(
                                        label = stringResource(CoreR.string.identify_musicbrainz),
                                        hint =
                                            stringResource(CoreR.string.identify_musicbrainz_hint),
                                        icon = CoreR.drawable.ic_lucide_asterisk,
                                        value = state.musicBrainzId,
                                        onValueChange = onMusicBrainzChange,
                                    )
                                    IdentifyField(
                                        label = stringResource(CoreR.string.identify_discogs),
                                        hint = stringResource(CoreR.string.identify_discogs_hint),
                                        icon = CoreR.drawable.ic_lucide_asterisk,
                                        value = state.discogsId,
                                        onValueChange = onDiscogsChange,
                                        keyboardType = KeyboardType.Number,
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            AppButton(onClick = onSearch, enabled = state.query.isNotBlank()) {
                                Text(text = stringResource(CoreR.string.search))
                                Icon(
                                    painter = painterResource(CoreR.drawable.ic_arrow_up_right),
                                    contentDescription = null,
                                    modifier = Modifier.size(AppIconSize),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The "Advanced search" switch row, sitting directly on the page background. */
@Composable
private fun AdvancedRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacings.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(CoreR.string.identify_advanced),
                style = MaterialTheme.typography.titleMedium.asLabelStyle(),
            )
            Spacer(LabelSublabelDefaults.Gap)
            Text(
                text = stringResource(CoreR.string.identify_advanced_description),
                style = MaterialTheme.typography.bodySmall.asSublabelStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(MaterialTheme.spacings.medium))
        AppSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * A labelled field: the label on top, then the filled input with the icon inside it and the hint as
 * a placeholder while it is empty.
 */
@Composable
private fun IdentifyField(
    label: String,
    hint: String,
    icon: Int,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
) {
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        hint = hint,
        leadingContent = {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(AppIconSize),
            )
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier.fillMaxWidth(),
    )
}
