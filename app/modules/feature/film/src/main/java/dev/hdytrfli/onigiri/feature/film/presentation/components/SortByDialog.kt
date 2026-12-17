package dev.hdytrfli.onigiri.feature.film.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.hdytrfli.onigiri.core.R as CoreR
import dev.hdytrfli.onigiri.models.SortBy
import dev.hdytrfli.onigiri.models.SortOrder
import dev.hdytrfli.onigiri.ui.components.AppIconSize
import dev.hdytrfli.onigiri.ui.components.AppOptionRow
import dev.hdytrfli.onigiri.ui.components.BaseDialog
import dev.hdytrfli.onigiri.ui.components.SheetGroupLabel
import dev.hdytrfli.onigiri.ui.components.sheetOptionGroup
import dev.hdytrfli.onigiri.ui.theme.FindroidTheme

@Composable
fun SortByDialog(
    currentSortBy: SortBy,
    currentSortOrder: SortOrder,
    onUpdate: (sortBy: SortBy, sortOrder: SortOrder) -> Unit,
    onDismissRequest: () -> Unit,
    availableSortOptions: List<SortBy> = SortBy.entries,
) {
    val optionValues = SortBy.entries
    val optionNames = stringArrayResource(CoreR.array.sort_by_options)
    val options = availableSortOptions.mapNotNull { sortBy ->
        val index = optionValues.indexOf(sortBy)
        if (index in optionNames.indices) sortBy to optionNames[index] else null
    }

    var selectedOption by remember { mutableStateOf(currentSortBy) }
    var selectedOrder by remember { mutableStateOf(currentSortOrder) }

    val lazyListState = rememberLazyListState()

    BaseDialog(
        title = stringResource(CoreR.string.sort_by),
        description = stringResource(CoreR.string.sort_by_summary),
        onDismiss = onDismissRequest,
    ) {
        SheetGroupLabel(text = stringResource(CoreR.string.sort_by))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().sheetOptionGroup(),
            state = lazyListState,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            items(options) { option ->
                val isSelected = option.first == selectedOption
                AppOptionRow(
                    text = option.second,
                    onClick = {
                        if (isSelected) {
                            selectedOrder =
                                if (selectedOrder == SortOrder.ASCENDING) {
                                    SortOrder.DESCENDING
                                } else {
                                    SortOrder.ASCENDING
                                }
                        } else {
                            selectedOption = option.first
                        }
                        onUpdate(selectedOption, selectedOrder)
                    },
                    selected = isSelected,
                    role = Role.RadioButton,
                    trailingContent = {
                        if (isSelected) {
                            Icon(
                                painter =
                                    painterResource(
                                        if (selectedOrder == SortOrder.ASCENDING) {
                                            CoreR.drawable.ic_chevron_up
                                        } else {
                                            CoreR.drawable.ic_chevron_down
                                        }
                                    ),
                                contentDescription = null,
                                modifier = Modifier.size(AppIconSize),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Preview
@Composable
private fun SortByDialogPreview() {
    FindroidTheme {
        SortByDialog(
            currentSortBy = SortBy.NAME,
            currentSortOrder = SortOrder.ASCENDING,
            onUpdate = { _, _ -> },
            onDismissRequest = {},
        )
    }
}
