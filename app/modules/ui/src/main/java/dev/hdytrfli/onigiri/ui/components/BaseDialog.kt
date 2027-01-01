package dev.hdytrfli.onigiri.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import dev.hdytrfli.onigiri.ui.theme.Dimens
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The one dialog in the app.
 *
 * The card holds the title, an optional one-line-of-context description and the content. Actions
 * sit outside the card, anchored to its bottom-right, so the dialog body stays content-only.
 *
 * @param description a short explanation; it is suppressed when blank or equal to [title].
 * @param actions the action buttons (use [AppButton]); omit for dialogs dismissed another way.
 */
@Composable
fun BaseDialog(
    title: String,
    onDismiss: () -> Unit,
    description: String? = null,
    scrollable: Boolean = false,
    content: (@Composable ColumnScope.(contentPadding: PaddingValues) -> Unit)? = null,
) {
    BaseDialogImpl(
        title = title,
        onDismiss = onDismiss,
        description = description,
        negativeButton = null,
        positiveButton = null,
        scrollable = scrollable,
        content = content,
    )
}

@Composable
fun BaseDialog(
    title: String,
    onDismiss: () -> Unit,
    description: String? = null,
    positiveButton: @Composable () -> Unit,
    scrollable: Boolean = false,
    content: (@Composable ColumnScope.(contentPadding: PaddingValues) -> Unit)? = null,
) {
    BaseDialogImpl(
        title = title,
        onDismiss = onDismiss,
        description = description,
        negativeButton = null,
        positiveButton = positiveButton,
        scrollable = scrollable,
        content = content,
    )
}

@Composable
fun BaseDialog(
    title: String,
    onDismiss: () -> Unit,
    description: String? = null,
    negativeButton: @Composable () -> Unit,
    positiveButton: @Composable () -> Unit,
    scrollable: Boolean = false,
    content: (@Composable ColumnScope.(contentPadding: PaddingValues) -> Unit)? = null,
) {
    BaseDialogImpl(
        title = title,
        onDismiss = onDismiss,
        description = description,
        negativeButton = negativeButton,
        positiveButton = positiveButton,
        scrollable = scrollable,
        content = content,
    )
}

/** Phone portrait uses bottom sheets for dialogs/menus; tablets and landscape keep popups. */
@Composable
internal fun useBottomSheetForPopups(): Boolean {
    val configuration = LocalConfiguration.current
    return configuration.smallestScreenWidthDp < 600 &&
        configuration.orientation == Configuration.ORIENTATION_PORTRAIT
}

/** Shared corner radius of the outer popup surface (bottom sheet / dialog card). */
internal val PopupSurfaceRadius = dev.hdytrfli.onigiri.ui.theme.Radius.sheet

/** Compact drag indicator for bottom sheets: keeps the sheet header close to the top edge. */
@Composable
internal fun PopupSheetDragHandle() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier.size(width = 32.dp, height = 4.dp)
                    .background(
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(50),
                    )
        )
    }
}

/** Dialog dim and bottom-sheet scrim share the same alpha for a consistent backdrop. */
internal const val PopupScrimAlpha = 0.65f

/**
 * Scrim opacity while the sheet is fully collapsed; it rises to [PopupScrimAlpha] at open height.
 */
private const val SheetScrimMinAlpha = 0.1f

@Composable
internal fun popupScrimColor(): Color =
    MaterialTheme.colorScheme.scrim.copy(alpha = PopupScrimAlpha)

/** Shared corner radius of the scrollable body viewport inside every sheet. */
private val SheetBodyShape = RoundedCornerShape(16.dp)

/** Maximum height of the scrollable body inside a sheet, keeping the header and footer visible. */
@Composable
fun rememberSheetBodyMaxHeight(): Dp {
    val screenHeight = LocalConfiguration.current.screenHeightDp
    return remember(screenHeight) { (screenHeight.dp - 280.dp).coerceAtLeast(200.dp) }
}

