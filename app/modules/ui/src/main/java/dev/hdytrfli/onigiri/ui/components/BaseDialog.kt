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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import dev.hdytrfli.onigiri.ui.theme.Dimens
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme
import dev.hdytrfli.onigiri.ui.theme.spacings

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
    content: (@Composable ColumnScope.(contentPadding: PaddingValues) -> Unit)? = null,
) {
    BaseDialogImpl(
        title = title,
        onDismiss = onDismiss,
        description = description,
        negativeButton = null,
        positiveButton = null,
        content = content,
    )
}

@Composable
fun BaseDialog(
    title: String,
    onDismiss: () -> Unit,
    description: String? = null,
    positiveButton: @Composable () -> Unit,
    content: (@Composable ColumnScope.(contentPadding: PaddingValues) -> Unit)? = null,
) {
    BaseDialogImpl(
        title = title,
        onDismiss = onDismiss,
        description = description,
        negativeButton = null,
        positiveButton = positiveButton,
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
    content: (@Composable ColumnScope.(contentPadding: PaddingValues) -> Unit)? = null,
) {
    BaseDialogImpl(
        title = title,
        onDismiss = onDismiss,
        description = description,
        negativeButton = negativeButton,
        positiveButton = positiveButton,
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

/** Dialog dim and bottom-sheet scrim share the same alpha for a consistent backdrop. */
internal const val PopupScrimAlpha = 0.65f

@Composable
internal fun popupScrimColor(): Color =
    MaterialTheme.colorScheme.scrim.copy(alpha = PopupScrimAlpha)

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun BaseDialogImpl(
    title: String,
    onDismiss: () -> Unit,
    description: String?,
    negativeButton: (@Composable () -> Unit)?,
    positiveButton: (@Composable () -> Unit)?,
    content: (@Composable ColumnScope.(contentPadding: PaddingValues) -> Unit)?,
) {
    if (useBottomSheetForPopups()) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            dragHandle = null,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            scrimColor = popupScrimColor(),
            containerColor = MaterialTheme.colorScheme.background,
            tonalElevation = 0.dp,
        ) {
            SheetDialogContent(
                title = title,
                description = description,
                negativeButton = negativeButton,
                positiveButton = positiveButton,
                content = content,
            )
        }
        return
    }

    Dialog(onDismissRequest = onDismiss) {
        val view = LocalView.current
        SideEffect { (view.parent as? DialogWindowProvider)?.window?.setDimAmount(PopupScrimAlpha) }
        Column(modifier = Modifier.widthIn(max = Dimens.dialogMaxWidth).fillMaxWidth()) {
            Card(
                modifier =
                    Modifier.fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = Dimens.dialogCompactMaxHeight),
                shape = RoundedCornerShape(28.dp),
                colors =
                    CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
            ) {
                Column {
                    DialogHeader(title = title, description = description, sheet = true)
                    if (content != null) {
                        CompositionLocalProvider(LocalSheetOptionRow provides true) {
                            Column(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .padding(bottom = 16.dp)
                            ) {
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

@Composable
private fun SheetDialogContent(
    title: String,
    description: String?,
    negativeButton: (@Composable () -> Unit)?,
    positiveButton: (@Composable () -> Unit)?,
    content: (@Composable ColumnScope.(contentPadding: PaddingValues) -> Unit)?,
) {
    val hasActions = negativeButton != null || positiveButton != null
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = if (hasActions) 0.dp else 24.dp)) {
        DialogHeader(title = title, description = description, sheet = true)
        if (content != null) {
            Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                CompositionLocalProvider(LocalSheetOptionRow provides true) {
                    content(PaddingValues(24.dp))
                }
            }
        }
        if (hasActions) {
            Row(
                modifier =
                    Modifier.fillMaxWidth()
                        .padding(
                            start = 24.dp,
                            end = 24.dp,
                            top = MaterialTheme.spacings.medium,
                            bottom = 24.dp,
                        ),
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
    }
}

@Composable
internal fun DialogHeader(title: String, description: String?, sheet: Boolean = false) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    top = if (sheet) 24.dp else 20.dp,
                    bottom = if (sheet) 16.dp else 20.dp,
                )
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (sheet) FontWeight.SemiBold else null,
        )
        if (!description.isNullOrBlank() && description != title) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style =
                    if (sheet) {
                        MaterialTheme.typography.bodyMedium
                    } else {
                        MaterialTheme.typography.bodySmall
                    },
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
