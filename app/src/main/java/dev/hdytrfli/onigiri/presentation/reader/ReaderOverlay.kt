package dev.hdytrfli.onigiri.presentation.reader

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.feature.film.presentation.components.OverviewText
import dev.hdytrfli.onigiri.ui.components.AppButton
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.ReservedWidthText
import dev.hdytrfli.onigiri.ui.components.preciseSeekable
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import kotlin.math.roundToInt

/** What the reader activity is showing while the publication opens. */
data class ReaderUiState(
    val title: String = "",
    val overview: String = "",
    val loading: Boolean = true,
    val error: String? = null,
    val page: Int = 0,
    val pageCount: Int = 0,
) {
    val progress: Float
        get() =
            if (pageCount > 1) {
                ((page - 1).toFloat() / (pageCount - 1)).coerceIn(0f, 1f)
            } else {
                0f
            }
}

private val ReaderScrim =
    Brush.verticalGradient(
        0f to Color(0x33000000),
        1f to Color(0xDD000000),
    )

/**
 * The reader's chrome, in the player's language: a top bar with back and the two reader actions,
 * and a bottom bar carrying the book's identity, description and page scrubber. [controlsVisible]
 * is owned by the activity so a tap on the page toggles both bars with one fade.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderOverlay(
    state: ReaderUiState,
    controlsVisible: Boolean,
    preciseSeeking: Boolean,
    onBack: () -> Unit,
    onOpenContents: () -> Unit,
    onOpenSettings: () -> Unit,
    onSeek: (Int) -> Unit,
    onInteraction: () -> Unit,
) {
    var scrubValue by remember { mutableStateOf<Float?>(null) }
    var isScrubbing by remember { mutableStateOf(false) }
    val sliderState = remember { SliderState(state.progress) }
    sliderState.value = scrubValue ?: state.progress
    LaunchedEffect(state.page) { if (!isScrubbing) scrubValue = null }
    val displayedPage =
        scrubValue?.let { value ->
            if (state.pageCount > 1) {
                (value * (state.pageCount - 1)).roundToInt() + 1
            } else {
                state.page
            }
        } ?: state.page

    val pageDigits = state.pageCount.toString().length.coerceAtLeast(1)

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.error != null ->
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(text = state.error, style = MaterialTheme.typography.bodyLarge)
                    AppButton(onClick = onBack) { Text("Close") }
                }

            else -> {
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(AppMotion.fadeIn),
                    exit = fadeOut(AppMotion.fadeOut),
                ) {
                    // One gradient for the whole reader chrome: light at the top, darker at the
                    // bottom where the title and scrubber sit.
                    Box(modifier = Modifier.fillMaxSize().background(ReaderScrim))
                }
                AnimatedVisibility(
                    visible = controlsVisible,
                    enter =
                        fadeIn(AppMotion.fadeIn) +
                            slideInVertically(animationSpec = AppMotion.defaultSpatial()) { height
                                ->
                                -height / 3
                            },
                    exit =
                        fadeOut(AppMotion.fadeOut) +
                            slideOutVertically(animationSpec = AppMotion.fastSpatial()) { height ->
                                -height / 4
                            },
                    modifier = Modifier.align(Alignment.TopCenter),
                ) {
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIconButton(onClick = onBack, variant = AppButtonVariant.Ghost) {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_arrow_left),
                                contentDescription = "Back",
                                modifier = Modifier.size(AppIconSize),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        AppIconButton(onClick = onOpenContents, variant = AppButtonVariant.Ghost) {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_list),
                                contentDescription = "Contents",
                                modifier = Modifier.size(AppIconSize),
                            )
                        }
                        AppIconButton(onClick = onOpenSettings, variant = AppButtonVariant.Ghost) {
                            Icon(
                                painter = painterResource(CoreR.drawable.ic_lucide_settings_2),
                                contentDescription = "Reader settings",
                                modifier = Modifier.size(AppIconSize),
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = controlsVisible,
                    enter =
                        fadeIn(AppMotion.fadeIn) +
                            slideInVertically(animationSpec = AppMotion.defaultSpatial()) { height
                                ->
                                height / 3
                            },
                    exit =
                        fadeOut(AppMotion.fadeOut) +
                            slideOutVertically(animationSpec = AppMotion.fastSpatial()) { height ->
                                height / 4
                            },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    Column(
                        modifier =
                            Modifier.fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 16.dp)
                    ) {
                        Text(
                            text = state.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (state.overview.isNotBlank()) {
                            OverviewText(
                                text = state.overview,
                                maxCollapsedLines = 2,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AnimatedContent(
                                targetState = displayedPage,
                                transitionSpec = {
                                    val forward = targetState >= initialState
                                    val enter =
                                        slideInVertically(
                                            animationSpec = AppMotion.fastSpatial()
                                        ) { height ->
                                            if (forward) height / 2 else -height / 2
                                        } + fadeIn(AppMotion.fastEffects())
                                    val exit =
                                        slideOutVertically(
                                            animationSpec = AppMotion.fastSpatial()
                                        ) { height ->
                                            if (forward) -height / 2 else height / 2
                                        } + fadeOut(AppMotion.fastEffects())
                                    (enter togetherWith exit).using(SizeTransform(clip = false))
                                },
                                label = "reader-page-number",
                            ) { page ->
                                ReservedWidthText(
                                    text = page.toString().padStart(pageDigits, '0'),
                                    referenceText = state.pageCount.toString(),
                                    style =
                                        MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 14.sp,
                                            color = Color.White,
                                        ),
                                    color = Color.White,
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                Slider(
                                    state = sliderState,
                                    onValueChange = { value ->
                                        if (state.pageCount > 1) {
                                            isScrubbing = true
                                            scrubValue = value
                                            onInteraction()
                                            onSeek((value * (state.pageCount - 1)).roundToInt() + 1)
                                        }
                                    },
                                    onValueChangeFinished = { isScrubbing = false },
                                    colors =
                                        SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = Color.White,
                                            inactiveTrackColor = Color(0x33FFFFFF),
                                            activeTickColor = Color.Transparent,
                                            inactiveTickColor = Color.Transparent,
                                        ),
                                    thumb = { ReaderSliderThumb() },
                                    track = { sliderState ->
                                        SliderDefaults.Track(
                                            sliderState = sliderState,
                                            colors =
                                                SliderDefaults.colors(
                                                    activeTrackColor = Color.White,
                                                    inactiveTrackColor = Color(0x33FFFFFF),
                                                    activeTickColor = Color.Transparent,
                                                    inactiveTickColor = Color.Transparent,
                                                ),
                                            modifier = Modifier.height(12.dp),
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = state.pageCount > 1,
                                )
                                Box(
                                    modifier =
                                        Modifier.matchParentSize()
                                            .preciseSeekable(
                                                enabled = preciseSeeking && state.pageCount > 1,
                                                startFraction = { state.progress },
                                                onScrub = { value ->
                                                    isScrubbing = true
                                                    scrubValue = value
                                                    onInteraction()
                                                    onSeek(
                                                        (value * (state.pageCount - 1))
                                                            .roundToInt() + 1
                                                    )
                                                },
                                                onScrubEnd = { value ->
                                                    isScrubbing = false
                                                    scrubValue = value
                                                    onSeek(
                                                        (value * (state.pageCount - 1))
                                                            .roundToInt() + 1
                                                    )
                                                },
                                                onTap = { value ->
                                                    isScrubbing = false
                                                    scrubValue = value
                                                    onInteraction()
                                                    onSeek(
                                                        (value * (state.pageCount - 1))
                                                            .roundToInt() + 1
                                                    )
                                                },
                                            )
                                )
                            }
                            Text(
                                text = state.pageCount.toString().padStart(pageDigits, '0'),
                                style =
                                    MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        color = Color.White,
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderSliderThumb() {
    Box(
        modifier =
            Modifier.width(4.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White)
    )
}