/**
 * The one layout contract for every bottom sheet: a drag handle and header stay fixed at the top,
 * the body is capped to [rememberSheetBodyMaxHeight] and clipped with a rounded overflow mask, and
 * optional footer actions stay pinned below the body so they never scroll away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheetScaffold(
    title: String,
    description: String?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    defaultExpanded: Boolean = false,
    footer: (@Composable () -> Unit)? = null,
    scrollable: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val maxBodyHeight = rememberSheetBodyMaxHeight()
    PopupBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        defaultExpanded = defaultExpanded,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            DialogHeader(
                title = title,
                description = description,
                sheet = true,
                hasDragHandle = true,
            )
            val bodyModifier =
                Modifier.fillMaxWidth().heightIn(max = maxBodyHeight).clip(SheetBodyShape)
            if (scrollable) {
                Column(
                    modifier = bodyModifier.verticalScroll(rememberScrollState()),
                    content = content,
                )
            } else {
                Column(modifier = bodyModifier, content = content)
            }
            if (footer != null) {
                Spacer(modifier = Modifier.height(12.dp))
                footer()
                Spacer(modifier = Modifier.height(16.dp))
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

/**
 * Phone-portrait bottom sheet built on Material 3's ModalBottomSheet: standard partial/full
 * expansion, velocity-aware drag gestures, content-first nested scrolling (dragging down past the
 * top of the content dismisses the sheet), edge-to-edge insets and accessibility support.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PopupBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    defaultExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = defaultExpanded)
    val scrimColor = popupScrimColor()
    val scrimArgb = scrimColor.toArgb()
    var sheetHeightPx by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.onSizeChanged { sheetHeightPx = it.height },
        sheetState = sheetState,
        dragHandle = { PopupSheetDragHandle() },
        shape =
            RoundedCornerShape(
                topStart = PopupSurfaceRadius,
                topEnd = PopupSurfaceRadius,
            ),
        // The built-in scrim only cares whether the target is Hidden, which caused the backdrop
        // to switch abruptly near the dismiss threshold. Draw our own position-linked scrim on the
        // dialog window instead; the transparent built-in scrim still handles outside dismissal.
        scrimColor = Color.Transparent,
        containerColor = MaterialTheme.colorScheme.background,
        tonalElevation = 0.dp,
        content = {
            val dialogView = LocalView.current
            LaunchedEffect(sheetState, sheetHeightPx, scrimArgb) {
                var lastAlpha = -1f
                while (true) {
                    withFrameNanos {}
                    val root = dialogView.rootView
                    val fullHeight = root.height.toFloat()
                    if (fullHeight <= 0f || sheetHeightPx <= 0) continue
                    val offset = runCatching { sheetState.requireOffset() }.getOrNull() ?: continue
                    if (offset.isNaN()) continue
                    val visibleHeight = (fullHeight - offset).coerceIn(0f, fullHeight)
                    val defaultVisibleHeight =
                        min(sheetHeightPx.toFloat(), fullHeight / 2f).coerceAtLeast(1f)
                    val fraction = (visibleHeight / defaultVisibleHeight).coerceIn(0f, 1f)
                    val alpha =
                        SheetScrimMinAlpha + (PopupScrimAlpha - SheetScrimMinAlpha) * fraction
                    if (kotlin.math.abs(alpha - lastAlpha) > 0.002f) {
                        lastAlpha = alpha
                        root.setBackgroundColor(
                            android.graphics.Color.argb(
                                (alpha * 255f).roundToInt().coerceIn(0, 255),
                                android.graphics.Color.red(scrimArgb),
                                android.graphics.Color.green(scrimArgb),
                                android.graphics.Color.blue(scrimArgb),
                            )
                        )
                    }
                }
            }
            content()
        },
    )
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun BaseDialogImpl(
    title: String,
    onDismiss: () -> Unit,
    description: String?,
    negativeButton: (@Composable () -> Unit)?,
    positiveButton: (@Composable () -> Unit)?,
    scrollable: Boolean,
    content: (@Composable ColumnScope.(contentPadding: PaddingValues) -> Unit)?,
) {
    if (useBottomSheetForPopups()) {
        SheetDialogContent(
            title = title,
            description = description,
            onDismiss = onDismiss,
            negativeButton = negativeButton,
            positiveButton = positiveButton,
            content = content,
        )
        return
    }

    Dialog(onDismissRequest = onDismiss) {
        val view = LocalView.current
        SideEffect { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(PopupScrimAlpha) }
        Column(modifier = Modifier.widthIn(max = rememberDialogMaxWidth()).fillMaxWidth()) {
            Card(
                modifier = Modifier.fillMaxWidth().heightIn(max = rememberDialogCardMaxHeight()),
                shape = RoundedCornerShape(PopupSurfaceRadius),
                colors =
                    CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
            ) {
                Column {
                    DialogHeader(title = title, description = description, sheet = true)
                    if (content != null) {
                        CompositionLocalProvider(LocalSheetOptionRow provides true) {
                            // The body is only measured with a bounded height here, so callers with
                            // their own scrollable body (language pickers, lists) keep working and
                            // tall menus opt into scrolling instead of losing their last rows.
                            val bodyModifier =
                                Modifier.fillMaxWidth()
                                    .then(
                                        if (scrollable) {
                                            Modifier.verticalScroll(rememberScrollState())
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(bottom = 16.dp)
                            Column(modifier = bodyModifier) {
                                content(
                                    PaddingValues(
                                        start = 24.dp,
                                        end = 24.dp,
                                        top = 24.dp,
                                        bottom = 8.dp,
                                    )
                                )
                            }
                        }
                    }
                }
            }

            DialogActions(
                negativeButton = negativeButton,
                positiveButton = positiveButton,
            )
        }
    }
}

/** Room reserved under the card for [DialogActions], keeping the dialog inside the window. */
private val DialogActionsHeight = 72.dp

