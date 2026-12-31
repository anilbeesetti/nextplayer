package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ListSelectionToolbar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.TopAppBarActionStyle
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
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

@Composable
fun MediaSelectionMoreButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: TopAppBarActionStyle = TopAppBarActionStyle.PRIMARY,
) {
    NextTopAppBarAction(
        onClick = onClick,
        modifier = modifier.tvFocusRing(),
        enabled = enabled,
        style = style,
    ) {
        Icon(
            imageVector = NextIcons.MoreVert,
            contentDescription = stringResource(R.string.more),
        )
    }
}
