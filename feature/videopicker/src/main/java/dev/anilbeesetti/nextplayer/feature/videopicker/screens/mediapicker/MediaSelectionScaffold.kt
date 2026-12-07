package dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.domain.MediaHolder
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.media.services.TransferMode
import dev.anilbeesetti.nextplayer.core.media.services.TransferProgress
import dev.anilbeesetti.nextplayer.core.model.Folder
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.CancelButton
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.MediaInfoSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.RenameDialog
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.PinDotsIndicator
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.PinKeypad
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultBiometricSetupDialog
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultProgressDialog
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.vault.VAULT_PIN_LENGTH
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionManager
import kotlin.math.roundToInt

internal val MediaPickerActionsHorizontalPadding = 14.dp

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun MediaSelectionScaffold(
    state: MediaPickerUiState,
    mediaHolder: MediaHolder?,
    selectionManager: SelectionManager,
    onAction: (MediaPickerAction) -> Unit,
    topBar: @Composable () -> Unit,
    topBarDownModifier: Modifier = Modifier,
    listActions: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues, @Composable () -> Unit) -> Unit,
) {
    var showRenameActionFor: Video? by rememberSaveable { mutableStateOf(value = null) }
    var showDeleteVideosConfirmation by rememberSaveable { mutableStateOf(value = false) }
    val selectedItemsSize = selectionManager.selectionItems.size
    val hasSelection = selectionManager.isInSelectionMode && selectedItemsSize > 0
    var showSelectionActions by rememberSaveable(hasSelection) { mutableStateOf(false) }
    val totalItemsSize = mediaHolder?.run { folders.size + videos.size } ?: 0

    val animatedActions: @Composable (@Composable () -> Unit) -> Unit = { normalActions ->
        val slideDirection = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
        AnimatedContent(
            targetState = selectedItemsSize.takeIf { selectionManager.isInSelectionMode },
            modifier = Modifier.clipToBounds(),
            contentKey = { it != null },
            transitionSpec = {
                (slideInHorizontally { -it * slideDirection } + fadeIn()) togetherWith
                    (slideOutHorizontally { it * slideDirection } + fadeOut())
            },
            label = "Media selection toolbar",
        ) { selectionCount ->
            if (selectionCount == null) {
                normalActions()
            } else {
                val selectionActions: @Composable () -> Unit = {
                    val allSelected = selectionCount == totalItemsSize
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(
                            horizontal = if (listActions == null) {
                                0.dp
                            } else {
                                MediaPickerActionsHorizontalPadding
                            },
                        ),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            SplitButtonLayout(
                                spacing = 4.dp,
                                leadingButton = {
                                    SplitButtonDefaults.TonalLeadingButton(
                                        onClick = selectionManager::exitSelectionMode,
                                        modifier = topBarDownModifier,
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                    ) {
                                        Icon(
                                            imageVector = NextIcons.Close,
                                            contentDescription = stringResource(
                                                R.string.navigate_up,
                                            ),
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        val paddedCount = String.format(
                                            LocalConfiguration.current.locales[0],
                                            "%0${totalItemsSize.toString().length}d",
                                            selectionCount,
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.selection_count,
                                                paddedCount,
                                                totalItemsSize,
                                            ),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                                trailingButton = {
                                    SplitButtonDefaults.TrailingButton(
                                        onClick = {
                                            if (allSelected) {
                                                selectionManager.clearSelection()
                                            } else {
                                                mediaHolder?.folders?.forEach(
                                                    selectionManager::selectFolder,
                                                )
                                                mediaHolder?.videos?.forEach(
                                                    selectionManager::selectVideo,
                                                )
                                            }
                                        },
                                        modifier = topBarDownModifier,
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.secondary,
                                            contentColor = MaterialTheme.colorScheme.onSecondary,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (allSelected) {
                                                NextIcons.DeselectAll
                                            } else {
                                                NextIcons.SelectAll
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        Text(
                                            text = stringResource(
                                                if (allSelected) {
                                                    R.string.deselect_all
                                                } else {
                                                    R.string.selection_all
                                                },
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                },
                            )
                        }
                        NextTopAppBarAction(
                            onClick = { showSelectionActions = true },
                            modifier = topBarDownModifier.tvFocusRing(),
                            enabled = hasSelection,
                        ) {
                            Icon(
                                imageVector = NextIcons.MoreVert,
                                contentDescription = stringResource(R.string.more),
                            )
                        }
                    }
                }

                if (listActions == null) {
                    NextTopAppBar(
                        title = {},
                        actions = {
                            Box(modifier = Modifier.weight(1f).padding(start = 24.dp)) {
                                selectionActions()
                            }
                        },
                    )
                } else {
                    selectionActions()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            if (listActions == null) animatedActions(topBar) else topBar()
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { padding ->
        content(padding) {
            if (listActions != null) animatedActions(listActions)
        }
    }

    if (showSelectionActions && hasSelection) {
        SelectionActionsSheet(
            selectedCount = stringResource(
                R.string.m_n_selected,
                selectedItemsSize,
                totalItemsSize,
            ),
            selection = selectionManager.selectionItems,
            showThumbnails = state.preferences.showThumbnailField,
            onDismiss = { showSelectionActions = false },
            showRenameAction = selectionManager.isSingleVideoSelected,
            showInfoAction = selectionManager.isSingleVideoSelected,
            showHideAction = selectionManager.selectionItems.isNotEmpty(),
            onPlayAction = {
                onAction(MediaPickerAction.PlaySelectedItems(selectionManager.selectionItems))
                selectionManager.exitSelectionMode()
            },
            onAddToPlaylistAction = {
                onAction(MediaPickerAction.ShowAddToPlaylist(selectionManager.selectionItems))
            },
            onRenameAction = {
                val selectedVideo =
                    selectionManager.selectionItems.firstOrNull()
                        ?: return@SelectionActionsSheet
                val video = mediaHolder?.videos
                    ?.find { it.uriString == selectedVideo.id } ?: return@SelectionActionsSheet
                showRenameActionFor = video
            },
            onInfoAction = {
                val selectedVideo =
                    selectionManager.selectionItems.firstOrNull()
                        ?: return@SelectionActionsSheet
                val video = mediaHolder?.videos
                    ?.find { it.uriString == selectedVideo.id } ?: return@SelectionActionsSheet
                onAction(MediaPickerAction.ShowMediaInfo(video = video))
                selectionManager.exitSelectionMode()
            },
            onShareAction = {
                onAction(MediaPickerAction.ShareSelectedItems(selectionManager.selectionItems))
            },
            onCopyAction = {
                onAction(MediaPickerAction.CopySelectedItems(selectionManager.selectionItems))
                selectionManager.exitSelectionMode()
            },
            onMoveAction = {
                onAction(MediaPickerAction.MoveSelectedItems(selectionManager.selectionItems))
                selectionManager.exitSelectionMode()
            },
            onHideAction = {
                onAction(
                    MediaPickerAction.RequestHideSelectedItems(selectionManager.selectionItems),
                )
                selectionManager.exitSelectionMode()
            },
            onDeleteAction = { showDeleteVideosConfirmation = true },
        )
    }

    BackHandler(enabled = selectionManager.isInSelectionMode) {
        selectionManager.exitSelectionMode()
    }

    showRenameActionFor?.let { video ->
        RenameDialog(
            name = video.displayName,
            onDismiss = { showRenameActionFor = null },
            onDone = {
                onAction(
                    MediaPickerAction.RenameVideo(
                        video.uriString.toUri(),
                        to = it,
                    ),
                )
                selectionManager.exitSelectionMode()
                showRenameActionFor = null
            },
        )
    }

    state.mediaInfo?.let { mediaInfo ->
        MediaInfoSheet(
            mediaInfo = mediaInfo,
            onDismiss = { onAction(MediaPickerAction.DismissMediaInfo) },
        )
    }

    LaunchedEffect(selectionManager.isInSelectionMode) {
        if (!selectionManager.isInSelectionMode) showDeleteVideosConfirmation = false
    }

    if (showDeleteVideosConfirmation && selectionManager.selectionItems.isNotEmpty()) {
        DeleteConfirmationDialog(
            selectionItems = selectionManager.selectionItems,
            trashSupported = MediaOperationsService.supportsTrash(),
            onConfirm = { permanently ->
                onAction(
                    MediaPickerAction.DeleteSelectedItems(
                        selectionManager.selectionItems,
                        permanently = permanently,
                    ),
                )
                selectionManager.exitSelectionMode()
                showDeleteVideosConfirmation = false
            },
            onCancel = { showDeleteVideosConfirmation = false },
        )
    }

    HideFlowDialogs(
        hideFlow = state.hideFlow,
        onConfirmHide = { onAction(MediaPickerAction.ConfirmHidePendingItems) },
        onSetPinAndHide = { onAction(MediaPickerAction.SetVaultPinAndHide(pin = it)) },
        onBiometricSetupComplete = {
            onAction(MediaPickerAction.CompleteBiometricSetup(enabled = it))
        },
        onDismiss = { onAction(MediaPickerAction.DismissHideFlow) },
    )

    (state.transferFlow as? TransferFlowState.Processing)?.let { transfer ->
        TransferProgressDialog(
            mode = transfer.mode,
            progress = transfer.progress,
            onCancel = { onAction(MediaPickerAction.CancelTransfer) },
        )
    }

    if (state.addToPlaylistState.isVisible) {
        PlaylistTargetSheet(
            playlists = state.playlists,
            state = state.addToPlaylistState,
            onDismissRequest = { onAction(MediaPickerAction.DismissAddToPlaylist) },
            onPlaylistSelected = {
                onAction(MediaPickerAction.AddSelectionToPlaylist(playlistId = it))
                selectionManager.exitSelectionMode()
            },
            onCreatePlaylist = { name, artwork, videoUris ->
                onAction(
                    MediaPickerAction.CreatePlaylistWithSelection(
                        name = name,
                        artwork = artwork,
                        videoUris = videoUris,
                    ),
                )
                selectionManager.exitSelectionMode()
            },
        )
    }
}

@Composable
private fun TransferProgressDialog(
    mode: TransferMode,
    progress: TransferProgress,
    onCancel: () -> Unit,
) {
    ExpressiveDialog(
        title = stringResource(
            when (mode) {
                TransferMode.COPY -> R.string.copying_videos_in_progress
                TransferMode.MOVE -> R.string.moving_videos_in_progress
            },
        ),
        onDismissRequest = onCancel,
        dialogProperties = DialogProperties(
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        ProgressSection(
            label = progress.currentName.orEmpty(),
            fraction = progress.currentFraction,
        )

        if (progress.totalFiles > 1) {
            ProgressSection(
                label = stringResource(
                    R.string.transfer_file_progress,
                    progress.currentIndex + 1,
                    progress.totalFiles,
                ),
                fraction = progress.overallFraction,
            )
        }

        FilledTonalButton(
            onClick = onCancel,
            modifier = Modifier.align(Alignment.End).tvFocusRing(),
        ) { Text(text = stringResource(R.string.cancel)) }
    }
}

/**
 * A labelled progress bar. A null [fraction] renders an indeterminate bar with no percentage.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ProgressSection(label: String, fraction: Float?) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction ?: 0f,
        label = "progress",
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(weight = 1f),
            )
            if (fraction != null) {
                Text(
                    text = "${(fraction * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (fraction != null) {
            LinearWavyProgressIndicator(
                progress = { animatedFraction },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DeleteConfirmationDialog(
    selectionItems: Set<SelectionItem>,
    trashSupported: Boolean,
    onConfirm: (Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    val videoCount = selectionItems.count { it is SelectionItem.Video }
    val itemCount = selectionItems.size
    var permanently by rememberSaveable { mutableStateOf(value = false) }
    val deletePermanently = permanently || !trashSupported

    ExpressiveDialog(
        title = when (videoCount) {
            0 -> if (itemCount == 1) {
                stringResource(R.string.delete_one_folder)
            } else {
                stringResource(
                    R.string.delete_folders,
                    itemCount,
                )
            }

            itemCount -> if (itemCount == 1) {
                stringResource(R.string.delete_one_video)
            } else {
                stringResource(
                    R.string.delete_videos,
                    itemCount,
                )
            }

            else -> stringResource(
                R.string.delete_items,
                itemCount,
            )
        },
        onDismissRequest = onCancel,
    ) {
        val animationMillis = 200
        val descriptionOffset = with(LocalDensity.current) { 8.dp.roundToPx() }
        val fadeSpec = tween<Float>(
            durationMillis = animationMillis,
            easing = EaseInOut,
        )
        val sizeSpec = tween<IntSize>(
            durationMillis = animationMillis,
            easing = EaseInOut,
        )
        AnimatedContent(
            targetState = deletePermanently,
            modifier = Modifier.fillMaxWidth(),
            transitionSpec = {
                val direction = if (targetState) 1 else -1
                val slideSpec = tween<IntOffset>(
                    durationMillis = animationMillis,
                    easing = EaseInOut,
                )
                val enter = fadeIn(fadeSpec) +
                    slideInVertically(slideSpec) { direction * descriptionOffset }
                val exit = fadeOut(fadeSpec) +
                    slideOutVertically(slideSpec) { -direction * descriptionOffset }
                (enter togetherWith exit).using(
                    SizeTransform(clip = false) { _, _ -> sizeSpec },
                )
            },
            label = "Delete confirmation description",
        ) { isPermanent ->
            val blur by transition.animateDp(
                transitionSpec = {
                    tween(
                        durationMillis = animationMillis,
                        easing = EaseInOut,
                    )
                },
                label = "Description blur",
            ) { state -> if (state == EnterExitState.Visible) 0.dp else 2.dp }
            val descriptionModifier = if (isPermanent == deletePermanently) {
                Modifier
            } else {
                Modifier.clearAndSetSemantics {}
            }
            Text(
                text = stringResource(
                    when {
                        !isPermanent -> R.string.move_to_trash_info
                        itemCount == 1 -> R.string.delete_item_info
                        else -> R.string.delete_items_info
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = descriptionModifier.blur(
                    radius = blur,
                    edgeTreatment = BlurredEdgeTreatment.Unbounded,
                ),
            )
        }
        if (trashSupported) {
            val shape = MaterialTheme.shapes.large
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .tvFocusRing(shape = shape)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .toggleable(
                        value = permanently,
                        role = Role.Checkbox,
                        onValueChange = { permanently = it },
                    )
                    .padding(
                        horizontal = 12.dp,
                        vertical = 8.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = permanently,
                    onCheckedChange = null,
                )
                Text(
                    text = stringResource(R.string.delete_permanently),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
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
                onClick = onCancel,
                modifier = Modifier.tvFocusRing(),
            ) { Text(text = stringResource(R.string.cancel)) }
            Button(
                onClick = { onConfirm(deletePermanently) },
                colors = destructiveButtonColors(),
                modifier = Modifier.tvFocusRing(),
            ) {
                Text(
                    text = stringResource(
                        if (deletePermanently) R.string.delete else R.string.move_to_trash,
                    ),
                    modifier = Modifier.animateContentSize(
                        animationSpec = sizeSpec,
                        alignment = Alignment.Center,
                    ),
                )
            }
        }
    }
}

@Composable
private fun HideFlowDialogs(
    hideFlow: HideFlowState,
    onConfirmHide: () -> Unit,
    onSetPinAndHide: (String) -> Unit,
    onBiometricSetupComplete: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    when (hideFlow) {
        HideFlowState.Idle -> Unit

        HideFlowState.Processing -> {
            VaultProgressDialog(message = stringResource(R.string.hiding_videos_in_progress))
        }

        is HideFlowState.ConfirmHide -> {
            val count = hideFlow.items.size
            NextDialog(
                onDismissRequest = onDismiss,
                title = {
                    Text(
                        text = if (count == 1) {
                            stringResource(R.string.hide_one_video_confirmation)
                        } else {
                            stringResource(
                                R.string.hide_videos_confirmation,
                                count,
                            )
                        },
                    )
                },
                content = { Text(text = stringResource(R.string.hide_video_info)) },
                confirmButton = {
                    TextButton(onClick = onConfirmHide) {
                        Text(text = stringResource(R.string.hide))
                    }
                },
                dismissButton = { CancelButton(onClick = onDismiss) },
            )
        }

        is HideFlowState.SetupPin -> {
            SetupVaultPinDialog(
                onDismiss = onDismiss,
                onPinConfirmed = onSetPinAndHide,
            )
        }

        HideFlowState.BiometricSetup -> VaultBiometricSetupDialog(
            onComplete = onBiometricSetupComplete,
        )
    }
}

@Composable
private fun SetupVaultPinDialog(onDismiss: () -> Unit, onPinConfirmed: (String) -> Unit) {
    var firstPin: String? by rememberSaveable { mutableStateOf(value = null) }
    var currentPin by rememberSaveable { mutableStateOf(value = "") }
    var errorCount by rememberSaveable { mutableStateOf(value = 0) }

    val isConfirmStep = firstPin != null
    val showError = errorCount > 0

    val context = LocalContext.current
    val isTv = remember { context.isTelevision }

    val onDigit: (Char) -> Unit = { digit ->
        if (currentPin.length < VAULT_PIN_LENGTH) {
            currentPin += digit
            if (currentPin.length == VAULT_PIN_LENGTH) {
                val pinJustEntered = currentPin
                if (!isConfirmStep) {
                    firstPin = pinJustEntered
                    currentPin = ""
                    errorCount = 0
                } else if (pinJustEntered == firstPin) {
                    onPinConfirmed(pinJustEntered)
                } else {
                    errorCount++
                    currentPin = ""
                }
            }
        }
    }
    val onBackspace: () -> Unit = {
        if (currentPin.isNotEmpty()) currentPin = currentPin.dropLast(n = 1)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = !isTv),
    ) {
        Surface(
            modifier = if (isTv) {
                Modifier.fillMaxWidth(
                    fraction = 0.72f,
                )
            } else {
                Modifier.fillMaxWidth()
            },
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            if (isTv) {
                // Landscape TV: info on the left, keypad on the right so it fits a short screen.
                Row(
                    modifier = Modifier.padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SetupPinHeader(
                        modifier = Modifier.weight(weight = 1f),
                        isConfirmStep = isConfirmStep,
                        filledCount = currentPin.length,
                        showError = showError,
                    )
                    Column(
                        modifier = Modifier.weight(weight = 1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PinKeypad(
                            modifier = Modifier.widthIn(max = 300.dp),
                            onDigit = onDigit,
                            onBackspace = onBackspace,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CancelButton(onClick = onDismiss)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 24.dp,
                            vertical = 28.dp,
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SetupPinHeader(
                        isConfirmStep = isConfirmStep,
                        filledCount = currentPin.length,
                        showError = showError,
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                    PinKeypad(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        onDigit = onDigit,
                        onBackspace = onBackspace,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    CancelButton(onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
private fun SetupPinHeader(
    isConfirmStep: Boolean,
    filledCount: Int,
    showError: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Lock icon — matches the vault PIN screen's icon box
        Box(
            modifier = Modifier
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = NextIcons.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = if (isConfirmStep) {
                stringResource(R.string.confirm_vault_pin)
            } else {
                stringResource(R.string.set_vault_pin)
            },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isConfirmStep) {
                stringResource(R.string.confirm_vault_pin_description)
            } else {
                stringResource(R.string.set_vault_pin_description)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(32.dp))
        PinDotsIndicator(
            filledCount = filledCount,
            error = showError,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (showError) {
            Text(
                text = stringResource(R.string.pins_do_not_match),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
    }
}
