package dev.hdytrfli.onigiri.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.ui.theme.spacings

/**
 * Shared metrics for every option/action/menu row in sheets, dialogs and menus, so all of them
 * share the same height, padding and icon size.
 */
object OptionRowDefaults {
    /** Minimum height of one option/action/menu row; multi-line labels can grow past it. */
    val MinHeight = 56.dp

    /** Row horizontal inset when the row sits inside a sheet card (the card adds 12dp outside). */
    val SheetHorizontalPadding = 12.dp

    /** Row horizontal inset when the row sits directly in a dialog card, aligned to the header. */
    val DialogHorizontalPadding = 24.dp

    val VerticalPadding = 16.dp
    val IconSize = 24.dp
    val IconSpacing = 16.dp
    val TrailingSpacing = 16.dp
}

/** Phone-portrait bottom sheets group option rows into one card with dividers. */
val LocalSheetOptionRow = compositionLocalOf { false }

@Composable
fun Modifier.sheetOptionGroup(): Modifier =
    if (LocalSheetOptionRow.current) {
        padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    } else {
        this
    }

/** Group label that sits outside and above an option/menu card. */
@Composable
fun SheetGroupLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(
                    start = 24.dp,
                    end = 24.dp,
                    top = MaterialTheme.spacings.extraSmall,
                    bottom = MaterialTheme.spacings.extraSmall,
                ),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A labelled option group: the shared group label above a [SheetOptionGroup]. */
@Composable
fun SheetGroup(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        SheetGroupLabel(text = label)
        SheetOptionGroup(content = content)
    }
}

@Composable
fun SheetOptionGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheet = LocalSheetOptionRow.current
    Column(
        modifier = modifier.fillMaxWidth().then(Modifier.sheetOptionGroup()),
        verticalArrangement = if (sheet) Arrangement.spacedBy(1.dp) else Arrangement.Top,
        content = content,
    )
}

/**
 * One row in a dialog that offers options, styled like the player sheet's track list: an optional
 * leading icon, the label, and a trailing check mark for the current selection.
 *
 * Every option dialog uses this - single select, multi select, sort by and storage - so they all
 * share one row instead of each drawing its own control.
 */
@Composable
fun AppOptionRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    @DrawableRes iconDrawableId: Int? = null,
    showCheck: Boolean = true,
    role: Role? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val sheet = LocalSheetOptionRow.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = OptionRowDefaults.MinHeight)
                .then(
                    if (sheet) {
                        Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
                    } else {
                        Modifier
                    }
                )
                .selectable(selected = selected, role = role, onClick = onClick)
                .padding(
                    horizontal =
                        if (sheet) {
                            OptionRowDefaults.SheetHorizontalPadding
                        } else {
                            OptionRowDefaults.DialogHorizontalPadding
                        },
                    vertical = OptionRowDefaults.VerticalPadding,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconDrawableId != null) {
            Icon(
                painter = painterResource(iconDrawableId),
                contentDescription = null,
                modifier = Modifier.size(OptionRowDefaults.IconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
            Spacer(modifier = Modifier.width(OptionRowDefaults.IconSpacing))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(OptionRowDefaults.TrailingSpacing))
            trailingContent()
        } else if (showCheck) {
            Spacer(modifier = Modifier.width(OptionRowDefaults.TrailingSpacing))
            Icon(
                painter = painterResource(CoreR.drawable.ic_check),
                contentDescription = null,
                modifier =
                    Modifier.size(OptionRowDefaults.IconSize).alpha(if (selected) 1f else 0f),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
