package dev.hdytrfli.onigiri.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
 *
 * In phone-portrait sheet mode the items sit in a card under a group label; [groupLabel] defaults
 * to the shared "Actions" string so every menu has a label above its card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    description: String? = null,
    groupLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (useBottomSheetForPopups()) {
        if (expanded) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val sheetTitle = title ?: stringResource(CoreR.string.more_options)
            val sheetDescription = description ?: stringResource(CoreR.string.menu_options_summary)
            val sheetGroupLabel = groupLabel ?: stringResource(CoreR.string.item_actions_group)
            ModalBottomSheet(
                onDismissRequest = onDismissRequest,
                sheetState = sheetState,
                dragHandle = null,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                scrimColor = popupScrimColor(),
                containerColor = MaterialTheme.colorScheme.background,
                tonalElevation = 0.dp,
            ) {
                CompositionLocalProvider(
                    LocalMenuSheetItem provides true,
                    LocalSheetOptionRow provides true,
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                        DialogHeader(
                            title = sheetTitle,
                            description = sheetDescription,
                            sheet = true,
                        )
                        SheetGroup(label = sheetGroupLabel) { content() }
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
 * A single action row in a dropdown menu: the optional icon on the left beside the label, matching
 * every other option row in the app. Entries without an icon (e.g. tab pickers) tint the label when
 * [selected] instead of drawing a check mark.
 *
 * Uses the same row height/padding contract as [AppOptionRow].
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
            Modifier.heightIn(min = OptionRowDefaults.MinHeight)
                .then(
                    if (sheet) {
                        Modifier.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                    } else {
                        Modifier
                    }
                ),
        contentPadding =
            PaddingValues(
                horizontal =
                    if (sheet) {
                        OptionRowDefaults.SheetHorizontalPadding
                    } else {
                        OptionRowDefaults.DialogHorizontalPadding
                    },
                vertical = OptionRowDefaults.VerticalPadding,
            ),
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
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon =
            icon?.let { drawableId ->
                {
                    Icon(
                        painter = painterResource(drawableId),
                        contentDescription = null,
                        modifier = Modifier.size(OptionRowDefaults.IconSize),
                        tint = iconTint ?: LocalContentColor.current,
                    )
                }
            },
        enabled = enabled,
        onClick = onClick,
    )
}
