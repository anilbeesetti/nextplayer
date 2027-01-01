package dev.anilbeesetti.nextplayer.feature.videopicker.screens.vault

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import dev.anilbeesetti.nextplayer.core.ui.components.AnimatedListSelectionToolbar
import dev.anilbeesetti.nextplayer.core.ui.components.BindPlaybackOverlayHidden
import dev.anilbeesetti.nextplayer.core.ui.components.CancelButton
import dev.anilbeesetti.nextplayer.core.ui.components.ExpressiveDialog
import dev.anilbeesetti.nextplayer.core.ui.components.MediaInfoSheet
import dev.anilbeesetti.nextplayer.core.ui.components.MediaListItemSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.MediaQuickSettingsSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextEmptyState
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextListViewportShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.SelectionBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.TopAppBarActionStyle
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberRestorableFocusState
import dev.anilbeesetti.nextplayer.core.ui.components.rememberScrollToTopOnSort
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusGroup
import dev.anilbeesetti.nextplayer.core.ui.components.restorableFocusItem
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.core.ui.theme.listActionLabelStyle
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.CenterCircularProgressBar
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.MediaDragSelection
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.PreserveMediaGridAnchor
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.VideoItem
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.mediaGridItems
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultBiometricButton
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultBiometricSetupDialog
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultPinPad
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultPinPrompt
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultProgressDialog
import dev.anilbeesetti.nextplayer.feature.videopicker.composables.vault.VaultSettingsSheet
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaPickerActionsHorizontalPadding
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.MediaSelectionToolbar
import dev.anilbeesetti.nextplayer.feature.videopicker.screens.mediapicker.SelectionActionsSheet
import dev.anilbeesetti.nextplayer.feature.videopicker.state.rememberSelectionManager
import dev.anilbeesetti.nextplayer.feature.videopicker.state.toSelectedVideo

