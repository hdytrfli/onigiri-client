package dev.hdytrfli.onigiri.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import dev.hdytrfli.onigiri.ui.theme.spacings

/** One selectable language code/display-name pair. */
data class LanguageOption(val code: String, val label: String)

/** Stable defaults used alongside the user's own language. */
val DefaultSuggestedLanguageCodes = listOf("eng", "spa", "fra", "deu", "jpn")

/**
 * Shared language picker used by settings and subtitle search: a suggested section followed by the
 * complete catalog. An optional "not set" row is the first row of the available group.
 */
@Composable
fun LanguagePickerDialog(
    title: String,
    description: String?,
    options: List<LanguageOption>,
    selectedCode: String?,
    suggestedLabel: String,
    availableLabel: String,
    suggestedCodes: List<String> = emptyList(),
    notSetLabel: String? = null,
    @DrawableRes optionIcon: Int? = null,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val optionsByCode = options.associateBy { it.code }
    val suggested = suggestedCodes.mapNotNull(optionsByCode::get).distinctBy { it.code }.take(6)
    val suggestedCodeSet = suggested.mapTo(mutableSetOf()) { it.code }
    val remaining = options.filterNot { it.code in suggestedCodeSet }

    BaseDialog(
        title = title,
        description = description,
        onDismiss = onDismiss,
    ) { _ ->
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (suggested.isNotEmpty()) {
                SheetGroup(label = suggestedLabel) {
                    suggested.forEach { option ->
                        LanguageRow(
                            option = option,
                            selected = option.code == selectedCode,
                            icon = optionIcon,
                            onSelect = onSelect,
                        )
                    }
                }
            }

            SheetGroup(label = availableLabel) {
                if (notSetLabel != null) {
                    AppOptionRow(
                        text = notSetLabel,
                        onClick = { onSelect(null) },
                        selected = selectedCode == null,
                        iconDrawableId = optionIcon,
                        role = Role.RadioButton,
                    )
                }
                remaining.forEach { option ->
                    LanguageRow(
                        option = option,
                        selected = option.code == selectedCode,
                        icon = optionIcon,
                        onSelect = onSelect,
                    )
                }
            }
            Spacer(modifier = Modifier.height(MaterialTheme.spacings.small))
        }
    }
}

@Composable
private fun LanguageRow(
    option: LanguageOption,
    selected: Boolean,
    @DrawableRes icon: Int?,
    onSelect: (String?) -> Unit,
) {
    AppOptionRow(
        text = option.label,
        onClick = { onSelect(option.code) },
        selected = selected,
        iconDrawableId = icon,
        role = Role.RadioButton,
    )
}
