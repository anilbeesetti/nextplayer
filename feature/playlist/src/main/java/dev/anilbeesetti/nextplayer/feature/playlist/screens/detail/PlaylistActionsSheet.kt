package dev.anilbeesetti.nextplayer.feature.playlist.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.base.ActionState
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.bottomSheetHorizontalInsets
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun PlaylistActionsSheet(
    playlistName: String,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onAddToHomeScreen: (() -> Unit)?,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(
            SheetValue.Hidden,
            SheetValue.Expanded,
        ),
    )
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    val actions = listOfNotNull(
        Triple(
            R.string.rename_playlist,
            NextIcons.Edit,
            onRename,
        ),
        Triple(
            R.string.delete_playlist,
            NextIcons.Delete,
            onDelete,
        ),
        onAddToHomeScreen?.let {
            Triple(
                R.string.add_to_home_screen,
                NextIcons.Home,
                it,
            )
        },
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding(),
        sheetState = sheetState,
        sheetGesturesEnabled = !closing,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentWindowInsets = {
            BottomSheetDefaults.modalWindowInsets.union(bottomSheetHorizontalInsets())
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(
                    text = stringResource(R.string.playlist_actions),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = playlistName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                actions.forEachIndexed { index, (label, icon, action) ->
                    NextSegmentedListItem(
                        isFirstItem = index == 0,
                        isLastItem = index == actions.lastIndex,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !closing,
                        contentPadding = PaddingValues(12.dp),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                        onClick = {
                            if (!closing) {
                                closing = true
                                scope.launch {
                                    sheetState.hide()
                                    onDismiss()
                                    action()
                                }
                            }
                        },
                        leadingContent = {
                            Box(
                                modifier = Modifier.size(40.dp).background(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = CircleShape,
                                ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        content = { Text(text = stringResource(label)) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun PlaylistManagementConfirmation(
    dialog: PlaylistManagementDialog,
    name: String,
    updateState: ActionState,
    onAction: (PlaylistDetailUiAction) -> Unit,
) {
    val dismiss = { onAction(PlaylistDetailUiAction.DismissManagementDialog) }
    when (dialog) {
        PlaylistManagementDialog.Rename -> PlaylistNameDialog(
            title = stringResource(R.string.rename_playlist),
            confirmLabel = stringResource(R.string.save),
            initialName = name,
            isSaving = updateState.isRunning,
            error = updateState.errorMessage,
            onDismissRequest = dismiss,
            onConfirm = { onAction(PlaylistDetailUiAction.RenamePlaylist(it)) },
        )

        PlaylistManagementDialog.Delete -> NextDialog(
            title = { Text(text = stringResource(R.string.delete_playlist)) },
            content = {
                Text(
                    text = stringResource(
                        R.string.delete_playlist_confirmation,
                        name,
                    ),
                )
                updateState.errorMessage?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            onDismissRequest = dismiss,
            confirmButton = {
                TextButton(
                    onClick = { onAction(PlaylistDetailUiAction.DeletePlaylist) },
                    enabled = !updateState.isRunning,
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(
                    onClick = dismiss,
                    enabled = !updateState.isRunning,
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    isSaving: Boolean,
    error: String?,
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
    initialName: String = "",
) {
    var name by rememberSaveable(initialName) { mutableStateOf(value = initialName) }
    val trimmedName = name.trim()

    NextDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = title) },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NextOutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(text = stringResource(R.string.playlist_name)) },
                    enabled = !isSaving,
                    singleLine = true,
                    isError = error != null && trimmedName.isEmpty(),
                    supportingText = {
                        when {
                            error != null -> Text(text = error)

                            trimmedName.isEmpty() ->
                                Text(text = stringResource(R.string.name_required))
                        }
                    },
                )
                if (isSaving) {
                    Text(
                        text = stringResource(R.string.saving_playlist),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (trimmedName.isNotEmpty()) onConfirm(trimmedName)
                },
                enabled = !isSaving && trimmedName.isNotEmpty(),
                modifier = Modifier.tvFocusRing(),
            ) { Text(text = confirmLabel) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissRequest,
                enabled = !isSaving,
                modifier = Modifier.tvFocusRing(),
            ) { Text(text = stringResource(R.string.cancel)) }
        },
    )
}
