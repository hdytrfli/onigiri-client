package dev.hdytrfli.onigiri

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebView
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.hdytrfli.onigiri.databinding.ActivityReaderBinding
import dev.hdytrfli.onigiri.models.FindroidBook
import dev.hdytrfli.onigiri.models.FindroidSourceType
import dev.hdytrfli.onigiri.presentation.reader.ReaderChapter
import dev.hdytrfli.onigiri.presentation.reader.ReaderOverlay
import dev.hdytrfli.onigiri.presentation.reader.ReaderSettings
import dev.hdytrfli.onigiri.presentation.reader.ReaderTocScreen
import dev.hdytrfli.onigiri.presentation.reader.ReaderUiState
import dev.hdytrfli.onigiri.presentation.reader.readerSettings
import dev.hdytrfli.onigiri.presentation.reader.toEpubPreferences
import dev.hdytrfli.onigiri.presentation.reader.toReaderChapters
import dev.hdytrfli.onigiri.repository.JellyfinRepository
import dev.hdytrfli.onigiri.settings.domain.AppPreferences
import dev.hdytrfli.onigiri.settings.domain.SubtitleFonts
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.utils.LocalHideStatusBar
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.readium.r2.navigator.Navigator
import org.readium.r2.navigator.OverflowableNavigator
import org.readium.r2.navigator.VisualNavigator
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.css.Length
import org.readium.r2.navigator.epub.css.RsProperties
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.DelicateReadiumApi
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.InternalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser
import timber.log.Timber

/**
 * Reads an EPUB from Jellyfin. Other formats are rejected until the reader intentionally supports
 * them.
 */
@AndroidEntryPoint
@OptIn(
    ExperimentalReadiumApi::class,
    InternalReadiumApi::class,
    DelicateReadiumApi::class,
)
class ReaderActivity : AppCompatActivity() {

    @Inject lateinit var appPreferences: AppPreferences

    @Inject lateinit var repository: JellyfinRepository

    private lateinit var binding: ActivityReaderBinding

    private val uiState = mutableStateOf(ReaderUiState())
    private val controlsVisible = mutableStateOf(true)
    private val showContents = mutableStateOf(false)
    private val hideStatusBar = mutableStateOf(false)
    private val chapters = mutableStateOf<List<ReaderChapter>>(emptyList())
    private val chapterPages = mutableStateOf<List<Int?>>(emptyList())

    private val handler = Handler(Looper.getMainLooper())
    private val hideControls = Runnable { controlsVisible.value = false }
    private val tapListener =
        object : InputListener {
            override fun onTap(event: TapEvent): Boolean {
                val scrollMode = appPreferences.getValue(appPreferences.readerMode) == "scroll"
                if (!scrollMode && appPreferences.getValue(appPreferences.readerTapTurn)) {
                    val width = binding.readerNavigator.width
                    if (width > 0) {
                        when {
                            event.point.x < width * 0.3f ->
                                return overflowableNavigator?.goBackward() == true
                            event.point.x > width * 0.7f ->
                                return overflowableNavigator?.goForward() == true
                        }
                    }
                }
                toggleControls()
                return false
            }
        }

    private var bookId: UUID? = null
    private var navigator: Navigator? = null
    private var visualNavigator: VisualNavigator? = null
    private var overflowableNavigator: OverflowableNavigator? = null
    private var epubNavigator: EpubNavigatorFragment? = null
    private var positions: List<Locator> = emptyList()
    private var publication: Publication? = null
    private var lastLocator: Locator? = null
    private var locatorJob: Job? = null
    private var scrollPaddingHref: String? = null
    private var scrollPaddingJob: Job? = null
    private var appliedMaxWidth: Double? = null
    private var maxWidthHref: String? = null
    private var startFromBeginning = false
    private var markedPlayed = false
    private var readerIsScroll = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        val id =
            intent.getStringExtra(EXTRA_BOOK_ID)?.let {
                runCatching { UUID.fromString(it) }.getOrNull()
            }
        val title = intent.getStringExtra(EXTRA_BOOK_TITLE).orEmpty()
        val overview = intent.getStringExtra(EXTRA_OVERVIEW).orEmpty()
        if (id == null) {
            finish()
            return
        }
        bookId = id
        startFromBeginning = intent.getBooleanExtra(EXTRA_START_FROM_BEGINNING, false)

