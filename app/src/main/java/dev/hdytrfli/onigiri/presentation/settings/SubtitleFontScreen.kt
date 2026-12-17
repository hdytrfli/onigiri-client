package dev.hdytrfli.onigiri.presentation.settings

import android.graphics.Typeface
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import dev.hdytrfli.onigiri.R
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.settings.domain.SubtitleFonts
import dev.hdytrfli.onigiri.ui.components.AppButtonVariant
import dev.hdytrfli.onigiri.ui.components.AppIconButton
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.LocalRootPageContentInset
import dev.hdytrfli.onigiri.ui.components.PageTopBar
import dev.hdytrfli.onigiri.ui.components.SkeletonBox
import dev.hdytrfli.onigiri.ui.components.SkeletonLineShape
import dev.hdytrfli.onigiri.ui.components.SkeletonStyle
import dev.hdytrfli.onigiri.ui.components.TopBarPageShell
import dev.hdytrfli.onigiri.ui.components.rememberSkeletonStyle
import dev.hdytrfli.onigiri.ui.theme.Dimens
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.appearOnLoad
import dev.hdytrfli.onigiri.ui.utils.plus
import dev.hdytrfli.onigiri.ui.utils.pressScale
import dev.hdytrfli.onigiri.utils.ObserveAsEvents

@Composable
fun SubtitleFontScreen(
    navigateBack: () -> Unit,
    viewModel: SubtitleFontViewModel = hiltViewModel(),
) {
    val context = LocalContext.current

    val state by viewModel.state.collectAsStateWithLifecycle()

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is SubtitleFontEvent.InvalidFontFile ->
                Toast.makeText(context, R.string.subtitle_font_import_error, Toast.LENGTH_SHORT)
                    .show()
        }
    }

    // Font files are frequently reported as "application/octet-stream", so no mime filter.
    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let(viewModel::importFont)
        }

    SubtitleFontScreenLayout(
        fonts = state.fonts,
        selectedFamily = state.selectedFamily,
        onBack = navigateBack,
        onSelect = viewModel::selectFont,
        onDelete = viewModel::deleteFont,
        onImport = { importLauncher.launch(arrayOf("*/*")) },
        isLoading = state.isLoading,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubtitleFontScreenLayout(
    fonts: List<SubtitleFonts.Font>,
    selectedFamily: String,
    onBack: () -> Unit,
    onSelect: (SubtitleFonts.Font) -> Unit,
    onDelete: (SubtitleFonts.Font) -> Unit,
    onImport: () -> Unit,
    isLoading: Boolean = false,
) {
    val context = LocalContext.current
    val contentPadding = PaddingValues(all = MaterialTheme.spacings.gutter)
    val fontsDir = remember { SubtitleFonts.fontsDir(context) }

    val defaultFonts = fonts.filter { it.family == SubtitleFonts.DEFAULT_FAMILY }
    // Bundled and imported fonts both live in the mpv font directory; only imported ones can be
    // removed, which is what separates them.
    val importedFonts = fonts.filter { it.removable }
    val bundledFonts = fonts.filter {
        !it.removable &&
            it.family != SubtitleFonts.DEFAULT_FAMILY &&
            it.file?.parentFile == fontsDir
    }
    val systemFonts = fonts.filter {
        !it.removable &&
            it.family != SubtitleFonts.DEFAULT_FAMILY &&
            it.file?.parentFile != fontsDir
    }

    TopBarPageShell(
        topBar = {
            PageTopBar(
                title = stringResource(R.string.subtitle_font_title),
                onBack = onBack,
            )
        }
    ) {
        if (isLoading) {
            SubtitleFontSkeleton(contentPadding)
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
                        titleRes = R.string.subtitle_font_section_default,
                        fonts = defaultFonts,
                        selectedFamily = selectedFamily,
                        onSelect = onSelect,
                        onDelete = onDelete,
                        modifier =
                            Modifier.widthIn(max = Dimens.contentMaxWidth).appearOnLoad(index),
                    )
                }
            }
            if (bundledFonts.isNotEmpty()) {
                val index = sectionIndex++
                item {
                    FontGroup(
                        titleRes = R.string.subtitle_font_section_bundled,
                        fonts = bundledFonts,
                        selectedFamily = selectedFamily,
                        onSelect = onSelect,
                        onDelete = onDelete,
                        modifier =
                            Modifier.widthIn(max = Dimens.contentMaxWidth).appearOnLoad(index),
                    )
                }
            }
            if (systemFonts.isNotEmpty()) {
                val index = sectionIndex++
                item {
                    FontGroup(
                        titleRes = R.string.subtitle_font_section_system,
                        fonts = systemFonts,
                        selectedFamily = selectedFamily,
                        onSelect = onSelect,
                        onDelete = onDelete,
                        modifier =
                            Modifier.widthIn(max = Dimens.contentMaxWidth).appearOnLoad(index),
                    )
                }
            }
            if (importedFonts.isNotEmpty()) {
                val index = sectionIndex++
                item {
                    FontGroup(
                        titleRes = R.string.subtitle_font_section_imported,
                        fonts = importedFonts,
                        selectedFamily = selectedFamily,
                        onSelect = onSelect,
                        onDelete = onDelete,
                        modifier =
                            Modifier.widthIn(max = Dimens.contentMaxWidth).appearOnLoad(index),
                    )
                }
            }
            val importIndex = sectionIndex++
            item {
                Card(
                    onClick = onImport,
                    modifier =
                        Modifier.widthIn(max = Dimens.contentMaxWidth).appearOnLoad(importIndex),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacings.medium),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(CoreR.drawable.ic_plus),
                            contentDescription = null,
                            modifier = Modifier.size(AppIconSize),
                        )
                        Spacer(modifier = Modifier.width(MaterialTheme.spacings.default))
                        Text(
                            text = stringResource(R.string.subtitle_font_import),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
            val noteIndex = sectionIndex
            item {
                Text(
                    text = stringResource(R.string.subtitle_font_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier =
                        Modifier.widthIn(max = Dimens.contentMaxWidth).appearOnLoad(noteIndex),
                )
            }
        }
    }
}

