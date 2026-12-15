package dev.hdytrfli.onigiri.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR

/** Phone-portrait bottom sheets group option rows into one card with dividers. */
internal val LocalSheetOptionRow = compositionLocalOf { false }

@Composable
fun Modifier.sheetOptionGroup(): Modifier =
    if (LocalSheetOptionRow.current) {
        padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    } else {
        this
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
                .then(
                    if (sheet) {
                        Modifier.background(MaterialTheme.colorScheme.surfaceContainer)
                    } else {
                        Modifier
                    }
                )
                .selectable(selected = selected, role = role, onClick = onClick)
                .padding(horizontal = if (sheet) 12.dp else 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!sheet && iconDrawableId != null) {
            Icon(
                painter = painterResource(iconDrawableId),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
            Spacer(modifier = Modifier.width(16.dp))
        }

        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )

        if (sheet && iconDrawableId != null) {
            Spacer(modifier = Modifier.width(16.dp))
            Icon(
                painter = painterResource(iconDrawableId),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }

        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(16.dp))
            trailingContent()
        } else if (showCheck) {
            Spacer(modifier = Modifier.width(16.dp))
            Icon(
                painter = painterResource(CoreR.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(24.dp).alpha(if (selected) 1f else 0f),
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
