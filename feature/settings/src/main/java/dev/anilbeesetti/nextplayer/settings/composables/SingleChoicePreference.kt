package dev.anilbeesetti.nextplayer.settings.composables

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceOptionsSheet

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
    searchLabel: String? = null,
    selectAfterDismiss: Boolean = false,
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
        PreferenceOptionsSheet(
            title = title,
            options = options.map { label(it) to it },
            selectedValue = selectedOption,
            onDismiss = { showOptions = false },
            onSelect = { if (it != selectedOption) onSelect(it) },
            searchLabel = searchLabel,
            selectAfterDismiss = selectAfterDismiss,
        )
    }
}
