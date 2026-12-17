package dev.hdytrfli.onigiri.presentation.settings.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.ui.components.LocalSheetOptionRow
import dev.hdytrfli.onigiri.ui.components.OptionRowDefaults
import dev.hdytrfli.onigiri.ui.theme.actionLabel
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.pressHighlight

/**
 * A selectable option row for settings dialogs, matching the shared option row's layout with a
 * springy check indicator in the app's motion language.
 */
@Composable
internal fun SettingsOptionRow(
    text: String,
    onClick: () -> Unit,
    selected: Boolean,
    modifier: Modifier = Modifier,
    @DrawableRes iconDrawableId: Int? = null,
    role: Role? = null,
) {
    val sheet = LocalSheetOptionRow.current
    val interactionSource = remember { MutableInteractionSource() }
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
                .pressHighlight(interactionSource)
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = role,
                    onClick = onClick,
                )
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
                tint = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.width(OptionRowDefaults.IconSpacing))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.actionLabel,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.width(OptionRowDefaults.TrailingSpacing))
        Box(
            modifier = Modifier.size(OptionRowDefaults.IconSize),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = selected,
                enter =
                    fadeIn(AppMotion.fastEffects()) +
                        scaleIn(initialScale = 0.5f, animationSpec = AppMotion.fastSpatial()),
                exit =
                    fadeOut(AppMotion.fastEffects()) +
                        scaleOut(targetScale = 0.5f, animationSpec = AppMotion.fastSpatial()),
            ) {
                Icon(
                    painter = painterResource(CoreR.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(OptionRowDefaults.IconSize),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
