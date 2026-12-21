package dev.hdytrfli.onigiri.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.ui.utils.AppPullOverscroll
import dev.hdytrfli.onigiri.ui.utils.LocalAppPullOverscroll
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Minimum display duration of the pull-refresh loading indicator after a pull gesture. */
private const val MinimumRefreshIndicatorMillis = 600L

/**
 * The app's pull-to-refresh container. It uses the Material 3 expressive loading indicator, with
 * determinate progress while pulling and the indeterminate morphing state while refreshing.
 *
 * Unlike the stock box, the pull moves the content itself: by default it translates the content
 * down in the graphics layer, exposing the background above. Screens with a backdrop (home hero,
 * detail headers) pass [translateContent] = false and consume [LocalAppPullOverscroll] themselves
 * so their artwork stretches into the exposed space while the rest of the page moves down.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: PullToRefreshState = rememberPullToRefreshState(),
    translateContent: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val overscroll = remember(state) { AppPullOverscroll(state) }

    // A loading state can come from a normal fetch, a background SWR refresh or a retry. Only a
    // real pull gesture may show the pull indicator; everything else must leave the page stable
    // (skeletons on first load, existing content untouched on a silent refresh).
    var pulledToRefresh by remember { mutableStateOf(false) }
    var minimumHold by remember { mutableStateOf(false) }
    var minimumHoldJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pulledToRefresh, isRefreshing, minimumHold) {
        if (pulledToRefresh && !isRefreshing && !minimumHold) {
            // Give the refresh callback one layout pass to flip its loading state before deciding
            // that the pull didn't start a request.
            delay(200)
            if (!isRefreshing && !minimumHold) pulledToRefresh = false
        }
    }
    val showRefreshIndicator = pulledToRefresh && (isRefreshing || minimumHold)

    PullToRefreshBox(
        isRefreshing = showRefreshIndicator,
        onRefresh = {
            pulledToRefresh = true
            minimumHold = true
            minimumHoldJob?.cancel()
            minimumHoldJob = scope.launch {
                delay(MinimumRefreshIndicatorMillis)
                minimumHold = false
            }
            onRefresh()
        },
        modifier = modifier,
        state = state,
        indicator = {
            PullToRefreshDefaults.IndicatorBox(
                state = state,
                isRefreshing = showRefreshIndicator,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = Color.Transparent,
                elevation = 0.dp,
            ) {
                if (showRefreshIndicator) {
                    LoadingIndicator(color = MaterialTheme.colorScheme.primary)
                } else {
                    LoadingIndicator(
                        progress = { state.distanceFraction.coerceIn(0f, 1f) },
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        content = {
            CompositionLocalProvider(LocalAppPullOverscroll provides overscroll) {
                if (translateContent) {
                    Box(
                        modifier =
                            Modifier.fillMaxSize().graphicsLayer {
                                translationY = overscroll.offsetPx(density)
                            }
                    ) {
                        content()
                    }
                } else {
                    content()
                }
            }
        },
    )
}