@Composable
fun VaultScreen(viewModel: VaultViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BindPlaybackOverlayHidden(hidden = state.stage != VaultStage.UNLOCKED)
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
    BackHandler(enabled = state.stage.isChangingPin) { onAction(VaultAction.NavigateUp) }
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

        VaultStage.VERIFY_CURRENT_PIN -> VaultPinContent(
            prompt = VaultPinPrompt.CURRENT,
            pinErrorCount = state.pinErrorCount,
            onSubmit = { onAction(VaultAction.SubmitUnlockPin(pin = it)) },
            onNavigateUp = { onAction(VaultAction.NavigateUp) },
        )

        VaultStage.SET_PIN,
        VaultStage.CONFIRM_PIN,
        VaultStage.SET_NEW_PIN,
        VaultStage.CONFIRM_NEW_PIN,
        -> {
            val prompt = when (state.stage) {
                VaultStage.SET_NEW_PIN -> VaultPinPrompt.NEW
                VaultStage.CONFIRM_NEW_PIN -> VaultPinPrompt.CONFIRM_NEW
                VaultStage.CONFIRM_PIN -> VaultPinPrompt.CONFIRM
                else -> VaultPinPrompt.SETUP
            }
            val isConfirmStep =
                prompt == VaultPinPrompt.CONFIRM || prompt == VaultPinPrompt.CONFIRM_NEW
            VaultPinContent(
                prompt = prompt,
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
        contentWindowInsets = playbackScreenInsets(),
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
    var pin by remember(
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
    val videoPreferences = state.preferences.copy(showPathField = false)
    val selectionManager = rememberSelectionManager()
    val haptic = LocalHapticFeedback.current
    val dragSelection = remember(
        state.hiddenVideos,
        selectionManager,
    ) {
        MediaDragSelection(
            { state.hiddenVideos.map { it.toSelectedVideo() } },
            selectionManager,
        )
    }
    val gridState = rememberLazyGridState()
    val scrollToTopOnSort = rememberScrollToTopOnSort(
        appliedSort = state.appliedSort,
        state = gridState,
    )
    var showQuickSettings by rememberSaveable { mutableStateOf(value = false) }
    var showSettings by rememberSaveable { mutableStateOf(value = false) }
    var showDeleteConfirmation by rememberSaveable { mutableStateOf(value = false) }
    var showUnhideConfirmation by rememberSaveable { mutableStateOf(value = false) }

    val selectedCount = selectionManager.selectionItems.size
    val hasSelection = selectedCount > 0
    var showSelectionActions by rememberSaveable(hasSelection) { mutableStateOf(false) }
    val totalCount = state.hiddenVideos.size

    LaunchedEffect(
        state.hiddenVideos,
        state.isLoading,
    ) {
        if (!state.isLoading) {
            val ids = state.hiddenVideos.mapTo(mutableSetOf()) { it.uriString }
            selectionManager.retainSelection { it.id in ids }
        }
    }

    BackHandler(enabled = selectionManager.isInSelectionMode) {
        selectionManager.exitSelectionMode()
    }

    Scaffold(
        contentWindowInsets = playbackScreenInsets(),
        topBar = {
            NextTopAppBar(
                title = stringResource(R.string.hidden_videos),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = {
                            if (selectionManager.isInSelectionMode) {
                                selectionManager.exitSelectionMode()
                            } else {
                                onAction(VaultAction.NavigateUp)
                            }
                        },
                        modifier = Modifier.tvFocusRing(),
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
                        )
                    }
                },
                actions = {
                    NextTopAppBarAction(
                        onClick = { showSettings = true },
                        style = TopAppBarActionStyle.TONAL,
                        modifier = Modifier.tvFocusRing(),
                    ) {
                        Icon(
                            imageVector = NextIcons.Settings,
                            contentDescription = stringResource(R.string.vault_settings),
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { padding ->
        val panelPadding = padding.copy(bottom = 0.dp)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(panelPadding)
                .consumeWindowInsets(panelPadding)
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = 13.dp,
                        bottom = 8.dp,
                    )
                    .heightIn(min = 48.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                AnimatedListSelectionToolbar(
                    selectionCount = selectedCount.takeIf { selectionManager.isInSelectionMode },
                    normalActions = {
                        VaultListActions(
                            canShuffle = state.hiddenVideos.isNotEmpty(),
                            onShuffle = { onAction(VaultAction.Shuffle) },
                            onQuickSettings = { showQuickSettings = true },
                            isTv = isTv,
                        )
                    },
                ) { count ->
                    MediaSelectionToolbar(
                        selectionCount = count,
                        totalItemsSize = totalCount,
                        selectionManager = selectionManager,
                        onSelectAll = { selectionManager.selectAll(state.hiddenVideos) },
                        modifier = Modifier.padding(
                            horizontal = MediaPickerActionsHorizontalPadding,
                        ),
                        focusModifier = Modifier.tvFocusRing(isTv = isTv),
                    ) {
                        NextTopAppBarAction(
                            onClick = { showSelectionActions = true },
                            enabled = hasSelection,
                            modifier = Modifier.tvFocusRing(isTv = isTv),
                        ) {
                            Icon(
                                imageVector = NextIcons.MoreVert,
                                contentDescription = stringResource(R.string.more),
                            )
                        }
                    }
                }
            }
            val bottomPadding = padding.calculateBottomPadding()
            when {
                state.isLoading && state.hiddenVideos.isEmpty() -> {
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
                        val isGrid = state.preferences.mediaLayoutMode == MediaLayoutMode.GRID
                        val columns = if (isGrid) {
                            ((maxWidth - 16.dp) / 130.dp).toInt().coerceAtLeast(1)
                        } else {
                            1
                        }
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
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .clip(NextListViewportShape)
                                .fillMaxSize()
                                .then(
                                    dragSelection.gestureModifier(gridState) {
                                        gridState.layoutInfo.afterContentPadding
                                    },
                                )
                                .restorableFocusGroup(state = focusState),
                            columns = GridCells.Fixed(1),
                            state = gridState,
                            verticalArrangement = Arrangement.spacedBy(
                                if (isGrid) 0.dp else MediaListItemSpacing,
                            ),
                            contentPadding = PaddingValues(
                                top = 4.dp,
                                bottom = bottomPadding + 8.dp,
                            ),
                        ) {
                            mediaGridItems(
                                items = state.hiddenVideos,
                                columns = columns,
                                spacing = 0.dp,
                                itemKey = { it.uriString },
                            ) { index, video, cellModifier ->
                                VideoItem(
                                    modifier = cellModifier
                                        .then(dragSelection.trackCell(video.uriString))
                                        .padding(2.dp)
                                        .restorableFocusItem(
                                            state = focusState,
                                            video.uriString,
                                        ),
                                    video = video,
                                    isRecentlyPlayedVideo = false,
                                    preferences = videoPreferences,
                                    isFirstItem = index == 0,
                                    isLastItem = index == state.hiddenVideos.lastIndex,
                                    selectionNumber = selectionManager.selectionNumber(
                                        video.uriString,
                                    ),
                                    onClick = {
                                        if (selectionManager.isInSelectionMode) {
                                            haptic.performHapticFeedback(
                                                HapticFeedbackType.VirtualKey,
                                            )
                                            selectionManager.toggleVideoSelection(video = video)
                                        } else {
                                            onAction(VaultAction.PlayVideo(video = video))
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectionManager.toggleVideoSelection(video = video)
                                        dragSelection.arm(video.toSelectedVideo())
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSelectionActions && hasSelection) {
        val selected = selectionManager.selectionItems
        SelectionActionsSheet(
            selection = selected,
            showThumbnails = state.preferences.showThumbnailField,
            onDismiss = { showSelectionActions = false },
            onPlayAction = {
                onAction(VaultAction.PlaySelected(selected))
                selectionManager.exitSelectionMode()
            },
            actions = buildList {
                if (selectedCount == 1) {
                    val video = state.hiddenVideos.find { it.uriString == selected.first().id }
                    if (video != null) {
                        add(
                            SelectionBarAction(
                                label = R.string.info,
                                icon = NextIcons.Info,
                                onClick = {
                                    onAction(VaultAction.ShowMediaInfo(video))
                                    selectionManager.exitSelectionMode()
                                },
                            ),
                        )
                    }
                }
                add(
                    SelectionBarAction(
                        label = R.string.unhide,
                        icon = NextIcons.Lock,
                        onClick = { showUnhideConfirmation = true },
                    ),
                )
                add(
                    SelectionBarAction(
                        label = R.string.delete,
                        icon = NextIcons.Delete,
                        destructive = true,
                        onClick = { showDeleteConfirmation = true },
                    ),
                )
            },
        )
    }

    if (showSettings) {
        VaultSettingsSheet(
            biometricEnabled = state.biometricEnabled,
            onBiometricEnabledChange = { onAction(VaultAction.SetBiometricEnabled(enabled = it)) },
            onChangePin = { onAction(VaultAction.ChangePin) },
            onDismiss = { showSettings = false },
        )
    }

    if (showQuickSettings) {
        MediaQuickSettingsSheet(
            layoutMode = state.preferences.mediaLayoutMode,
            sort = state.sort,
            onSortChange = scrollToTopOnSort,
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
        ExpressiveDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = if (selectedCount == 1) {
                stringResource(R.string.delete_one_video_from_vault)
            } else {
                stringResource(
                    R.string.delete_videos_from_vault,
                    selectedCount,
                )
            },
        ) {
            Text(
                text = stringResource(R.string.delete_from_vault_info),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    onClick = { showDeleteConfirmation = false },
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.cancel)) }
                Button(
                    colors = destructiveButtonColors(),
                    modifier = Modifier.tvFocusRing(),
                    onClick = {
                        onAction(VaultAction.DeleteSelected(selectionManager.selectionItems))
                        selectionManager.exitSelectionMode()
                        showDeleteConfirmation = false
                    },
                ) { Text(text = stringResource(R.string.delete)) }
            }
        }
    }

    if (showUnhideConfirmation) {
        ExpressiveDialog(
            onDismissRequest = { showUnhideConfirmation = false },
            title = stringResource(R.string.unhide),
        ) {
            Text(
                text = if (selectedCount == 1) {
                    stringResource(R.string.unhide_one_video_confirmation)
                } else {
                    stringResource(
                        R.string.unhide_videos_confirmation,
                        selectedCount,
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    onClick = { showUnhideConfirmation = false },
                    modifier = Modifier.tvFocusRing(),
                ) { Text(text = stringResource(R.string.cancel)) }
                Button(
                    modifier = Modifier.tvFocusRing(),
                    onClick = {
                        onAction(VaultAction.UnhideSelected(selectionManager.selectionItems))
                        selectionManager.exitSelectionMode()
                        showUnhideConfirmation = false
                    },
                ) { Text(text = stringResource(R.string.unhide)) }
            }
        }
    }

    state.mediaInfo?.let { mediaInfo ->
        MediaInfoSheet(
            mediaInfo = mediaInfo,
            showLocation = false,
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
                horizontal = MediaPickerActionsHorizontalPadding,
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            FilledTonalButton(
                onClick = onShuffle,
                enabled = canShuffle,
                modifier = Modifier.tvFocusRing(isTv = isTv),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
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
                    style = listActionLabelStyle,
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