/** Space kept free around the dialog window: platform margins plus system bars. */
private val DialogWindowMargin = 96.dp

/** Share of the page's content width a dialog card may use. */
private const val DialogWidthFraction = 0.8f

/**
 * Width budget of the dialog card: a share of the page content width, which follows the window the
 * way [PageContent] does - the full width of a phone, the shared column once there is more of it -
 * so a dialog never outgrows the settings page it opens from.
 */
@Composable
private fun rememberDialogMaxWidth(): Dp {
    val screenWidth = LocalConfiguration.current.screenWidthDp
    return remember(screenWidth) {
        (screenWidth.dp - MaterialTheme.spacings.gutter * 2).coerceIn(
            0.dp,
            Dimens.contentColumnMaxWidth,
        ) * DialogWidthFraction
    }
}

/** The card never grows past this share of the screen, however long its content is. */
private const val DialogMaxHeightFraction = 0.6f

/**
 * Height budget of the dialog card. Dialog content is measured with unbounded height, so a fixed
 * budget from the app window keeps scrollable bodies bounded and the actions row on screen. The
 * card may use at most [DialogMaxHeightFraction] of the screen height, whichever is smaller than
 * the room left once the action row and the window margins are accounted for.
 */
@Composable
private fun rememberDialogCardMaxHeight(): Dp {
    val screenHeight = LocalConfiguration.current.screenHeightDp
    return remember(screenHeight) {
        (screenHeight.dp * DialogMaxHeightFraction)
            .coerceAtMost(screenHeight.dp - DialogActionsHeight - DialogWindowMargin)
            .coerceAtLeast(240.dp)
    }
}

@Composable
private fun SheetDialogContent(
    title: String,
    description: String?,
    onDismiss: () -> Unit,
    negativeButton: (@Composable () -> Unit)?,
    positiveButton: (@Composable () -> Unit)?,
    content: (@Composable ColumnScope.(contentPadding: PaddingValues) -> Unit)?,
) {
    val hasActions = negativeButton != null || positiveButton != null
    val footer: (@Composable () -> Unit)? =
        if (hasActions) {
            {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (negativeButton != null) {
                        Box(
                            modifier = Modifier.weight(1f),
                            propagateMinConstraints = true,
                            contentAlignment = Alignment.Center,
                        ) {
                            negativeButton()
                        }
                    }
                    if (positiveButton != null) {
                        Box(
                            modifier = Modifier.weight(1f),
                            propagateMinConstraints = true,
                            contentAlignment = Alignment.Center,
                        ) {
                            positiveButton()
                        }
                    }
                }
            }
        } else {
            null
        }
    AppSheetScaffold(
        title = title,
        description = description,
        onDismissRequest = onDismiss,
        footer = footer,
    ) {
        if (content != null) {
            CompositionLocalProvider(LocalSheetOptionRow provides true) {
                content(PaddingValues(24.dp))
            }
        }
    }
}

@Composable
fun DialogHeader(
    title: String,
    description: String?,
    sheet: Boolean = false,
    hasDragHandle: Boolean = false,
) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    top =
                        when {
                            hasDragHandle -> 8.dp
                            sheet -> 24.dp
                            else -> 20.dp
                        },
                    bottom = if (sheet) 16.dp else 20.dp,
                )
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.asLabelStyle(),
        )
        if (!description.isNullOrBlank() && description != title) {
            Spacer(LabelSublabelDefaults.Gap)
            Text(
                text = description,
                style =
                    (if (sheet) {
                            MaterialTheme.typography.bodyMedium
                        } else {
                            MaterialTheme.typography.bodySmall
                        })
                        .asSublabelStyle(),
                color =
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = if (sheet) 0.85f else 1f
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DialogActions(
    negativeButton: (@Composable () -> Unit)?,
    positiveButton: (@Composable () -> Unit)?,
) {
    if (negativeButton != null || positiveButton != null) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (negativeButton != null) negativeButton()
            if (positiveButton != null) positiveButton()
        }
    }
}

@Preview
@Composable
private fun BaseDialogPreview() {
    FindroidTheme {
        BaseDialog(title = "Dialog Title", onDismiss = {}) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Red))
        }
    }
}

@Preview
@Composable
private fun BaseDialogButtonsPreview() {
    FindroidTheme {
        BaseDialog(
            title = "Dialog Title",
            description = "A short explanation that stays on one or two lines.",
            onDismiss = {},
            negativeButton = {
                AppButton(onClick = {}, variant = AppButtonVariant.Secondary) { Text("Cancel") }
            },
            positiveButton = { AppButton(onClick = {}) { Text("Confirm") } },
        ) {
            Box(modifier = Modifier.fillMaxSize().weight(1f, fill = false).background(Color.Red))
        }
    }
}
