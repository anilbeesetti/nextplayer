package dev.anilbeesetti.nextplayer.feature.videopicker.screens.vault

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.Sort
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.CancelButton
import dev.anilbeesetti.nextplayer.core.ui.components.MediaInfoSheet
import dev.anilbeesetti.nextplayer.core.ui.components.MediaQuickSettingsSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.rememberRestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusGroup
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusItem
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.CenterCircularProgressBar
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.PreserveMediaGridAnchor
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.SelectionActionsBar
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.SelectionBarAction
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoItem
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.mediaGridItems
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultBiometricButton
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultBiometricSetupDialog
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultPinPad
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultPinPrompt
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultProgressDialog
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultSettingsDialog
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerActionsHorizontalPadding
import dev.anilbeesetti.nextplayer.feature.videopicker.state.SelectionItem
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager

@Composable
fun VaultScreen(viewModel: VaultViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(
        key1 = lifecycleOwner,
        key2 = viewModel,
    ) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.events.collect { event ->
                when (event) {
                    is VaultEvent.VideosRelocated -> {
                        val message = context.resources.getQuantityString(
                            R.plurals.videos_relocated_to_movies,
                            event.count,
                            event.count,
                        )
                        Toast.makeText(
                            context,
                            message,
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
            }
        }
    }

    VaultScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@Composable
internal fun VaultScreenContent(state: VaultUiState, onAction: (VaultAction) -> Unit) {
    when (state.stage) {
        VaultStage.LOADING -> CenterCircularProgressBar()

        VaultStage.LOCKED -> VaultPinContent(
            prompt = VaultPinPrompt.UNLOCK,
            pinErrorCount = state.pinErrorCount,
            onSubmit = { onAction(VaultAction.SubmitUnlockPin(pin = it)) },
            onBiometricAuthenticated = if (state.biometricEnabled) {
                { onAction(VaultAction.BiometricAuthenticated) }
            } else {
                null
            },
            onNavigateUp = { onAction(VaultAction.NavigateUp) },
        )

        VaultStage.SET_PIN, VaultStage.CONFIRM_PIN -> {
            val isConfirmStep = state.stage == VaultStage.CONFIRM_PIN
            VaultPinContent(
                prompt = if (isConfirmStep) VaultPinPrompt.CONFIRM else VaultPinPrompt.SETUP,
                pinErrorCount = if (isConfirmStep) state.pinErrorCount else state.setPinGeneration,
                onSubmit = { pin ->
                    val action = if (isConfirmStep) {
                        VaultAction.SubmitPinConfirmation(pin)
                    } else {
                        VaultAction.SubmitNewPin(pin)
                    }
                    onAction(action)
                },
                onNavigateUp = { onAction(VaultAction.NavigateUp) },
            )
        }

        VaultStage.BIOMETRIC_SETUP -> VaultBiometricSetupDialog(
            onComplete = { onAction(VaultAction.CompleteBiometricSetup(enabled = it)) },
        )

        VaultStage.UNLOCKED -> VaultGalleryContent(
            state = state,
            onAction = onAction,
        )
    }

    if (state.isUnhiding) {
        VaultProgressDialog(message = stringResource(R.string.unhiding_videos_in_progress))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultPinContent(
    prompt: VaultPinPrompt,
    pinErrorCount: Int,
    onSubmit: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onBiometricAuthenticated: (() -> Unit)? = null,
) {
    Scaffold(
        topBar = {
            NextTopAppBar(
                title = "",
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier.tvFocusRing(),
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(id = R.string.navigate_up),
                        )
                    }
                },
            )
        },
        bottomBar = {
            onBiometricAuthenticated?.let { onAuthenticated ->
                VaultBiometricButton(
                    onAuthenticated = onAuthenticated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(
                            horizontal = 24.dp,
                            vertical = 8.dp,
                        ),
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { padding ->
        PinEntryContent(
            modifier = Modifier.padding(paddingValues = padding),
            prompt = prompt,
            pinErrorCount = pinErrorCount,
            onSubmit = onSubmit,
        )
    }
}

@Composable
private fun PinEntryContent(
    modifier: Modifier = Modifier,
    prompt: VaultPinPrompt,
    pinErrorCount: Int,
    onSubmit: (String) -> Unit,
) {
    // Reset input when the setup step changes or a PIN attempt fails.
    var pin by rememberSaveable(
        prompt,
        pinErrorCount,
    ) { mutableStateOf(value = "") }
    var showError by rememberSaveable(
        prompt,
        pinErrorCount,
    ) {
        mutableStateOf(value = pinErrorCount > 0)
    }

    val onDigit: (Char) -> Unit = { digit ->
        if (pin.length < VAULT_PIN_LENGTH) {
            showError = false
            pin += digit
            if (pin.length == VAULT_PIN_LENGTH) {
                onSubmit(pin)
            }
        }
    }
    val onBackspace: () -> Unit = {
        if (pin.isNotEmpty()) pin = pin.dropLast(n = 1)
    }

    VaultPinPad(
        prompt = prompt,
        filledCount = pin.length,
        showError = showError,
        onDigit = onDigit,
        onBackspace = onBackspace,
        modifier = modifier.fillMaxSize(),
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun VaultGalleryContent(state: VaultUiState, onAction: (VaultAction) -> Unit) {
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val focusState = rememberRestorableFocusState()
    val selectionManager = rememberSelectionManager()
    var showQuickSettings by rememberSaveable { mutableStateOf(value = false) }
    var showSettings by rememberSaveable { mutableStateOf(value = false) }
    var showDeleteConfirmation by rememberSaveable { mutableStateOf(value = false) }
    var showUnhideConfirmation by rememberSaveable { mutableStateOf(value = false) }

    val selectedCount = selectionManager.selectionItems.size
    val showSelectionActions = selectionManager.isInSelectionMode && selectedCount > 0
    val totalCount = state.hiddenVideos.size

    BackHandler(enabled = selectionManager.isInSelectionMode) {
        selectionManager.exitSelectionMode()
    }

    Scaffold(
        topBar = {
            NextTopAppBar(
                title = if (selectionManager.isInSelectionMode) {
                    ""
                } else {
                    stringResource(R.string.hidden_videos)
                },
                navigationIcon = {
                    if (selectionManager.isInSelectionMode) {
                        Row(
                            modifier = Modifier
                                .clip(shape = CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .clickable { selectionManager.exitSelectionMode() }
                                .padding(8.dp)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = NextIcons.Close,
                                contentDescription = stringResource(id = R.string.navigate_up),
                            )
                            Text(
                                text = stringResource(
                                    R.string.m_n_selected,
                                    selectedCount,
                                    totalCount,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    } else {
                        FilledTonalIconButton(
                            onClick = { onAction(VaultAction.NavigateUp) },
                            modifier = Modifier.tvFocusRing(),
                        ) {
                            Icon(
                                imageVector = NextIcons.ArrowBack,
                                contentDescription = stringResource(id = R.string.navigate_up),
                            )
                        }
                    }
                },
                actions = {
                    if (selectionManager.isInSelectionMode) {
                        NextTopAppBarAction(
                            onClick = {
                                if (selectedCount != totalCount) {
                                    state.hiddenVideos.forEach {
                                        selectionManager.selectVideo(video = it)
                                    }
                                } else {
                                    selectionManager.clearSelection()
                                }
                            },
                            modifier = Modifier.tvFocusRing(),
                        ) {
                            Icon(
                                imageVector = if (selectedCount != totalCount) {
                                    NextIcons.SelectAll
                                } else {
                                    NextIcons.DeselectAll
                                },
                                contentDescription = if (selectedCount != totalCount) {
                                    stringResource(R.string.select_all)
                                } else {
                                    stringResource(R.string.deselect_all)
                                },
                            )
                        }
                    } else {
                        NextTopAppBarAction(
                            onClick = { showSettings = true },
                            modifier = Modifier.tvFocusRing(),
                        ) {
                            Icon(
                                imageVector = NextIcons.Settings,
                                contentDescription = stringResource(R.string.vault_settings),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            VaultSelectionActionsSheet(
                show = showSelectionActions,
                contentFocusRequester = focusState.requester,
                onPlayAction = {
                    onAction(VaultAction.PlaySelected(selectionManager.selectionItems))
                    selectionManager.exitSelectionMode()
                },
                onInfoAction = {
                    val selected = selectionManager.selectionItems.firstOrNull()
                    val video = state.hiddenVideos.find {
                        it.uriString == (selected as? SelectionItem.Video)?.uriString
                    }
                    if (video != null) onAction(VaultAction.ShowMediaInfo(video = video))
                    selectionManager.exitSelectionMode()
                },
                showInfoAction = selectionManager.selectionItems.size == 1,
                onUnhideAction = { showUnhideConfirmation = true },
                onDeleteAction = { showDeleteConfirmation = true },
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { padding ->
        val panelPadding = padding.copy(
            bottom = if (showSelectionActions) padding.calculateBottomPadding() else 0.dp,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(panelPadding)
                .consumeWindowInsets(panelPadding)
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (!selectionManager.isInSelectionMode) {
                VaultListActions(
                    canShuffle = state.hiddenVideos.isNotEmpty(),
                    onShuffle = { onAction(VaultAction.Shuffle) },
                    onQuickSettings = { showQuickSettings = true },
                    isTv = isTv,
                )
            }
            val bottomPadding = if (showSelectionActions) 0.dp else padding.calculateBottomPadding()
            when {
                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(bottom = bottomPadding),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                }

                state.hiddenVideos.isEmpty() -> {
                    VaultEmptyState(contentPadding = PaddingValues(bottom = bottomPadding))
                }

                else -> {
                    BoxWithConstraints {
                        val columns = if (state.preferences.mediaLayoutMode ==
                            MediaLayoutMode.GRID
                        ) {
                            ((maxWidth - 16.dp) / 130.dp).toInt().coerceAtLeast(1)
                        } else {
                            1
                        }
                        val gridState = rememberLazyGridState()
                        PreserveMediaGridAnchor(
                            state = gridState,
                            folderColumns = 1,
                            videoColumns = columns,
                        ) { key ->
                            state.hiddenVideos.indexOfFirst { it.uriString == key }
                                .takeIf { it >= 0 }
                                ?.div(columns)
                        }
                        LazyVerticalGrid(
                            modifier = Modifier.fillMaxSize().restorableFocusGroup(
                                state = focusState,
                            ),
                            columns = GridCells.Fixed(1),
                            state = gridState,
                            contentPadding = PaddingValues(
                                start = 8.dp,
                                end = 8.dp,
                                top = 8.dp,
                                bottom = bottomPadding + 8.dp,
                            ),
                        ) {
                            mediaGridItems(
                                items = state.hiddenVideos,
                                columns = columns,
                                spacing = 0.dp,
                                itemKey = { it.uriString },
                            ) { _, video, cellModifier ->
                                VideoItem(
                                    modifier = cellModifier
                                        .padding(2.dp)
                                        .restorableFocusItem(
                                            state = focusState,
                                            video.uriString,
                                        ),
                                    video = video,
                                    isRecentlyPlayedVideo = false,
                                    preferences = state.preferences,
                                    selectionNumber = selectionManager.selectionNumber(
                                        video.uriString,
                                    ),
                                    onClick = {
                                        if (selectionManager.isInSelectionMode) {
                                            selectionManager.toggleVideoSelection(video = video)
                                        } else {
                                            onAction(VaultAction.PlayVideo(video = video))
                                        }
                                    },
                                    onLongClick = {
                                        selectionManager.toggleVideoSelection(video = video)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        VaultSettingsDialog(
            biometricEnabled = state.biometricEnabled,
            onBiometricEnabledChange = { onAction(VaultAction.SetBiometricEnabled(enabled = it)) },
            onDismiss = { showSettings = false },
        )
    }

    if (showQuickSettings) {
        MediaQuickSettingsSheet(
            layoutMode = state.preferences.mediaLayoutMode,
            sort = state.sort,
            sortOptions = listOf(
                Sort.By.TITLE,
                Sort.By.LENGTH,
                Sort.By.DATE,
                Sort.By.SIZE,
            ),
            dateLabel = R.string.date_hidden,
            onDismiss = { showQuickSettings = false },
            onChange = { layout, sort ->
                onAction(
                    VaultAction.UpdateQuickSettings(
                        layoutMode = layout,
                        sort = sort,
                    ),
                )
            },
        )
    }

    if (showDeleteConfirmation) {
        NextDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = {
                Text(
                    text = if (selectedCount == 1) {
                        stringResource(R.string.delete_one_video_from_vault)
                    } else {
                        stringResource(
                            R.string.delete_videos_from_vault,
                            selectedCount,
                        )
                    },
                )
            },
            content = { Text(text = stringResource(R.string.delete_from_vault_info)) },
            confirmButton = {
                Button(
                    colors = destructiveButtonColors(),
                    onClick = {
                        onAction(VaultAction.DeleteSelected(selectionManager.selectionItems))
                        selectionManager.exitSelectionMode()
                        showDeleteConfirmation = false
                    },
                ) { Text(text = stringResource(R.string.delete)) }
            },
            dismissButton = { CancelButton(onClick = { showDeleteConfirmation = false }) },
        )
    }

    if (showUnhideConfirmation) {
        NextDialog(
            onDismissRequest = { showUnhideConfirmation = false },
            title = { Text(text = stringResource(R.string.unhide)) },
            content = {
                Text(
                    text = if (selectedCount == 1) {
                        stringResource(R.string.unhide_one_video_confirmation)
                    } else {
                        stringResource(
                            R.string.unhide_videos_confirmation,
                            selectedCount,
                        )
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAction(VaultAction.UnhideSelected(selectionManager.selectionItems))
                        selectionManager.exitSelectionMode()
                        showUnhideConfirmation = false
                    },
                ) { Text(text = stringResource(R.string.unhide)) }
            },
            dismissButton = { CancelButton(onClick = { showUnhideConfirmation = false }) },
        )
    }

    state.mediaInfo?.let { mediaInfo ->
        MediaInfoSheet(
            mediaInfo = mediaInfo,
            onDismiss = { onAction(VaultAction.DismissMediaInfo) },
        )
    }
}

@Composable
private fun VaultListActions(
    canShuffle: Boolean,
    onShuffle: () -> Unit,
    onQuickSettings: () -> Unit,
    isTv: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = MediaPickerActionsHorizontalPadding,
                top = 13.dp,
                end = MediaPickerActionsHorizontalPadding,
                bottom = 8.dp,
            )
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            FilledTonalButton(
                onClick = onShuffle,
                enabled = canShuffle,
                modifier = Modifier.tvFocusRing(isTv = isTv),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = stringResource(R.string.playlist_shuffle),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        FilledTonalIconButton(
            onClick = onQuickSettings,
            modifier = Modifier.tvFocusRing(isTv = isTv).size(42.dp),
        ) {
            Icon(
                imageVector = NextIcons.Sort,
                contentDescription = stringResource(R.string.quick_settings),
            )
        }
    }
}

@Composable
private fun VaultEmptyState(contentPadding: PaddingValues) {
    NextEmptyState(
        icon = NextIcons.Lock,
        title = stringResource(R.string.vault_empty_title),
        description = stringResource(R.string.vault_empty_description),
        modifier = Modifier.fillMaxSize()
            .padding(contentPadding),
    )
}

@Composable
private fun VaultSelectionActionsSheet(
    show: Boolean,
    contentFocusRequester: FocusRequester,
    onPlayAction: () -> Unit,
    onInfoAction: () -> Unit,
    showInfoAction: Boolean,
    onUnhideAction: () -> Unit,
    onDeleteAction: () -> Unit,
) {
    SelectionActionsBar(
        show = show,
        contentFocusRequester = contentFocusRequester,
        actions = buildList {
            add(
                SelectionBarAction(
                    label = R.string.play,
                    icon = NextIcons.Play,
                    onClick = onPlayAction,
                ),
            )
            if (showInfoAction) {
                add(
                    SelectionBarAction(
                        label = R.string.info,
                        icon = NextIcons.Info,
                        onClick = onInfoAction,
                    ),
                )
            }
            add(
                SelectionBarAction(
                    label = R.string.unhide,
                    icon = NextIcons.Lock,
                    onClick = onUnhideAction,
                ),
            )
            add(
                SelectionBarAction(
                    label = R.string.delete,
                    icon = NextIcons.Delete,
                    onClick = onDeleteAction,
                ),
            )
        },
    )
}

@PreviewLightDark
@Composable
private fun VaultPinContentPreview() {
    NextPlayerTheme {
        VaultPinContent(
            prompt = VaultPinPrompt.UNLOCK,
            pinErrorCount = 0,
            onSubmit = {},
            onNavigateUp = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun VaultEmptyStatePreview() {
    NextPlayerTheme { Surface { VaultEmptyState(contentPadding = PaddingValues()) } }
}
