package dev.hdytrfli.onigiri.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.hdytrfli.onigiri.database.ServerDatabaseDao
import dev.hdytrfli.onigiri.models.TabletUiMode
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.settings.domain.Constants
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltViewModel
class MainViewModel
@Inject
constructor(private val appPreferences: AppPreferences, private val database: ServerDatabaseDao) :
    ViewModel() {
    private val _state = MutableStateFlow(MainState())
    val state = _state.asStateFlow()

    init {
        check()
    }

    /** Turns offline mode on or off, e.g. from an offline notice's "Go online" action. */
    fun setOfflineMode(enabled: Boolean) {
        appPreferences.setValue(appPreferences.offlineMode, enabled)
    }

    /**
     * Continuously derives [MainState] from the underlying preferences and database, so the state
     * (and anything derived from it, e.g. the setup/main navigation condition) reacts to changes as
     * soon as they happen.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun check() {
        viewModelScope.launch {
            _state.emit(MainState(isLoading = true))

            val setupFlags =
                appPreferences.observe(appPreferences.currentServer).flatMapLatest { serverId ->
                    if (serverId == null) {
                        database.observeServersCount().map { serverCount ->
                            SetupFlags(
                                hasServers = serverCount > 0,
                                hasCurrentServer = false,
                                hasCurrentUser = false,
                            )
                        }
                    } else {
                        combine(
                            database.observeServersCount(),
                            database.observeServer(serverId),
                            database.observeServerCurrentUserId(serverId),
                        ) { serverCount, server, currentUserId ->
                            SetupFlags(
                                hasServers = serverCount > 0,
                                hasCurrentServer = server != null,
                                hasCurrentUser = currentUserId != null,
                            )
                        }
                    }
                }

            val setupFlagsWithOnboarding =
                combine(
                    setupFlags,
                    appPreferences.observe(appPreferences.onboardingComplete),
                    appPreferences.observe(appPreferences.profileLoggedOut),
                ) { flags, onboardingComplete, profileLoggedOut ->
                    flags.copy(
                        onboardingComplete = onboardingComplete,
                        profileLoggedOut = profileLoggedOut,
                    )
                }

            val interfacePrefs =
                combine(
                        appPreferences.observe(appPreferences.confirmExit),
                        appPreferences.observe(appPreferences.hideStatusBar),
                        appPreferences.observe(appPreferences.blurHash),
                    ) { confirmExit, hideStatusBar, blurHash ->
                        InterfacePrefs(
                            confirmExit,
                            hideStatusBar,
                            blurHash,
                            predictiveBack = false,
                            tabletUiMode = null,
                        )
                    }
                    .combine(appPreferences.observe(appPreferences.predictiveBack)) {
                        prefs,
                        predictiveBack ->
                        prefs.copy(predictiveBack = predictiveBack)
                    }
                    .combine(appPreferences.observe(appPreferences.tabletUiMode)) {
                        prefs,
                        tabletUiMode ->
                        prefs.copy(tabletUiMode = tabletUiMode)
                    }
                    .combine(appPreferences.observe(appPreferences.showMediaDetails)) {
                        prefs,
                        showMediaDetails ->
                        prefs.copy(showMediaDetails = showMediaDetails)
                    }
                    .combine(appPreferences.observe(appPreferences.imageSearchAllLanguages)) {
                        prefs,
                        allLanguages ->
                        prefs.copy(imageSearchAllLanguages = allLanguages)
                    }
                    .combine(appPreferences.observe(appPreferences.episodeBackdrop)) {
                        prefs,
                        episodeBackdrop ->
                        prefs.copy(episodeShowBackdrop = episodeBackdrop == "show")
                    }
                    .combine(appPreferences.observe(appPreferences.titleDisplayMode)) {
                        prefs,
                        titleDisplayMode ->
                        prefs.copy(titleDisplayMode = titleDisplayMode)
                    }

            // Layout grid column counts: the two tile sizes, portrait and landscape, plus the gap.
            val gridPrefs =
                combine(
                    appPreferences.observe(appPreferences.gridPosterColumnsPortrait),
                    appPreferences.observe(appPreferences.gridPosterColumnsLandscape),
                    appPreferences.observe(appPreferences.gridThumbnailColumnsPortrait),
                    appPreferences.observe(appPreferences.gridThumbnailColumnsLandscape),
                    appPreferences.observe(appPreferences.gridSpacing),
                ) { posterPortrait, posterLandscape, thumbnailPortrait, thumbnailLandscape, spacing
                    ->
                    GridColumnsPrefs(
                        posterPortrait,
                        posterLandscape,
                        thumbnailPortrait,
                        thumbnailLandscape,
                        spacing,
                    )
                }

            val profileGridPrefs =
                combine(
                    appPreferences.observe(appPreferences.gridProfileColumnsPortrait),
                    appPreferences.observe(appPreferences.gridProfileColumnsLandscape),
                ) { portrait, landscape ->
                    portrait to landscape
                }

            val avatarGridPrefs =
                combine(
                    appPreferences.observe(appPreferences.gridAvatarColumnsPortrait),
                    appPreferences.observe(appPreferences.gridAvatarColumnsLandscape),
                ) { portrait, landscape ->
                    portrait to landscape
                }

            val gridAndSuggestionPrefs =
                gridPrefs
                    .combine(profileGridPrefs) { grid, (profilePortrait, profileLandscape) ->
                        GridPrefs(
                            posterPortrait = grid.posterPortrait,
                            posterLandscape = grid.posterLandscape,
                            thumbnailPortrait = grid.thumbnailPortrait,
                            thumbnailLandscape = grid.thumbnailLandscape,
                            spacing = grid.spacing,
                            profilePortrait = profilePortrait,
                            profileLandscape = profileLandscape,
                        )
                    }
                    .combine(avatarGridPrefs) { grid, (avatarPortrait, avatarLandscape) ->
                        grid.copy(
                            avatarPortrait = avatarPortrait,
                            avatarLandscape = avatarLandscape,
                        )
                    }

            combine(
                    setupFlagsWithOnboarding,
                    appPreferences.observe(appPreferences.offlineMode),
                    interfacePrefs,
                    gridAndSuggestionPrefs,
                ) { flags, offlineMode, interfacePrefs, gridPrefs ->
                    MainState(
                        isLoading = false,
                        hasServers = flags.hasServers,
                        hasCurrentServer = flags.hasCurrentServer,
                        hasCurrentUser = flags.hasCurrentUser,
                        onboardingComplete = flags.onboardingComplete,
                        profileLoggedOut = flags.profileLoggedOut,
                        isOfflineMode = offlineMode,
                        contentSpacingScale = Constants.CONTENT_SPACING_SCALE,
                        showMediaDetails = interfacePrefs.showMediaDetails,
                        imageSearchAllLanguages = interfacePrefs.imageSearchAllLanguages,
                        episodeShowBackdrop = interfacePrefs.episodeShowBackdrop,
                        useOriginalTitles = interfacePrefs.titleDisplayMode == "original",
                        showTitleText = interfacePrefs.titleDisplayMode != "none",
                        confirmExit = interfacePrefs.confirmExit,
                        hideStatusBar = interfacePrefs.hideStatusBar,
                        blurHash = interfacePrefs.blurHash,
                        predictiveBack = interfacePrefs.predictiveBack,
                        tabletUiMode = TabletUiMode.fromStorageKey(interfacePrefs.tabletUiMode),
                        gridPosterPortrait = gridPrefs.posterPortrait.toIntOrNull() ?: 2,
                        gridPosterLandscape = gridPrefs.posterLandscape.toIntOrNull() ?: 4,
                        gridThumbnailPortrait = gridPrefs.thumbnailPortrait.toIntOrNull() ?: 3,
                        gridThumbnailLandscape = gridPrefs.thumbnailLandscape.toIntOrNull() ?: 4,
                        gridAvatarPortrait = gridPrefs.avatarPortrait.toIntOrNull() ?: 3,
                        gridAvatarLandscape = gridPrefs.avatarLandscape.toIntOrNull() ?: 5,
                        gridProfilePortrait = gridPrefs.profilePortrait.toIntOrNull() ?: 4,
                        gridProfileLandscape = gridPrefs.profileLandscape.toIntOrNull() ?: 6,
                        gridGapScale = gridPrefs.spacing.toFloatOrNull() ?: 1f,
                    )
                }
                .collect { mainState -> _state.emit(mainState) }
        }
    }

    private data class SetupFlags(
        val hasServers: Boolean,
        val hasCurrentServer: Boolean,
        val hasCurrentUser: Boolean,
        val onboardingComplete: Boolean = false,
        val profileLoggedOut: Boolean = false,
    )

    private data class InterfacePrefs(
        val confirmExit: Boolean,
        val hideStatusBar: Boolean,
        val blurHash: Boolean,
        val predictiveBack: Boolean,
        val tabletUiMode: String?,
        val showMediaDetails: Boolean = false,
        val imageSearchAllLanguages: Boolean = false,
        val episodeShowBackdrop: Boolean = false,
        val titleDisplayMode: String = "localized",
    )

    private data class GridColumnsPrefs(
        val posterPortrait: String,
        val posterLandscape: String,
        val thumbnailPortrait: String,
        val thumbnailLandscape: String,
        val spacing: String,
    )

    private data class GridPrefs(
        val posterPortrait: String,
        val posterLandscape: String,
        val thumbnailPortrait: String,
        val thumbnailLandscape: String,
        val spacing: String,
        val profilePortrait: String = "4",
        val profileLandscape: String = "6",
        val avatarPortrait: String = "3",
        val avatarLandscape: String = "5",
    )
}

data class MainState(
    val isLoading: Boolean = true,
    val hasServers: Boolean = false,
    val hasCurrentServer: Boolean = false,
    val hasCurrentUser: Boolean = false,
    val onboardingComplete: Boolean = false,
    val profileLoggedOut: Boolean = false,
    val isOfflineMode: Boolean = false,
    val contentSpacingScale: Float = Constants.CONTENT_SPACING_SCALE,
    val showMediaDetails: Boolean = false,
    val imageSearchAllLanguages: Boolean = false,
    val episodeShowBackdrop: Boolean = false,
    val useOriginalTitles: Boolean = false,
    val showTitleText: Boolean = true,
    val confirmExit: Boolean = false,
    val hideStatusBar: Boolean = false,
    val blurHash: Boolean = true,
    val predictiveBack: Boolean = false,
    val tabletUiMode: TabletUiMode = TabletUiMode.AUTOMATIC,
    val gridPosterPortrait: Int = 2,
    val gridPosterLandscape: Int = 4,
    val gridThumbnailPortrait: Int = 3,
    val gridThumbnailLandscape: Int = 4,
    val gridAvatarPortrait: Int = 3,
    val gridAvatarLandscape: Int = 5,
    val gridProfilePortrait: Int = 4,
    val gridProfileLandscape: Int = 6,
    val gridGapScale: Float = 1f,
)
