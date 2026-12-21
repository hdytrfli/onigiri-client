package dev.hdytrfli.onigiri.feature.film.presentation.detail

import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.ui.components.AppSnackbarTone
import dev.hdytrfli.onigiri.ui.components.LocalAppSnackbarHostState
import dev.hdytrfli.onigiri.ui.components.showAppSnackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The state contract shared by every detail page. Each detail state exposes the same loading flags
 * so screens can treat every detail page the same way:
 * - [detailsLoaded] is true only after the full remote payload has arrived at least once; a preview
 *   seeded from [dev.hdytrfli.onigiri.models.DetailPreviewCache] leaves it false.
 * - [isRefreshing] is true only while a pull-to-refresh is running; background revalidation never
 *   clears or replaces already-loaded content.
 * - [error] keeps the last failure; screens show a full-page error only when no content exists.
 */
interface DetailUiState {
    val detailsLoaded: Boolean
    val isRefreshing: Boolean
    val error: Exception?
}

/**
 * Single-flight loader shared by every detail ViewModel.
 *
 * - Starting a new load cancels the previous one, so a slow old response can never overwrite a
 *   newer one.
 * - [start] runs before the fetch and is expected to clear the error and set the refresh flag.
 * - Already-loaded content is never cleared. [fail] only records the error and clears refreshing.
 * - [fetch] updates state atomically via [MutableStateFlow.update].
 */
class DetailLoadRunner {
    private var job: Job? = null

    fun <S> launch(
        scope: CoroutineScope,
        state: MutableStateFlow<S>,
        fromPull: Boolean,
        hasContent: (S) -> Boolean,
        start: (S, Boolean) -> S,
        fail: (S, Exception) -> S,
        fetch: suspend () -> Unit,
    ) {
        job?.cancel()
        job = scope.launch {
            state.update { start(it, fromPull && hasContent(it)) }
            try {
                fetch()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                state.update { fail(it, e) }
            }
        }
    }
}

/** Reports a failed pull refresh through the app snackbar while the stale content stays visible. */
@Composable
fun DetailRefreshErrorSnackbar(error: Throwable?, enabled: Boolean) {
    val host = LocalAppSnackbarHostState.current ?: return
    val context = LocalContext.current
    LaunchedEffect(error, enabled) {
        if (error != null && enabled) {
            host.showAppSnackbar(
                message = context.getString(CoreR.string.detail_refresh_failed),
                duration = SnackbarDuration.Short,
                tone = AppSnackbarTone.Error,
            )
        }
    }
}

/**
 * Loads an independent detail section. A successful fetch replaces the section; a failed fetch
 * keeps the previous section (if any) and runs [onFailure] so initial skeletons can finish.
 * Cancellation is rethrown so a cancelled load never publishes a stale section.
 */
suspend fun <T, S> MutableStateFlow<S>.loadSection(
    fetch: suspend () -> T,
    apply: (S, T) -> S,
    onFailure: (S) -> S = { it },
) {
    val result =
        try {
            Result.success(fetch())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    update { current ->
        result.fold(
            onSuccess = { apply(current, it) },
            onFailure = { onFailure(current) },
        )
    }
}
