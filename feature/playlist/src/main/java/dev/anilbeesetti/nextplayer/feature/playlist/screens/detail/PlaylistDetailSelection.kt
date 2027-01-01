package dev.anilbeesetti.nextplayer.feature.playlist.screens.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextModalBottomSheet
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistTargetList
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistTargetRow
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionActionsSheet
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionPreviewItem
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.playlist.screens.list.PlaylistSelectionToolbar

internal val PlaylistDetailSelectionBarHeight = 72.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistDetailSelection(
    state: PlaylistDetailUiState,
    canRemove: Boolean,
    onAction: (PlaylistDetailUiAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = state.selectedItemIds.size
    val selecting = count > 0
    val enabled = !state.updateActionState.isRunning
    var showActions by rememberSaveable(selecting) { mutableStateOf(false) }
    var confirmRemoval by rememberSaveable(selecting) { mutableStateOf(false) }
    AnimatedVisibility(
        visible = selecting,
        modifier = modifier,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut(),
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 460.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 6.dp,
        ) {
            PlaylistSelectionToolbar(
                count = count,
                totalItems = state.visibleItems.size,
                enabled = enabled,
                onSelectAll = { onAction(PlaylistDetailUiAction.SelectAll) },
                onDeselect = { onAction(PlaylistDetailUiAction.ClearSelection) },
                onOptions = { showActions = true },
                modifier = Modifier.padding(
                    horizontal = 10.dp,
                    vertical = 6.dp,
                ),
            )
        }
    }

    if (selecting && showActions) {
        val selectedItems = state.visibleItems.filter { it.id in state.selectedItemIds }
        val localVideos = selectedItems.mapNotNull { it.video }
        val hasLocalVideos = localVideos.isNotEmpty()
        SelectionActionsSheet(
            title = pluralStringResource(
                R.plurals.selection_video_count,
                count,
                count,
            ),
            previewItems = selectedItems.take(3).map { item ->
                SelectionPreviewItem(
                    icon = NextIcons.Video,
                    thumbnail = (item.video?.uriString ?: item.uri).toUri(),
                )
            },
            onDismiss = { showActions = false },
            onPlayAction = { onAction(PlaylistDetailUiAction.PlaySelected) },
            playLabel = if (count > 1) R.string.play_all else R.string.play,
            isLiked = hasLocalVideos && localVideos.all { it.likedAt != null },
            onLikeChange = if (hasLocalVideos) {
                { onAction(PlaylistDetailUiAction.ToggleLikeSelected) }
            } else {
                null
            },
            onShareAction = if (hasLocalVideos) {
                { onAction(PlaylistDetailUiAction.ShareSelected) }
            } else {
                null
            },
            actions = buildList {
                if (hasLocalVideos) {
                    add(
                        SelectionBarAction(
                            label = R.string.add_to_playlist,
                            icon = NextIcons.PlaylistAdd,
                            onClick = { onAction(PlaylistDetailUiAction.ShowSelectionTargets) },
                        ),
                    )
                }
                if (canRemove) {
                    add(
                        SelectionBarAction(
                            label = R.string.remove_selected_from_playlist,
                            icon = NextIcons.Delete,
                            destructive = true,
                            onClick = { confirmRemoval = true },
                        ),
                    )
                }
            },
        )
    }

    if (selecting && confirmRemoval) {
        ExpressiveDialog(
            title = stringResource(R.string.remove_selected_from_playlist),
            onDismissRequest = { if (enabled) confirmRemoval = false },
        ) {
            Text(
                text = pluralStringResource(
                    R.plurals.confirm_remove_selected_from_playlist,
                    count,
                    count,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(
                    8.dp,
                    Alignment.End,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    enabled = enabled,
                    onClick = { confirmRemoval = false },
                    modifier = Modifier.tvFocusRing(),
                ) { Text(stringResource(R.string.cancel)) }
                Button(
                    enabled = enabled,
                    onClick = {
                        confirmRemoval = false
                        onAction(PlaylistDetailUiAction.RemoveSelected)
                    },
                    colors = destructiveButtonColors(),
                    modifier = Modifier.tvFocusRing(),
                ) { Text(stringResource(R.string.remove)) }
            }
        }
    }

    if (selecting) {
        state.selectionTargets?.let { targets ->
            val canDismiss by rememberUpdatedState(enabled)
            NextModalBottomSheet(
                onDismissRequest = {
                    if (enabled) onAction(PlaylistDetailUiAction.CloseSelectionTargets)
                },
                sheetState = rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    confirmValueChange = { it != SheetValue.Hidden || canDismiss },
                    enabledValues = setOf(
                        SheetValue.Hidden,
                        SheetValue.Expanded,
                    ),
                ),
                sheetGesturesEnabled = enabled,
                properties = ModalBottomSheetProperties(
                    shouldDismissOnBackPress = enabled,
                    shouldDismissOnClickOutside = enabled,
                ),
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentWindowInsets = {
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top).union(WindowInsets.ime)
                },
            ) {
                PlaylistTargetList(
                    modifier = Modifier.weight(
                        1f,
                        fill = false,
                    ),
                    topPadding = 16.dp,
                    doneEnabled = enabled && state.checkedPlaylistIds.isNotEmpty(),
                    onDone = { onAction(PlaylistDetailUiAction.AddSelectedToPlaylists) },
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.add_to_playlist),
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )
                    }
                    if (targets.isEmpty()) {
                        item { Text(stringResource(R.string.playlist_picker_empty_hint)) }
                    }
                    itemsIndexed(
                        targets,
                        key = { _, target -> target.id },
                    ) { index, target ->
                        PlaylistTargetRow(
                            playlist = target,
                            checked = target.id in state.checkedPlaylistIds,
                            isFirstItem = index == 0,
                            isLastItem = index == targets.lastIndex,
                            enabled = enabled,
                            onToggle = {
                                onAction(PlaylistDetailUiAction.TogglePlaylistTarget(target.id))
                            },
                            showVideoCount = false,
                        )
                    }
                }
            }
        }
    }
}