        binding = ActivityReaderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        hideStatusBar.value = appPreferences.getValue(appPreferences.hideStatusBar)

        binding.readerPull.apply {
            pullEnabled = false
            canPullNext = { canPullNextChapter() }
            canPullPrevious = { canPullPreviousChapter() }
            onPullNext = { goToNextChapter() }
            onPullPrevious = { goToPreviousChapter() }
        }

        binding.readerDim.alpha = brightnessOverlay(appPreferences.readerSettings().brightness)
        applyPullAppearance(appPreferences.readerSettings())

        binding.readerOverlay.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                FindroidTheme {
                    BackHandler(enabled = showContents.value) { setContentsVisible(false) }

                    if (showContents.value) {
                        CompositionLocalProvider(
                            LocalHideStatusBar provides hideStatusBar.value
                        ) {
                            ReaderTocScreen(
                                chapters = chapters.value,
                                onBack = { setContentsVisible(false) },
                                onChapterClick = { chapter ->
                                    setContentsVisible(false)
                                    navigator?.go(chapter.link)
                                },
                                pageNumbers = chapterPages.value,
                                bookTitle = uiState.value.title,
                            )
                        }
                    } else {
                        ReaderOverlay(
                            state = uiState.value,
                            controlsVisible = controlsVisible.value,
                            preciseSeeking =
                                appPreferences.getValue(appPreferences.readerPreciseSeeking),
                            onBack = { finish() },
                            onOpenContents = { setContentsVisible(true) },
                            onOpenSettings = {
                                startActivity(
                                    Intent(
                                        this@ReaderActivity,
                                        ReaderSettingsActivity::class.java,
                                    )
                                )
                            },
                            onSeek = { page -> seekTo(page) },
                            onInteraction = { showControls() },
                        )
                    }
                }
            }
        }

        uiState.value = uiState.value.copy(title = title, overview = overview, loading = true)

        val isAudiobook = intent.getBooleanExtra(EXTRA_AUDIOBOOK, false)
        if (isAudiobook) {
            uiState.value =
                uiState.value.copy(
                    loading = false,
                    error = "Audiobooks aren't supported in the reader yet.",
                )
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (showContents.value) {
                        setContentsVisible(false)
                    } else {
                        finish()
                    }
                }
            },
        )

        lifecycleScope.launch { if (!isAudiobook) openBook(id, title) }
    }

    override fun onResume() {
        super.onResume()
        hideStatusBar.value = appPreferences.getValue(appPreferences.hideStatusBar)
        updateSystemBars()
        // Settings opened from the reader are visible behind this activity when we come back.
        if (::binding.isInitialized) {
            val settings = appPreferences.readerSettings()
            binding.readerDim.alpha = brightnessOverlay(settings.brightness)
            applyPullAppearance(settings)
            epubNavigator?.submitPreferences(settings.toEpubPreferences())
            readerIsScroll = settings.scroll
            if (readerIsScroll) scrollPaddingHref = null
            binding.readerPull.pullEnabled = isPullEligible(settings)
            updateScrollModePadding()
            maxWidthHref = null
            lifecycleScope.launch { applyMaxWidth(settings.maxLineLengthRem, force = true) }
        }
    }

    private fun setContentsVisible(visible: Boolean) {
        if (visible) {
            updateChapterPages()
        }
        showContents.value = visible
        updateSystemBars()
    }

    /** Orders each Contents entry by the first page of the resource it points at. */
    private fun updateChapterPages() {
        val entries = chapters.value
        if (entries.isEmpty() || positions.isEmpty()) {
            chapterPages.value = emptyList()
            return
        }
        val pages =
            entries.map { chapter ->
                val href = chapter.link.href.toString()
                positions
                    .firstOrNull { sameResource(it.href.toString(), href) }
                    ?.locations
                    ?.position
            }
        val distinctResources = entries.map { normalizeHref(it.link.href.toString()) }.distinct()
        val distinctPages = pages.filterNotNull().distinct()
        // Fragment-only tables of contents all point into one resource; a page per row would be
        // misleading there.
        chapterPages.value =
            if (entries.size > 1 && distinctResources.size <= 1 && distinctPages.size <= 1) {
                emptyList()
            } else {
                pages
            }
    }

    /**
     * The reading canvas stays immersive, but the Contents page is an ordinary app page: it shows
     * the system bars unless the global "Hide status bar" toggle is on.
     */
    private fun updateSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.isAppearanceLightStatusBars = false
        if (showContents.value) {
            if (hideStatusBar.value) {
                controller.hide(WindowInsetsCompat.Type.statusBars())
                controller.show(WindowInsetsCompat.Type.navigationBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun showControls() {
        controlsVisible.value = true
        handler.removeCallbacks(hideControls)
        handler.postDelayed(hideControls, 4000L)
    }

    private fun toggleControls() {
        if (controlsVisible.value) {
            handler.removeCallbacks(hideControls)
            controlsVisible.value = false
        } else {
            showControls()
        }
    }

    private fun seekTo(page: Int) {
        positions.getOrNull(page - 1)?.let { navigator?.go(it) }
    }

    private fun isPullEligible(settings: ReaderSettings): Boolean {
        return settings.scroll &&
            settings.pullDistance > 0f &&
            epubNavigator != null &&
            publication?.conformsTo(Publication.Profile.EPUB) == true
    }

    private fun applyPullAppearance(settings: ReaderSettings) {
        val theme =
            when (settings.theme) {
                "light" -> Theme.LIGHT
                "sepia" -> Theme.SEPIA
                else -> Theme.DARK
            }
        val ringColor = theme.contentColor
        binding.readerPull.pullDistanceFraction = settings.pullDistance
        binding.readerPull.ringColor = ringColor
        binding.readerPull.trackColor = (ringColor and 0x00FFFFFF) or (0x33 shl 24)
        binding.readerPull.setBackgroundColor(theme.backgroundColor)
    }

    private fun applyScrollModePadding(locator: Locator? = null) {
        if (!readerIsScroll) {
            removeScrollModePadding()
            return
        }
        val navigator = epubNavigator ?: return
        val href = locator?.href?.toString() ?: navigator.currentLocator.value.href.toString()
        if (href == scrollPaddingHref) return
        scrollPaddingHref = href
        scrollPaddingJob?.cancel()
        scrollPaddingJob = lifecycleScope.launch {
            runCatching { navigator.evaluateJavascript(SCROLL_CHAPTER_PADDING_SCRIPT) }
        }
    }

    private fun removeScrollModePadding() {
        val navigator = epubNavigator ?: return
        scrollPaddingHref = null
        scrollPaddingJob?.cancel()
        scrollPaddingJob = lifecycleScope.launch {
            runCatching { navigator.evaluateJavascript(SCROLL_CHAPTER_PADDING_REMOVE_SCRIPT) }
        }
    }

    private fun updateScrollModePadding(locator: Locator? = null) {
        if (readerIsScroll) {
            applyScrollModePadding(locator)
        } else {
            removeScrollModePadding()
        }
    }

    private fun canPullNextChapter(): Boolean {
        if (!readerIsScroll) return false
        val webView = activeReaderWebView() ?: return false
        if (webView.canScrollVertically(1)) return false
        val order = publication?.readingOrder ?: return false
        val index = currentResourceIndex()
        return index in 0 until order.lastIndex
    }

    private fun canPullPreviousChapter(): Boolean {
        if (!readerIsScroll) return false
        val webView = activeReaderWebView() ?: return false
        if (webView.canScrollVertically(-1)) return false
        return currentResourceIndex() > 0
    }

    private fun goToNextChapter() {
        val publication = publication ?: return
        val index = currentResourceIndex()
        if (index < 0 || index >= publication.readingOrder.lastIndex) return
        val next = publication.readingOrder[index + 1]
        val target =
            positions.firstOrNull { sameResource(it.href.toString(), next.href.toString()) }
                ?: publication.locatorFromLink(next)
        if (target != null) {
            navigator?.go(target)
        } else {
            navigator?.go(next)
        }
    }

    private fun goToPreviousChapter() {
        val publication = publication ?: return
        val index = currentResourceIndex()
        if (index <= 0) return
        val previous = publication.readingOrder[index - 1]
        val target =
            positions.asReversed().firstOrNull {
                sameResource(it.href.toString(), previous.href.toString())
            } ?: publication.locatorFromLink(previous)
        if (target != null) {
            navigator?.go(target)
        } else {
            navigator?.go(previous)
        }
    }

    private fun currentResourceIndex(): Int {
        val locator = lastLocator ?: return -1
        val order = publication?.readingOrder ?: return -1
        val currentHref = locator.href.toString()
        return order.indexOfFirst { sameResource(it.href.toString(), currentHref) }
    }

    private fun sameResource(left: String, right: String): Boolean {
        val leftHref = normalizeHref(left)
        val rightHref = normalizeHref(right)
        return leftHref == rightHref ||
            leftHref.endsWith("/$rightHref") ||
            rightHref.endsWith("/$leftHref")
    }

    private fun normalizeHref(href: String): String = href.substringBefore('#').substringBefore('?')

    private fun activeReaderWebView(): WebView? {
        val root = visualNavigator?.publicationView ?: return null
        val views = mutableListOf<WebView>()
        collectWebViews(root, views)
        return views
            .filter { it.isShown }
            .maxByOrNull { visibleArea(it) }
            ?.takeIf { visibleArea(it) > 0 }
    }

    private fun collectWebViews(view: View, out: MutableList<WebView>) {
        if (view is WebView) {
            out.add(view)
            return
        }
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                collectWebViews(view.getChildAt(index), out)
            }
        }
    }

    private fun visibleArea(view: View): Int {
        val rect = Rect()
        return if (view.getGlobalVisibleRect(rect)) rect.width() * rect.height() else 0
    }

    private suspend fun openBook(id: UUID, title: String) {
        try {
            val book = repository.getItem(id) as? FindroidBook
            if (book != null && !book.isReadable) {
                throw IOException("Only EPUB books are supported")
            }
            val publication =
                withContext(Dispatchers.IO) {
                    val file = downloadBook(id)
                    openPublication(file)
                }
            if (isFinishing || isDestroyed) return
            showPublication(publication, id, title)
        } catch (e: Exception) {
            Timber.e(e)
            uiState.value = uiState.value.copy(loading = false, error = readableError(e))
        }
    }

    private suspend fun downloadBook(id: UUID): File {
        // Prefer the downloaded copy so the reader works offline and does not fetch the whole
        // book again just to open it.
        val downloaded =
            (repository.getItem(id) as? FindroidBook)
                ?.sources
                ?.firstOrNull {
                    it.type == FindroidSourceType.LOCAL && !it.path.endsWith(".download")
                }
                ?.let { File(it.path) }
                ?.takeIf { it.exists() && it.length() > 0 }
        if (downloaded != null) return downloaded

        val file = File(cacheDir, "books/$id")
        if (file.exists() && file.length() > 0) return file

        file.parentFile?.mkdirs()
        val bytes = repository.getDownload(id)
        if (bytes.isEmpty()) throw IOException("No downloaded copy is available")
        file.writeBytes(bytes)
        return file
    }

    private suspend fun openPublication(file: File): Publication {
        val httpClient = DefaultHttpClient()
        val assetRetriever = AssetRetriever(contentResolver, httpClient)
        val parser =
            DefaultPublicationParser(
                this,
                httpClient,
                assetRetriever,
                pdfFactory = null,
            )
        val opener = PublicationOpener(parser)

        val asset =
            assetRetriever.retrieve(file).getOrNull()
                ?: throw IOException("Unsupported book format")
        return opener.open(asset, allowUserInteraction = false).getOrNull()
            ?: throw IOException("This book could not be opened")
    }

    private fun showPublication(publication: Publication, id: UUID, title: String) {
        if (!publication.conformsTo(Publication.Profile.EPUB)) {
            throw IOException("Only EPUB books are supported")
        }

        this.publication = publication
        chapters.value = publication.tableOfContents.toReaderChapters()
        updateChapterPages()
        val initialLocator = if (startFromBeginning) null else storedLocator(id)
        val settings = appPreferences.readerSettings()
        val epubPreferences = settings.toEpubPreferences()
        applyPullAppearance(settings)
        maxWidthHref = null

        val fragmentClass = EpubNavigatorFragment::class.java
        val configuration = EpubNavigatorFragment.Configuration {
            // Serve the bundled font files and declare them, so the same families as the
            // subtitle font setting can be selected for the book text.
            servedAssets += "subtitle-fonts/.*"
            // Scroll mode should never change chapters on a horizontal swipe.
            disablePageTurnsWhileScrolling = true
            // The reader is edge-to-edge with hidden system bars; do not reserve the status bar
            // area inside the publication.
            shouldApplyInsetsPadding = false
            readiumCssRsProperties =
                RsProperties(maxLineLength = Length.Rem(settings.maxLineLengthRem))
            SubtitleFonts.bundledFamilyAssets(this@ReaderActivity).forEach { (family, asset) ->
                addFontFamilyDeclaration(FontFamily(family)) {
                    addFontFace {
                        addSource("subtitle-fonts/$asset")
                        setFontWeight(100..900)
                    }
                }
            }
        }
        val paginationListener =
            object : EpubNavigatorFragment.PaginationListener {
                override fun onPageLoaded() {
                    updateScrollModePadding()
                    applyMaxWidthForPage()
                }

                override fun onPageChanged(
                    pageIndex: Int,
                    totalPages: Int,
                    locator: Locator,
                ) {
                    updateScrollModePadding(locator)
                    applyMaxWidthForPage(locator)
                }
            }
        val fragmentFactory =
            EpubNavigatorFactory(publication)
                .createFragmentFactory(
                    initialLocator = initialLocator,
                    initialPreferences = epubPreferences,
                    paginationListener = paginationListener,
                    configuration = configuration,
                )

        supportFragmentManager.fragmentFactory = fragmentFactory
        supportFragmentManager
            .beginTransaction()
            .setReorderingAllowed(true)
            .add(R.id.reader_navigator, fragmentClass, null, FRAGMENT_TAG)
            .commitNow()

        val fragment = supportFragmentManager.findFragmentByTag(FRAGMENT_TAG)
        navigator = fragment as? Navigator
        visualNavigator = fragment as? VisualNavigator
        overflowableNavigator = fragment as? OverflowableNavigator
        epubNavigator = fragment as? EpubNavigatorFragment

        readerIsScroll = settings.scroll
        binding.readerPull.pullEnabled = isPullEligible(settings)
        scrollPaddingHref = null
        updateScrollModePadding()

        visualNavigator?.addInputListener(tapListener)
        appliedMaxWidth = settings.maxLineLengthRem

        val pageCount = positions.size
        uiState.value =
            uiState.value.copy(
                title = title,
                loading = false,
                error = null,
                page = initialLocator?.locations?.position ?: 1,
                pageCount = pageCount,
            )
        showControls()

        lifecycleScope.launch {
            val locators = runCatching { publication.positions() }.getOrNull().orEmpty()
            positions = locators
            updateChapterPages()
            appPreferences.sharedPreferences
                .edit()
                .putInt("reader_page_count_$id", locators.size)
                .apply()
            uiState.value = uiState.value.copy(pageCount = locators.size)
        }

        locatorJob?.cancel()
        locatorJob = lifecycleScope.launch {
            navigator?.currentLocator?.collect { locator ->
                val href = locator.href.toString()
                if (href.isEmpty()) return@collect
                lastLocator = locator
                appPreferences.sharedPreferences
                    .edit()
                    .putString(locatorKey(id), locator.toJSON().toString())
                    .apply()
                uiState.value =
                    uiState.value.copy(
                        page = locator.locations.position ?: uiState.value.page,
                        pageCount = positions.size.takeIf { it > 0 } ?: uiState.value.pageCount,
                    )
                val atEnd =
                    (locator.locations.totalProgression ?: 0.0) >= 0.999 ||
                        (positions.isNotEmpty() && locator.locations.position == positions.size)
                if (!markedPlayed && atEnd) {
                    lifecycleScope.launch {
                        val result = runCatching { repository.markAsPlayed(id) }
                        if (result.isSuccess) {
                            markedPlayed = true
                            appPreferences.sharedPreferences
                                .edit()
                                .remove(locatorKey(id))
                                .remove("reader_page_count_$id")
                                .apply()
                        }
                    }
                }
            }
        }
    }

    /**
     * Applies the page-width cap to the resource currently on screen. Readium's CSS property is
     * injected at creation, but changing the setting while the reader is open needs a live update.
     */
    private fun applyMaxWidthForPage(locator: Locator? = null) {
        val href =
            locator?.href?.toString()
                ?: epubNavigator?.currentLocator?.value?.href?.toString()
                ?: return
        if (href == maxWidthHref) return
        maxWidthHref = href
        val maxWidth = appPreferences.readerSettings().maxLineLengthRem
        lifecycleScope.launch { applyMaxWidth(maxWidth, force = true) }
    }

    private suspend fun applyMaxWidth(rem: Double, force: Boolean) {
        if (!force && rem == appliedMaxWidth) return
        appliedMaxWidth = rem
        val script =
            """
            (function() {
              var width = '${rem}rem';
              document.documentElement.style.setProperty('--RS__maxLineLength', width);
              if (document.body) {
                document.body.style.setProperty('max-width', width, 'important');
              }
            })();
            """
                .trimIndent()
        runCatching { epubNavigator?.evaluateJavascript(script) }
    }

    private fun storedLocator(id: UUID): Locator? {
        val json = appPreferences.sharedPreferences.getString(locatorKey(id), null) ?: return null
        return runCatching { Locator.fromJSON(JSONObject(json)) }.getOrNull()
    }

    private fun locatorKey(id: UUID) = "reader_locator_$id"

    private fun brightnessOverlay(brightness: Float): Float = (1f - brightness).coerceIn(0f, 0.8f)

    private fun readableError(error: Throwable): String =
        error.message ?: "This book could not be opened"

    override fun onDestroy() {
        handler.removeCallbacks(hideControls)
        locatorJob?.cancel()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_BOOK_ID = "book_id"
        private const val EXTRA_BOOK_TITLE = "book_title"
        private const val EXTRA_AUDIOBOOK = "audiobook"
        private const val EXTRA_OVERVIEW = "overview"
        private const val EXTRA_START_FROM_BEGINNING = "start_from_beginning"
        private const val FRAGMENT_TAG = "reader_navigator_fragment"

        private const val SCROLL_CHAPTER_PADDING_SCRIPT =
            "if (document.body) { " +
                "document.body.style.setProperty('padding-top', '24px', 'important'); " +
                "document.body.style.setProperty('padding-bottom', '24px', 'important'); " +
                "}"

        private const val SCROLL_CHAPTER_PADDING_REMOVE_SCRIPT =
            "if (document.body) { " +
                "document.body.style.removeProperty('padding-top'); " +
                "document.body.style.removeProperty('padding-bottom'); " +
                "}"

        fun intent(
            context: Context,
            bookId: UUID,
            title: String,
            overview: String = "",
            audiobook: Boolean = false,
            startFromBeginning: Boolean = false,
        ): Intent =
            Intent(context, ReaderActivity::class.java)
                .putExtra(EXTRA_BOOK_ID, bookId.toString())
                .putExtra(EXTRA_BOOK_TITLE, title)
                .putExtra(EXTRA_OVERVIEW, overview)
                .putExtra(EXTRA_AUDIOBOOK, audiobook)
                .putExtra(EXTRA_START_FROM_BEGINNING, startFromBeginning)
    }
}
