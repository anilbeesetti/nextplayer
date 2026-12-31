package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.components.ListSelectionToolbar
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionManager

val MediaPickerActionsHorizontalPadding = 14.dp

@Composable
fun MediaSelectionToolbar(
    selectionCount: Int,
    totalItemsSize: Int,
    selectionManager: SelectionManager,
    onSelectAll: () -> Unit,
    modifier: Modifier = Modifier,
    focusModifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) {
    ListSelectionToolbar(
        selectionCount = selectionCount,
        totalItemsSize = totalItemsSize,
        onExitSelection = selectionManager::exitSelectionMode,
        onDeselectAll = selectionManager::clearSelection,
        onSelectAll = onSelectAll,
        modifier = modifier,
        focusModifier = focusModifier,
        actions = actions,
    )
}
