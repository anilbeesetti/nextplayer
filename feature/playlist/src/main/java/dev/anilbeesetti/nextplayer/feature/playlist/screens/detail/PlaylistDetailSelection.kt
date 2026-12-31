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
import androidx.compose.material3.rememberModalBottomSheetState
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
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextModalBottomSheet
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistTargetList
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistTargetRow
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionSheetAction
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionSheetContent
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
    val selectionLabel = pluralStringResource(
        R.plurals.selection_video_count,
        count,
        count,
    )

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
        val localVideos = state.visibleItems.asSequence()
            .filter { it.id in state.selectedItemIds }
            .mapNotNull { it.video }
            .toList()
        val allLiked = localVideos.isNotEmpty() && localVideos.all { it.likedAt != null }
        val dismiss = { showActions = false }
        fun dispatch(action: PlaylistDetailUiAction) {
            dismiss()
            onAction(action)
        }
        NextModalBottomSheet(
            onDismissRequest = dismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            SelectionSheetContent(
                topPadding = 16.dp,
                itemSpacing = 4.dp,
            ) {
                Text(
                    text = selectionLabel,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                SelectionSheetAction(
                    icon = NextIcons.Play,
                    label = stringResource(R.string.play_all),
                    isFirstItem = true,
                    onClick = { dispatch(PlaylistDetailUiAction.PlaySelected) },
                )
                if (localVideos.isNotEmpty()) {
                    SelectionSheetAction(
                        icon = if (allLiked) NextIcons.Favorite else NextIcons.FavoriteOutline,
                        label = stringResource(
                            if (allLiked) R.string.unlike_video else R.string.like_video,
                        ),
                        onClick = { dispatch(PlaylistDetailUiAction.ToggleLikeSelected) },
                    )
                    SelectionSheetAction(
                        icon = NextIcons.Share,
                        label = stringResource(R.string.share),
                        onClick = { dispatch(PlaylistDetailUiAction.ShareSelected) },
                    )
                    SelectionSheetAction(
                        icon = NextIcons.PlaylistAdd,
                        label = stringResource(R.string.add_to_playlist),
                        isLastItem = true,
                        onClick = { dispatch(PlaylistDetailUiAction.ShowSelectionTargets) },
                    )
                }
                if (canRemove) {
                    SelectionSheetAction(
                        icon = NextIcons.Delete,
                        label = stringResource(R.string.remove_selected_from_playlist),
                        isFirstItem = true,
                        isLastItem = true,
                        destructive = true,
                        onClick = {
                            dismiss()
                            confirmRemoval = true
                        },
                    )
                }
            }
        }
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
