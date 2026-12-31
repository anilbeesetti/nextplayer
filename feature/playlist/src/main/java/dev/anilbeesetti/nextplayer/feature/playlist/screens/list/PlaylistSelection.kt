package dev.anilbeesetti.nextplayer.feature.playlist.screens.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.ListSelectionToolbar
import dev.anilbeesetti.nextplayer.core.ui.components.NextModalBottomSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistArtworkImage
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionSheetAction
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionSheetContent
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionSheetHeader
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
internal fun PlaylistSelectionToolbar(
    count: Int,
    totalItems: Int,
    enabled: Boolean,
    onSelectAll: () -> Unit,
    onDeselect: () -> Unit,
    onOptions: () -> Unit,
    modifier: Modifier = Modifier.padding(
        start = 14.dp,
        top = 13.dp,
        end = 14.dp,
        bottom = 8.dp,
    ),
) {
    ListSelectionToolbar(
        selectionCount = count,
        totalItemsSize = totalItems,
        onExitSelection = onDeselect,
        onDeselectAll = onDeselect,
        onSelectAll = onSelectAll,
        modifier = modifier.heightIn(min = 48.dp),
        focusModifier = Modifier.tvFocusRing(),
        enabled = enabled,
    ) {
        NextTopAppBarAction(
            onClick = onOptions,
            enabled = enabled,
            modifier = Modifier.tvFocusRing(),
        ) {
            Icon(
                imageVector = NextIcons.MoreVert,
                contentDescription = stringResource(R.string.more),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaylistSelectionSheet(
    playlists: List<PlaylistSummary>,
    onDismiss: () -> Unit,
    onAction: (PlaylistUiAction) -> Unit,
) {
    NextModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        SelectionSheetContent(topPadding = 16.dp) {
            SelectionSheetHeader {
                Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
                    playlists.take(3).forEachIndexed { index, playlist ->
                        PlaylistArtworkImage(
                            artwork = playlist.artwork,
                            collageVideoUris = playlist.collageVideoUris,
                            showCollagePlaceholder = true,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.zIndex(
                                -index.toFloat(),
                            ).size(44.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                        )
                    }
                }
                Text(
                    text = pluralStringResource(
                        R.plurals.playlists_selected,
                        playlists.size,
                        playlists.size,
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SelectionSheetAction(
                    icon = NextIcons.Share,
                    label = stringResource(R.string.share),
                    isFirstItem = true,
                    onClick = { onAction(PlaylistUiAction.ShareSelection) },
                )
                SelectionSheetAction(
                    icon = Icons.Rounded.FileDownload,
                    label = stringResource(R.string.export_action),
                    onClick = { onAction(PlaylistUiAction.ExportSelection) },
                )
                val allLocal = playlists.all { it.type == PlaylistType.LOCAL }
                SelectionSheetAction(
                    icon = Icons.Rounded.Merge,
                    label = stringResource(R.string.merge_playlists),
                    subtitle = if (!allLocal) {
                        stringResource(
                            R.string.playlist_merge_local_only,
                        )
                    } else {
                        null
                    },
                    isLastItem = true,
                    enabled = allLocal && playlists.size > 1,
                    onClick = {
                        onAction(PlaylistUiAction.ShowBatchDialog(PlaylistBatchDialog.MERGE))
                    },
                )
            }
            SelectionSheetAction(
                icon = NextIcons.Delete,
                label = stringResource(R.string.delete),
                isFirstItem = true,
                isLastItem = true,
                destructive = true,
                onClick = {
                    onAction(PlaylistUiAction.ShowBatchDialog(PlaylistBatchDialog.DELETE))
                },
            )
        }
    }
}

@Composable
internal fun PlaylistBatchConfirmation(
    state: PlaylistListUiState,
    dialog: PlaylistBatchDialog,
    onAction: (PlaylistUiAction) -> Unit,
) {
    val deleting = dialog == PlaylistBatchDialog.DELETE
    var name by rememberSaveable(dialog) { mutableStateOf("") }
    val dismiss = { onAction(PlaylistUiAction.ShowBatchDialog(null)) }
    ExpressiveDialog(
        title = stringResource(
            if (deleting) R.string.delete_playlists else R.string.merge_playlists,
        ),
        onDismissRequest = dismiss,
    ) {
        if (deleting) {
            Text(
                text = pluralStringResource(
                    R.plurals.delete_playlists_confirmation,
                    state.selectedIds.size,
                    state.selectedIds.size,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            NextOutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.playlist_name)) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.batchRunning,
                singleLine = true,
            )
        }
        state.batchError?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.error,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                8.dp,
                Alignment.End,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = dismiss,
                enabled = !state.batchRunning,
                modifier = Modifier.tvFocusRing(),
            ) {
                Text(stringResource(R.string.cancel))
            }
            Button(
                onClick = {
                    onAction(
                        if (deleting) {
                            PlaylistUiAction.DeleteSelection
                        } else {
                            PlaylistUiAction.MergeSelection(
                                name,
                            )
                        },
                    )
                },
                enabled = !state.batchRunning && (deleting || name.isNotBlank()),
                colors = if (deleting) destructiveButtonColors() else ButtonDefaults.buttonColors(),
                modifier = Modifier.tvFocusRing(),
            ) {
                Text(stringResource(if (deleting) R.string.delete else R.string.merge_playlists))
            }
        }
    }
}
