package dev.anilbeesetti.nextplayer.settings.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun <T> SingleChoicePreference(
    title: String,
    description: String,
    icon: ImageVector,
    options: List<T>,
    selectedOption: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    isFirstItem: Boolean = false,
    isLastItem: Boolean = false,
) {
    var showOptions by rememberSaveable { mutableStateOf(false) }
    PreferenceItem(
        title = title,
        description = description,
        icon = icon,
        enabled = true,
        valueLabel = label(selectedOption),
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
        onClick = { showOptions = true },
    )
    if (showOptions) {
        ExpressiveDialog(
            title = title,
            onDismissRequest = { showOptions = false },
        ) {
            val colors = MaterialTheme.colorScheme
            val optionColors = ListItemDefaults.segmentedColors(
                containerColor = colors.surfaceContainer,
                selectedContainerColor = colors.primaryContainer,
                selectedContentColor = colors.onPrimaryContainer,
            )
            Column(
                modifier = Modifier.selectableGroup().tvListFocus(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                options.forEachIndexed { index, option ->
                    val selected = option == selectedOption
                    NextSegmentedListItem(
                        selected = selected,
                        colors = optionColors,
                        isFirstItem = index == 0,
                        isLastItem = index == options.lastIndex,
                        trailingContent = if (selected) {
                            {
                                Icon(
                                    NextIcons.Check,
                                    contentDescription = null,
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            showOptions = false
                            if (!selected) onSelect(option)
                        },
                        content = {
                            Text(
                                text = label(option),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                    )
                }
            }
        }
    }
}
