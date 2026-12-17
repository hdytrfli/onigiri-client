package dev.hdytrfli.onigiri.presentation.reader

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.hdytrfli.onigiri.R as AppR
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.settings.domain.SubtitleFonts
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.LocalRootPageContentInset
import dev.hdytrfli.onigiri.ui.components.PageTopBar
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonLineShape
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.Dimens
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.plus
import dev.hdytrfli.onigiri.ui.utils.pressScale

/** Reader font choice, using the same font list and preview style as the subtitle font setting. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderFontScreen(
    navigateBack: () -> Unit,
    viewModel: ReaderFontViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val fontsDir = remember { SubtitleFonts.fontsDir(context) }

    val defaultFonts = state.fonts.filter { it.family == SubtitleFonts.DEFAULT_FAMILY }
    val bundledFonts =
        state.fonts.filter {
            it.family != SubtitleFonts.DEFAULT_FAMILY && it.file?.parentFile == fontsDir
        }
    val systemFonts =
        state.fonts.filter {
            it.family != SubtitleFonts.DEFAULT_FAMILY && it.file?.parentFile != fontsDir
        }

    val contentPadding = PaddingValues(all = MaterialTheme.spacings.gutter)

    TopBarPageShell(
        topBar = {
            PageTopBar(
                title = stringResource(AppR.string.reader_font_title),
                onBack = navigateBack,
            )
        }
    ) {
        if (state.isLoading) {
            ReaderFontSkeleton(contentPadding)
            return@TopBarPageShell
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                contentPadding + PaddingValues(top = LocalRootPageContentInset.current),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            var sectionIndex = 0
            if (defaultFonts.isNotEmpty()) {
                val index = sectionIndex++
                item {
                    FontGroup(
                        titleRes = AppR.string.subtitle_font_section_default,
                        fonts = defaultFonts,
                        selectedFamily = state.selectedFamily,
                        onSelect = viewModel::select,
                        modifier =
                            Modifier.widthIn(max = Dimens.contentMaxWidth).appearOnLoad(index),
                    )
                }
            }
            if (bundledFonts.isNotEmpty()) {
                val index = sectionIndex++
                item {
                    FontGroup(
                        titleRes = AppR.string.subtitle_font_section_bundled,
                        fonts = bundledFonts,
                        selectedFamily = state.selectedFamily,
                        onSelect = viewModel::select,
                        modifier =
                            Modifier.widthIn(max = Dimens.contentMaxWidth).appearOnLoad(index),
                    )
                }
            }
            if (systemFonts.isNotEmpty()) {
                val index = sectionIndex++
                item {
                    FontGroup(
                        titleRes = AppR.string.subtitle_font_section_system,
                        fonts = systemFonts,
                        selectedFamily = state.selectedFamily,
                        onSelect = viewModel::select,
                        modifier =
                            Modifier.widthIn(max = Dimens.contentMaxWidth).appearOnLoad(index),
                    )
                }
            }
            val noteIndex = sectionIndex
            item {
                Text(
                    text = stringResource(AppR.string.reader_font_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier.widthIn(max = Dimens.contentMaxWidth)
                            .appearOnLoad(noteIndex)
                            .padding(horizontal = MaterialTheme.spacings.gutter),
                )
            }
        }
    }
}

/** Mirrors the reader font section cards until the available fonts finish loading. */
@Composable
private fun ReaderFontSkeleton(contentPadding: PaddingValues) {
    val skeleton = rememberSkeletonStyle()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding + PaddingValues(top = LocalRootPageContentInset.current),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.medium),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(2) { section ->
            Column(modifier = Modifier.widthIn(max = Dimens.contentMaxWidth)) {
                SkeletonBox(
                    modifier =
                        Modifier.padding(start = MaterialTheme.spacings.medium)
                            .width(if (section == 0) 112.dp else 146.dp)
                            .height(16.dp),
                    style = skeleton,
                    shape = SkeletonLineShape,
                )
                Spacer(modifier = Modifier.height(MaterialTheme.spacings.small))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                ) {
                    repeat(if (section == 0) 2 else 3) { index ->
                        Row(
                            modifier =
                                Modifier.fillMaxWidth().padding(MaterialTheme.spacings.medium),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SkeletonBox(
                                modifier =
                                    Modifier.weight(1f)
                                        .fillMaxWidth(if (index % 2 == 0) 0.46f else 0.6f)
                                        .height(18.dp),
                                style = skeleton,
                                shape = SkeletonLineShape,
                            )
                            Spacer(modifier = Modifier.size(MaterialTheme.spacings.small))
                            SkeletonBox(
                                modifier = Modifier.size(24.dp),
                                style = skeleton,
                                shape = CircleShape,
                            )
                        }
                        if (index < (if (section == 0) 1 else 2)) {
                            HorizontalDivider(color = DividerDefaults.color.copy(alpha = 0.2f))
                        }
                    }
                }
            }
        }
        item {
            SkeletonBox(
                modifier =
                    Modifier.widthIn(max = Dimens.contentMaxWidth).fillMaxWidth().height(14.dp),
                style = skeleton,
                shape = SkeletonLineShape,
            )
        }
    }
}

@Composable
private fun FontGroup(
    @StringRes titleRes: Int,
    fonts: List<SubtitleFonts.Font>,
    selectedFamily: String,
    onSelect: (SubtitleFonts.Font) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column {
        Text(
            text = stringResource(titleRes),
            modifier = Modifier.padding(start = MaterialTheme.spacings.medium),
            style = MaterialTheme.typography.titleSmall,
        )
        Spacer(modifier = Modifier.height(MaterialTheme.spacings.small))
        Card(
            modifier = modifier.animateContentSize(AppMotion.defaultSpatial()),
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
        ) {
            fonts.fastForEachIndexed { index, font ->
                FontRow(
                    font = font,
                    selected = font.family == selectedFamily,
                    onSelect = onSelect,
                )
                if (index < fonts.lastIndex) {
                    HorizontalDivider(color = DividerDefaults.color.copy(alpha = 0.2f))
                }
            }
        }
    }
}

@Composable
private fun FontRow(
    font: SubtitleFonts.Font,
    selected: Boolean,
    onSelect: (SubtitleFonts.Font) -> Unit,
) {
    val fontFamily =
        remember(font.file) {
            font.file?.let { file ->
                runCatching { FontFamily(android.graphics.Typeface.createFromFile(file)) }
                    .getOrNull()
            } ?: FontFamily.SansSerif
        }
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .pressScale(interactionSource, pressedScale = 0.985f)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                ) {
                    onSelect(font)
                }
                .padding(MaterialTheme.spacings.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = font.displayName,
            fontFamily = fontFamily,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(
                visible = selected,
                enter =
                    fadeIn(AppMotion.fadeIn) +
                        scaleIn(initialScale = 0.5f, animationSpec = AppMotion.fastSpatial()),
                exit =
                    fadeOut(AppMotion.fastEffects()) +
                        scaleOut(targetScale = 0.5f, animationSpec = AppMotion.fastSpatial()),
            ) {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_check),
                    contentDescription = stringResource(AppR.string.subtitle_font_selected),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(AppIconSize),
                )
            }
        }
    }
}

@PreviewScreenSizes
@Composable
private fun ReaderFontScreenPreview() {
    FindroidTheme {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "Geist", fontFamily = FontFamily.SansSerif)
            Text(text = "Libre Baskerville", fontFamily = FontFamily.Serif)
            Text(text = "Vollkorn", fontFamily = FontFamily.Serif)
        }
    }
}
