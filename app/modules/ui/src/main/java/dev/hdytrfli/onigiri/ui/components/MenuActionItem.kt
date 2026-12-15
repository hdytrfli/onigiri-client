package dev.hdytrfli.onigiri.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR

/** Bottom-sheet menu rows align their content with the 24dp sheet header. */
private val LocalMenuSheetItem = compositionLocalOf { false }

/** Width shared by the app's dropdown menus, including the editor's per-tile menu. */
val MenuWidth = 220.dp

/** The gap between a dropdown's trigger and its menu, so the menu doesn't touch the button. */
private val MenuOffset = DpOffset(x = 0.dp, y = 8.dp)

/**
 * The app's dropdown menu: the shared [MenuWidth] popup, so every menu in the app has the same
 * footprint. Items are [MenuActionItem]s.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (useBottomSheetForPopups()) {
        if (expanded) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val sheetTitle = title ?: stringResource(CoreR.string.more_options)
            val sheetDescription = description ?: stringResource(CoreR.string.menu_options_summary)
            ModalBottomSheet(
                onDismissRequest = onDismissRequest,
                sheetState = sheetState,
                dragHandle = null,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                scrimColor = popupScrimColor(),
                containerColor = MaterialTheme.colorScheme.background,
                tonalElevation = 0.dp,
            ) {
                CompositionLocalProvider(LocalMenuSheetItem provides true) {
                    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                        DialogHeader(
                            title = sheetTitle,
                            description = sheetDescription,
                            sheet = true,
                        )
                        Column(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, top = 4.dp)
                                    .clip(MaterialTheme.shapes.extraLarge)
                                    .background(
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                    ),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                            content = content,
                        )
                    }
                }
            }
        }
        return
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.width(MenuWidth),
        offset = MenuOffset,
        content = content,
    )
}

/**
 * A single action row in a dropdown menu: the label on the left, its icon trailing (like every
 * other menu in the app). The icon is optional for entries without one (e.g. tab pickers), where
 * [selected] tints the label instead of drawing any check mark.
 */
@Composable
fun MenuActionItem(
    label: String,
    onClick: () -> Unit,
    icon: Int? = null,
    enabled: Boolean = true,
    selected: Boolean = false,
    iconTint: Color? = null,
) {
    val sheet = LocalMenuSheetItem.current
    DropdownMenuItem(
        modifier =
            if (sheet) {
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)
            } else {
                Modifier
            },
        contentPadding =
            if (sheet) {
                PaddingValues(horizontal = 12.dp)
            } else {
                MenuDefaults.DropdownMenuItemContentPadding
            },
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color =
                    if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Unspecified
                    },
            )
        },
        trailingIcon =
            icon?.let { drawableId ->
                {
                    Icon(
                        painter = painterResource(drawableId),
                        contentDescription = null,
                        tint = iconTint ?: LocalContentColor.current,
                    )
                }
            },
        enabled = enabled,
        onClick = onClick,
    )
}
