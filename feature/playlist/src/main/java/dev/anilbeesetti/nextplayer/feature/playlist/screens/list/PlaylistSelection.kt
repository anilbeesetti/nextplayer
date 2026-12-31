package dev.anilbeesetti.nextplayer.feature.playlist.screens.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.anilbeesetti.nextplayer.core.model.PlaylistSummary
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextModalBottomSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.PlaylistArtworkImage
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaylistSelectionToolbar(
    count: Int,
    enabled: Boolean,
    onSelectAll: () -> Unit,
    onDeselect: () -> Unit,
    onOptions: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val selectionLabel = pluralStringResource(
        R.plurals.playlists_selected,
        count,
        count,
    )
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(
                start = 14.dp,
                top = 13.dp,
                end = 14.dp,
                bottom = 8.dp,
            )
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.weight(1f)) {
            SplitButtonLayout(
                spacing = 4.dp,
                leadingButton = {
                    SplitButtonDefaults.TonalLeadingButton(
                        onClick = onSelectAll,
                        enabled = enabled,
                        modifier = Modifier.tvFocusRing(),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        SelectionButtonLabel(
                            NextIcons.SelectAll,
                            stringResource(R.string.selection_all),
                        )
                    }
                },
                trailingButton = {
                    SplitButtonDefaults.TrailingButton(
                        onClick = onDeselect,
                        enabled = enabled,
                        modifier = Modifier.tvFocusRing(),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.secondary,
                            contentColor = colors.onSecondary,
                        ),
                    ) {
                        SelectionButtonLabel(
                            NextIcons.DeselectAll,
                            stringResource(R.string.deselect_all),
                        )
                    }
                },
            )
        }
        FilledTonalButton(
            onClick = onOptions,
            enabled = enabled,
            modifier = Modifier.tvFocusRing().semantics { contentDescription = selectionLabel },
            contentPadding = PaddingValues(horizontal = 14.dp),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
            ),
        ) {
            Text(text = count.toString())
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = NextIcons.MoreVert,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SelectionButtonLabel(icon: ImageVector, label: String) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
    )
    Spacer(Modifier.width(6.dp))
    Text(
        text = label,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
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
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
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
                PlaylistBatchRow(
                    icon = NextIcons.Share,
                    label = stringResource(R.string.share),
                    first = true,
                    onClick = { onAction(PlaylistUiAction.ShareSelection) },
                )
                PlaylistBatchRow(
                    icon = Icons.Rounded.FileDownload,
                    label = stringResource(R.string.export_action),
                    onClick = { onAction(PlaylistUiAction.ExportSelection) },
                )
                val allLocal = playlists.all { it.type == PlaylistType.LOCAL }
                PlaylistBatchRow(
                    icon = Icons.Rounded.Merge,
                    label = stringResource(R.string.merge_playlists),
                    subtitle = if (!allLocal) {
                        stringResource(
                            R.string.playlist_merge_local_only,
                        )
                    } else {
                        null
                    },
                    last = true,
                    enabled = allLocal && playlists.size > 1,
                    onClick = {
                        onAction(PlaylistUiAction.ShowBatchDialog(PlaylistBatchDialog.MERGE))
                    },
                )
            }
            PlaylistBatchRow(
                icon = NextIcons.Delete,
                label = stringResource(R.string.delete),
                first = true,
                last = true,
                destructive = true,
                onClick = {
                    onAction(PlaylistUiAction.ShowBatchDialog(PlaylistBatchDialog.DELETE))
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlaylistBatchRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    first: Boolean = false,
    last: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    NextSegmentedListItem(
        enabled = enabled,
        isFirstItem = first,
        isLastItem = last,
        onClick = onClick,
        colors = ListItemDefaults.segmentedColors(
            containerColor = colors.surfaceContainerLow,
            contentColor = if (destructive) colors.error else colors.onSurface,
            leadingContentColor = if (destructive) colors.error else colors.onSurfaceVariant,
        ),
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
            )
        },
        supportingContent = subtitle?.let { description -> { Text(description) } },
        content = { Text(label) },
    )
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
