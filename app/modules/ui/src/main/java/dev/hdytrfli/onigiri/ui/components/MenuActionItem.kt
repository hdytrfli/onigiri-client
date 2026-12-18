package dev.hdytrfli.onigiri.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.ui.theme.actionLabel
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.pressHighlight

private val LocalMenuSheetItem = compositionLocalOf { false }

/**
 * The app's menu: a bottom sheet in phone portrait and the shared dialog on wider layouts, using
 * the same option-card rows in both. Items are [MenuActionItem]s.
 *
 * [groupLabel] defaults to the shared "Actions" string so every menu has a label above its card.
 */
@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    description: String? = null,
    groupLabel: String? = null,
    grouped: Boolean = false,
    defaultExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetTitle = title ?: stringResource(CoreR.string.more_options)
    val sheetDescription = description ?: stringResource(CoreR.string.menu_options_summary)
    val sheetGroupLabel = groupLabel ?: stringResource(CoreR.string.item_actions_group)

    if (useBottomSheetForPopups()) {
        if (expanded) {
            PopupBottomSheet(
                onDismissRequest = onDismissRequest,
                modifier = modifier,
                defaultExpanded = defaultExpanded,
            ) {
                CompositionLocalProvider(
                    LocalMenuSheetItem provides true,
                    LocalSheetOptionRow provides true,
                ) {
                    Column(
                        modifier =
                            Modifier.fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 24.dp)
                    ) {
                        DialogHeader(
                            title = sheetTitle,
                            description = sheetDescription,
                            sheet = true,
                            hasDragHandle = true,
                        )
                        if (grouped) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement =
                                    Arrangement.spacedBy(MaterialTheme.spacings.small),
                            ) {
                                content()
                            }
                        } else {
                            SheetGroup(label = sheetGroupLabel) { content() }
                        }
                    }
                }
            }
        }
        return
    }

    if (expanded) {
        CompositionLocalProvider(LocalMenuSheetItem provides true) {
            BaseDialog(
                title = sheetTitle,
                description = sheetDescription,
                onDismiss = onDismissRequest,
            ) { _ ->
                if (grouped) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacings.small),
                    ) {
                        content()
                    }
                } else {
                    SheetGroup(label = sheetGroupLabel) { content() }
                }
            }
        }
    }
}

/**
 * A single action row in a menu: the optional icon on the left beside the label, matching every
 * other option row in the app. Entries without an icon (e.g. tab pickers) tint the label when
 * [selected] instead of drawing a check mark.
 *
 * Uses the same row height, padding and icon/text spacing contract as [AppOptionRow].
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
    val contentAlpha = if (enabled) 1f else 0.38f
    val textColor =
        when {
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha)
            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
        }
    val resolvedIconTint =
        (iconTint ?: MaterialTheme.colorScheme.onSurface).copy(alpha = contentAlpha)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = OptionRowDefaults.MinHeight)
                .then(
                    if (sheet) {
                        Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
                    } else {
                        Modifier
                    }
                )
                .pressHighlight(interactionSource, enabled = enabled)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(
                    horizontal = OptionRowDefaults.SheetHorizontalPadding,
                    vertical = OptionRowDefaults.VerticalPadding,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(OptionRowDefaults.IconSize),
                tint = resolvedIconTint,
            )
            Spacer(modifier = Modifier.width(OptionRowDefaults.IconSpacing))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.actionLabel,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