/** Mirrors the font section cards and their rows while the font list is read from disk. */
@Composable
private fun SubtitleFontSkeleton(contentPadding: PaddingValues) {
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
                            .width(if (section == 0) 112.dp else 142.dp)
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
                        SubtitleFontRowSkeleton(
                            skeleton = skeleton,
                            nameFraction = if (index % 2 == 0) 0.44f else 0.58f,
                        )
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
                    Modifier.widthIn(max = Dimens.contentMaxWidth).fillMaxWidth().height(64.dp),
                style = skeleton,
                shape = MaterialTheme.shapes.medium,
            )
        }
    }
}

@Composable
private fun SubtitleFontRowSkeleton(skeleton: SkeletonStyle, nameFraction: Float) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacings.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkeletonBox(
            modifier = Modifier.weight(1f).fillMaxWidth(nameFraction).height(18.dp),
            style = skeleton,
            shape = SkeletonLineShape,
        )
        Spacer(Modifier.width(MaterialTheme.spacings.small))
        SkeletonBox(modifier = Modifier.size(24.dp), style = skeleton, shape = CircleShape)
    }
}

/** A titled card of selectable font rows, matching the settings cards' look. */
@Composable
private fun FontGroup(
    @StringRes titleRes: Int,
    fonts: List<SubtitleFonts.Font>,
    selectedFamily: String,
    onSelect: (SubtitleFonts.Font) -> Unit,
    onDelete: (SubtitleFonts.Font) -> Unit,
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
                    onDelete = onDelete,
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
    onDelete: (SubtitleFonts.Font) -> Unit,
) {
    val fontFamily =
        remember(font.file) {
            font.file?.let { file ->
                runCatching { FontFamily(Typeface.createFromFile(file)) }.getOrNull()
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
                    contentDescription = stringResource(R.string.subtitle_font_selected),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(AppIconSize),
                )
            }
        }
        if (font.removable) {
            AppIconButton(
                onClick = { onDelete(font) },
                variant = AppButtonVariant.Ghost,
                content = {
                    Icon(
                        painter = painterResource(CoreR.drawable.ic_trash),
                        contentDescription = stringResource(R.string.subtitle_font_delete),
                        modifier = Modifier.size(AppIconSize),
                    )
                },
            )
        }
    }
}

@PreviewScreenSizes
@Composable
private fun SubtitleFontScreenLayoutPreview() {
    FindroidTheme {
        SubtitleFontScreenLayout(
            fonts =
                listOf(
                    SubtitleFonts.Font("sans-serif", "Default (Roboto)", file = null),
                    SubtitleFonts.Font("Geist", "Geist", file = null),
                    SubtitleFonts.Font("Vollkorn", "Vollkorn", file = null),
                ),
            selectedFamily = "sans-serif",
            onBack = {},
            onSelect = {},
            onDelete = {},
            onImport = {},
        )
    }
}
