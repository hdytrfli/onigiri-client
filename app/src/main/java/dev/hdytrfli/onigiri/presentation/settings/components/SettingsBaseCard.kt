package dev.hdytrfli.onigiri.presentation.settings.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.settings.presentation.models.Preference
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.LabelSublabelDefaults
import dev.hdytrfli.onigiri.ui.components.asLabelStyle
import dev.hdytrfli.onigiri.ui.components.asSublabelStyle
import dev.hdytrfli.onigiri.ui.theme.actionLabel
import dev.hdytrfli.onigiri.ui.theme.spacings
import dev.hdytrfli.onigiri.ui.utils.AppMotion
import dev.hdytrfli.onigiri.ui.utils.pressHighlight

/** Maximum fraction of a row's width its trailing value may take before it ellipsises. */
private val TRAILING_VALUE_MAX_WIDTH = 180.dp

/** Alpha every part of a disabled row fades to, title and trailing text alike. */
private const val DISABLED_ALPHA = 0.38f

/**
 * One settings row: title with its description underneath, and an optional trailing value and/or
 * trailing content. A leading icon is drawn whenever the preference provides one (the root
 * settings' categories, plus toggles like offline mode); rows without an icon never show one. The
 * title column always takes the remaining width so a long trailing value can never squeeze it.
 *
 * Pass [onClick] to make the whole row clickable (the common case) or leave it null for rows whose
 * only interactions are their trailing controls, such as [SettingsStepperCard].
 */
@Composable
fun SettingsBaseCard(
    preference: Preference,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    title: String = stringResource(preference.nameStringResource),
    value: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val contentColor =
        contentColorFor(MaterialTheme.colorScheme.surface)
            .copy(alpha = if (preference.enabled) 1.0f else DISABLED_ALPHA)

    if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            modifier = modifier,
            enabled = preference.enabled,
            color = Color.Transparent,
            contentColor = contentColor,
            interactionSource = interactionSource,
        ) {
            SettingsCardRow(
                preference = preference,
                title = title,
                value = value,
                trailing = trailing,
                modifier = Modifier.pressHighlight(interactionSource, enabled = preference.enabled),
            )
        }
    } else {
        Surface(modifier = modifier, color = Color.Transparent, contentColor = contentColor) {
            SettingsCardRow(
                preference = preference,
                title = title,
                value = value,
                trailing = trailing,
            )
        }
    }
}

@Composable
private fun SettingsCardRow(
    preference: Preference,
    title: String,
    value: String?,
    trailing: @Composable (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // A fixed cap keeps the row from measuring the whole card width for every item. That
    // measurement made long settings lists expensive while the page transition was running.
    val textAlpha = if (preference.enabled) 1.0f else DISABLED_ALPHA
    Row(
        modifier = modifier.padding(MaterialTheme.spacings.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (preference.iconDrawableId != null) {
            Icon(
                painter = painterResource(preference.iconDrawableId!!),
                contentDescription = null,
                modifier = Modifier.size(AppIconSize),
            )
            Spacer(modifier = Modifier.width(MaterialTheme.spacings.medium))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.actionLabel.asLabelStyle(),
            )
            preference.descriptionStringRes?.let {
                Spacer(LabelSublabelDefaults.Gap)
                Text(
                    text = stringResource(id = it),
                    style = MaterialTheme.typography.bodyMedium.asSublabelStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = textAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (value != null) {
            Spacer(modifier = Modifier.width(MaterialTheme.spacings.default))
            AnimatedContent(
                targetState = value,
                modifier = Modifier.widthIn(max = TRAILING_VALUE_MAX_WIDTH),
                transitionSpec = {
                    val enter =
                        slideInVertically(animationSpec = AppMotion.defaultSpatial()) { height ->
                            height / 3
                        } + fadeIn(AppMotion.fadeIn)
                    val exit =
                        slideOutVertically(animationSpec = AppMotion.fastSpatial()) { height ->
                            -height / 3
                        } + fadeOut(AppMotion.fastEffects())
                    (enter togetherWith exit).using(SizeTransform(clip = false))
                },
                contentAlignment = Alignment.CenterEnd,
                label = "settings-value",
            ) { currentValue ->
                Text(
                    text = currentValue,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = textAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(MaterialTheme.spacings.default))
            trailing()
        }
    }
}
