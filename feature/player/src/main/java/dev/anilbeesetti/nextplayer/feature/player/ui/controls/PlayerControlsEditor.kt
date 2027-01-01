package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.MaximumCenteredBottomSlots
import dev.anilbeesetti.nextplayer.core.model.MaximumShortcutSlots
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutOptions
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.core.model.canEdit
import dev.anilbeesetti.nextplayer.core.model.withPictureInPictureFallback
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.AboveSeekbarControlSize
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlPaletteItem
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlSlotButton
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlSlotSurface
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialogDefaults
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenu
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenuItem
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsSheet
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlDropTarget
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlPainter
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.core.ui.components.seekbarStyleLabel
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayPauseIconInset
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlaybackSkipButtonSize
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlaybackSkipIconSize
import dev.anilbeesetti.nextplayer.feature.player.state.BottomControlsEditHistory
import dev.anilbeesetti.nextplayer.feature.player.state.ChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.PlayerSystemBarsEffect

@Composable
internal fun PlayerControlsEditor(
    layout: BottomControlsLayout,
    progressState: ProgressStateWithTickInterval,
    chaptersState: ChaptersState,
    showRemainingTime: Boolean,
    showRemainingTimeAtEnd: Boolean,
    seekbarLayout: SeekbarLayout = SeekbarLayout.TIME_ON_SIDES,
    isPipSupported: Boolean = true,
    isTv: Boolean = false,
    shortcutAlignment: Alignment.Horizontal = Alignment.Start,
    orientation: BottomControlsOrientation = BottomControlsOrientation.LANDSCAPE,
    options: PlayerLayoutOptions = PlayerLayoutOptions(),
    allowUnchangedApply: Boolean = false,
    onEdit: (BottomControlsEdit) -> Unit,
    onDismiss: () -> Unit,
    seekbarStyle: SeekbarStyle? = null,
    systemBarsEffect: @Composable (Boolean) -> Unit = {},
) {
    val isPortrait = orientation == BottomControlsOrientation.PORTRAIT
    var playbackMenuOpen by remember { mutableStateOf(false) }
    var timeMenuAnchor by remember { mutableStateOf<TimeButtonLabel?>(null) }
    var seekbarMenuOpen by remember { mutableStateOf(false) }
    var menuSlot by remember { mutableStateOf<BottomControlSlot?>(null) }
    var pickerSlot by remember { mutableStateOf<BottomControlSlot?>(null) }
    var moveSource by remember {
        mutableStateOf<Pair<BottomControlSlot, BottomControlAction>?>(null)
    }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showLayoutSettings by remember { mutableStateOf(false) }
    val startingLayout = remember(
        layout,
        isPipSupported,
    ) {
        layout.withPictureInPictureFallback(isPipSupported)
    }
    val createHistory = {
        BottomControlsEditHistory(
            startingLayout,
            orientation,
            isPipSupported,
            seekbarLayout,
            options,
            seekbarStyle,
        )
    }
    val history = rememberSaveable(
        startingLayout,
        orientation,
        isPipSupported,
        seekbarLayout,
        options,
        seekbarStyle,
        saver = BottomControlsEditHistory.saver(createHistory),
        init = createHistory,
    )
    systemBarsEffect(history.options.showSystemBarsWithControls)
    val draftLayout = history.layout
    var toolbarPosition by remember { mutableStateOf<EditorToolbarPosition?>(null) }
    var toolbarAnchors by remember { mutableStateOf(EditorToolbarAnchors()) }
    fun clearSelection() {
        playbackMenuOpen = false
        timeMenuAnchor = null
        seekbarMenuOpen = false
        menuSlot = null
        pickerSlot = null
        moveSource = null
    }
    fun openLayoutSettings() {
        clearSelection()
        showLayoutSettings = true
    }
    fun undoEdit() {
        clearSelection()
        history.undo()
    }
    fun redoEdit() {
        clearSelection()
        history.redo()
    }
    val applyEdits = { onEdit(history.batch) }
    val hasChapters = chaptersState.chapters.isNotEmpty()
    val draftActions = remember(
        draftLayout,
        isPipSupported,
        hasChapters,
        isTv,
        history.seekbarLayout,
    ) {
        PlayerBottomControlActions(
            layout = draftLayout,
            isPipSupported = isPipSupported,
            hasChapters = hasChapters,
            isTv = isTv,
            seekbarLayout = history.seekbarLayout,
        )
    }
    val playbackPosition = draftLayout.playbackControlsPosition

    val haptics = LocalHapticFeedback.current
    val dragState = remember(haptics) { PlaybackGroupDragState(haptics) }
    val direction = LocalLayoutDirection.current
    fun movePlaybackGroup(position: PlaybackControlsPosition) {
        clearSelection()
        history.move(position)
    }

    val hasUnsavedChanges = history.hasChanges
    val requestExit = {
        if (dragState.isDragging) {
            dragState.cancel()
        } else if (hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }
    BackHandler(onBack = requestExit)

    if (showLayoutSettings) {
        LayoutSettingsSheet(
            options = history.options,
            onOptionsChange = history::setOptions,
            onDismiss = { showLayoutSettings = false },
            followSystemBarSetting = true,
        )
    }

    if (showDiscardDialog) {
        NextDialog(
            title = stringResource(R.string.discard_control_layout_title),
            onDismissRequest = { showDiscardDialog = false },
            content = { Text(stringResource(R.string.discard_control_layout_description)) },
            dismissButton = {
                FilledTonalButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.keep_editing_control_layout))
                }
            },
            confirmButton = {
                Button(
                    onClick = onDismiss,
                    colors = destructiveButtonColors(),
                ) {
                    Text(stringResource(R.string.discard_control_layout))
                }
            },
        )
    }

    fun assign(
        slot: BottomControlSlot,
        action: BottomControlAction?,
        automaticShortcut: BottomControlAction? = null,
    ) {
        val edit = BottomControlsEdit.Assign(
            orientation,
            slot,
            action,
            automaticShortcut,
        )
        history.assign(edit)
        clearSelection()
    }

    @Composable
    fun slotButton(
        slot: BottomControlSlot,
        assignedAction: BottomControlAction?,
        automatic: Boolean,
        displayIndex: Int,
        size: Dp = BottomUtilityButtonWidth,
    ) {
        val action = assignedAction.takeUnless {
            draftActions.timeAboveSeekbar && it == BottomControlAction.CHAPTERS
        }
        val automaticShortcut = action.takeIf { automatic }
        Box {
            BottomControlSlotButton(
                slot = slot,
                action = action,
                orientation = orientation,
                isSelected = slot == menuSlot || slot == moveSource?.first,
                onClick = {
                    val source = moveSource
                    when {
                        source?.first == slot -> moveSource = null

                        source != null -> assign(
                            slot,
                            source.second,
                            automaticShortcut,
                        )

                        action == null -> pickerSlot = slot

                        else -> menuSlot = slot
                    }
                },
                onDrop = {
                    assign(
                        slot,
                        it,
                        automaticShortcut,
                    )
                },
                size = size,
                inset = 0.dp,
                highlighted = true,
                dropHaptics = true,
                displayIndex = displayIndex,
            )
            NextOverflowMenu(
                expanded = menuSlot == slot,
                onDismissRequest = { menuSlot = null },
                visibleAnchorGap = 4.dp,
                shape = MaterialTheme.shapes.medium,
            ) {
                NextOverflowMenuItem(
                    label = stringResource(R.string.replace_control),
                    icon = NextIcons.Edit,
                    onClick = {
                        menuSlot = null
                        pickerSlot = slot
                    },
                )
                NextOverflowMenuItem(
                    label = stringResource(R.string.remove),
                    icon = NextIcons.RemoveCircleOutline,
                    onClick = {
                        assign(
                            slot,
                            null,
                            automaticShortcut,
                        )
                    },
                )
                NextOverflowMenuItem(
                    label = stringResource(R.string.move),
                    icon = NextIcons.Reorder,
                    onClick = {
                        menuSlot = null
                        moveSource = action?.let { slot to it }
                    },
                )
            }
        }
    }

    val playbackGroup: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier) {
            EditablePlaybackControls(
                modifier = Modifier
                    .onGloballyPositioned {
                        val bounds = it.boundsInRoot()
                        dragState.groupBounds = bounds
                        if (!isPortrait && playbackPosition == PlaybackControlsPosition.CENTER) {
                            toolbarAnchors = toolbarAnchors.copy(centeredPlayback = bounds)
                        }
                    }
                    .graphicsLayer { alpha = if (!dragState.isDragging) 1f else 0f }
                    .dragPlaybackGroup(
                        dragState,
                        playbackPosition,
                        direction,
                        ::movePlaybackGroup,
                    ),
                position = playbackPosition,
                menuOpen = playbackMenuOpen,
                onOpenMenu = {
                    moveSource = null
                    playbackMenuOpen = true
                },
                onDismissMenu = { playbackMenuOpen = false },
                onPositionSelected = ::movePlaybackGroup,
            )
        }
    }

    val reveal = remember { Animatable(0f) }
    val focusRequester = remember { FocusRequester() }
    val inputModeManager = LocalInputModeManager.current
    val editorDensity = LocalDensity.current
    val editorTitle = stringResource(
        if (isPortrait) R.string.edit_portrait_controls else R.string.edit_landscape_controls,
    )
    LaunchedEffect(reveal) {
        if (inputModeManager.inputMode == InputMode.Keyboard) focusRequester.requestFocus()
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 300,
                easing = FastOutSlowInEasing,
            ),
        )
    }
    val revealControls = Modifier.graphicsLayer {
        alpha = ((reveal.value - 0.4f) / 0.6f).coerceIn(
            0f,
            1f,
        )
    }
    val content: @Composable BoxWithConstraintsScope.() -> Unit = {
        val padding = playerControlsInsets.asPaddingValues()
        val bottomWidth = maxWidth - padding.calculateStartPadding(direction) -
            padding.calculateEndPadding(direction) - BottomControlsHorizontalPadding * 2
        val inlineTitleSlots = if (isPortrait) {
            (inlineTopActionCount(maxWidth) + 1).coerceAtMost(BottomControlsArea.TITLE.slotCount)
        } else {
            BottomControlsArea.TITLE.slotCount
        }
        fun slots(area: BottomControlsArea) = List(area.slotCount) {
            BottomControlSlot(
                area,
                it,
            )
        }
        val timeline = draftActions.timelineActions(
            width = bottomWidth,
            isPortrait = isPortrait,
            fontScale = LocalDensity.current.fontScale,
        )
        val centeredSlots = if (playbackPosition == PlaybackControlsPosition.CENTER) {
            draftActions.centeredBottomEditorSlots(timeline.movedFromAbove)
        } else {
            emptyList()
        }
        val utilities = if (playbackPosition == PlaybackControlsPosition.CENTER) {
            BottomUtilityPlacement(
                before = centeredSlots,
                after = emptyList(),
            )
        } else {
            placeBottomUtilities(
                width = bottomWidth,
                playbackPosition = playbackPosition,
                before = slots(BottomControlsArea.BEFORE_PLAYBACK),
                after = slots(BottomControlsArea.AFTER_PLAYBACK),
                bottomCenter = emptyList(),
                isAssigned = { draftLayout.slots(it.area)[it.index] != null },
            )
        }
        val topSlots = slots(BottomControlsArea.TITLE).take(inlineTitleSlots)
        val seekbarSlots = if (draftActions.timeAboveSeekbar) {
            slots(BottomControlsArea.ABOVE_SEEKBAR) - timeline.movedFromAbove.toSet()
        } else {
            emptyList()
        }
        val shortcuts = draftActions.shortcutEditorSlots(
            timeline.below.overflow,
        )
        val automaticShortcuts = shortcuts.filter { it.isAutomatic }.associate {
            it.slot to
                it.action
        }
        val editableSlots = (
            topSlots + utilities.before + utilities.after +
                shortcuts.map { it.slot } + seekbarSlots
            )
            .filter(orientation::canEdit)

        val slot = pickerSlot
        if (slot != null) {
            CompositionLocalProvider(LocalDensity provides editorDensity) {
                Dialog(
                    onDismissRequest = { pickerSlot = null },
                    properties = NextDialogDefaults.dialogProperties,
                ) {
                    Surface(
                        modifier = Modifier.padding(horizontal = NextDialogDefaults.dialogMargin)
                            .widthIn(max = 600.dp)
                            .fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.extraLarge,
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.bottom_controls_choose_action),
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.titleLarge,
                            )
                            ControlPalette(
                                layout = draftLayout,
                                orientation = orientation,
                                editableSlots = editableSlots,
                                isPipSupported = isPipSupported,
                                chaptersAreFixed = draftActions.timeAboveSeekbar,
                                onPick = {
                                    assign(
                                        slot,
                                        it,
                                        automaticShortcuts[slot],
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        Column(Modifier.fillMaxSize()) {
            ControlsTopView(
                modifier = if (isPortrait) {
                    revealControls
                } else {
                    revealControls.focusRequester(focusRequester)
                },
                title = stringResource(R.string.media_name),
                titleColor = Color.White.copy(alpha = 0.38f),
                videoDecoderMode = null,
                inlineActionCount = 0,
                onBackClick = requestExit,
                backEnabled = !isPortrait,
                moreEnabled = false,
                titleModifier = Modifier.onGloballyPositioned {
                    if (!isPortrait) toolbarAnchors = toolbarAnchors.copy(title = it.boundsInRoot())
                },
                titleActionsModifier = Modifier.onGloballyPositioned {
                    if (!isPortrait) {
                        toolbarAnchors = toolbarAnchors.copy(titleActions = it.boundsInRoot())
                    }
                },
                titleSlotContent = {
                    topSlots.forEach { slot ->
                        slotButton(
                            slot,
                            draftLayout.slots(slot.area)[slot.index],
                            false,
                            slot.index,
                        )
                    }
                },
            )

            PlayerShortcutRowLayout(
                shortcutAlignment,
                revealControls.onGloballyPositioned {
                    if (!isPortrait) {
                        toolbarAnchors = toolbarAnchors.copy(
                            shortcutsBottom = it.boundsInRoot().bottom,
                        )
                    }
                },
            ) {
                for ((index, shortcut) in shortcuts.withIndex()) {
                    key(shortcut.slot) {
                        if (shortcut.action == BottomControlAction.LOCK) {
                            PlayerActionButton(
                                icon = bottomControlPainter(BottomControlAction.LOCK),
                                label = BottomControlAction.LOCK.labelRes,
                                enabled = false,
                                onClick = {},
                            )
                        } else {
                            slotButton(
                                shortcut.slot,
                                shortcut.action,
                                shortcut.isAutomatic,
                                index,
                            )
                        }
                    }
                }
                if (shortcuts.size < MaximumShortcutSlots) {
                    AddControlSlotButton(
                        label = R.string.add_shortcut_slot,
                        scrollToButton = history.batch.resizeShortcuts != null,
                        slotCount = shortcuts.size,
                        onClick = { history.resizeShortcuts(shortcuts.size + 1) },
                    )
                }
            }

            Box(
                modifier = revealControls
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(
                        start =
                            padding.calculateStartPadding(direction) +
                                BottomControlsHorizontalPadding,
                        end =
                            padding.calculateEndPadding(
                                direction,
                            ) + BottomControlsHorizontalPadding,
                    ),
            ) {
                val transportAtBottom = playbackPosition != PlaybackControlsPosition.CENTER
                if (moveSource != null) {
                    Text(
                        text = stringResource(R.string.bottom_controls_move_hint),
                        modifier = Modifier.align(
                            if (transportAtBottom) Alignment.Center else Alignment.TopCenter,
                        )
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            ControlsBottomView(
                modifier = revealControls.fillMaxWidth().onGloballyPositioned {
                    if (!isPortrait) {
                        toolbarAnchors = toolbarAnchors.copy(
                            bottomControlsTop = it.boundsInRoot().top,
                        )
                    }
                },
                progressState = progressState,
                chaptersState = chaptersState,
                showRemainingTime = showRemainingTime,
                showRemainingTimeAtEnd = showRemainingTimeAtEnd,
                seekbarLayout = history.seekbarLayout,
                seekbarStyle = history.seekbarStyle,
                seekbarSlot = { content ->
                    EditableSeekbar(
                        menuOpen = seekbarMenuOpen,
                        style =
                            history.seekbarStyle ?: if (history.options.useMaterialYouControls) {
                                SeekbarStyle.THICK
                            } else {
                                SeekbarStyle.CLASSIC
                            },
                        onOpenMenu = {
                            clearSelection()
                            seekbarMenuOpen = true
                        },
                        onDismissMenu = { seekbarMenuOpen = false },
                        onStyleSelected = {
                            clearSelection()
                            history.setSeekbarStyle(it)
                        },
                        content = content,
                    )
                },
                aboveSeekbarActions = {
                    seekbarSlots.forEach { slot ->
                        slotButton(
                            slot,
                            draftLayout.slots(slot.area)[slot.index],
                            false,
                            slot.index,
                            size = AboveSeekbarControlSize,
                        )
                    }
                },
                timeButtonSlot = { label, content ->
                    EditableTimeButton(
                        menuOpen = timeMenuAnchor == label,
                        alternateLayout = history.alternateSeekbarLayout,
                        onOpenMenu = {
                            clearSelection()
                            timeMenuAnchor = label
                        },
                        onDismissMenu = { timeMenuAnchor = null },
                        onLayoutSelected = {
                            clearSelection()
                            history.setSeekbarLayout(history.alternateSeekbarLayout)
                        },
                        content = content,
                    )
                },
                onToggleTimeDisplay = {},
                onChaptersClick = {},
                onSeek = {},
                onSeekEnd = {},
                playbackControlsEnabled = false,
                bottomTransport = {
                    BottomTransportRow(
                        utilities = utilities,
                        modifier = Modifier.onGloballyPositioned {
                            dragState.rowBounds =
                                it.boundsInRoot()
                        },
                        playbackPosition = playbackPosition,
                        slotContent = { slot ->
                            if (orientation.canEdit(slot)) {
                                slotButton(
                                    slot,
                                    draftLayout.slots(slot.area)[slot.index],
                                    false,
                                    slot.index,
                                )
                            } else {
                                Box(
                                    Modifier.bottomControlDropTarget(
                                        orientation = orientation,
                                        onDrop = null,
                                        dropHaptics = true,
                                    ),
                                ) {
                                    PlayerActionButton(
                                        icon = painterResource(R.drawable.ic_lock_open),
                                        label = R.string.controls_lock,
                                        enabled = false,
                                        onClick = {},
                                    )
                                }
                            }
                        },
                        transport = playbackGroup.takeIf {
                            playbackPosition != PlaybackControlsPosition.CENTER
                        },
                        trailingContent = if (playbackPosition == PlaybackControlsPosition.CENTER &&
                            centeredSlots.size < MaximumCenteredBottomSlots
                        ) {
                            {
                                AddControlSlotButton(
                                    label = R.string.add_bottom_control_slot,
                                    scrollToButton = history.batch.resizeCenteredBottom != null,
                                    slotCount = centeredSlots.size,
                                    onClick = {
                                        history.resizeCenteredBottom(centeredSlots.size + 1)
                                    },
                                )
                            }
                        } else {
                            null
                        },
                    )
                },
            )
        }
        if (playbackPosition == PlaybackControlsPosition.CENTER) {
            Box(
                Modifier.matchParentSize(),
                contentAlignment = Alignment.Center,
            ) {
                playbackGroup(revealControls)
            }
        }
        if (!isPortrait) {
            FloatingControlsEditorToolbar(
                modifier = Modifier.matchParentSize().then(revealControls),
                position = toolbarPosition,
                visible = !dragState.isDragging,
                anchors = if (playbackPosition == PlaybackControlsPosition.CENTER) {
                    toolbarAnchors
                } else {
                    toolbarAnchors.copy(centeredPlayback = null)
                },
                onPositionChange = { toolbarPosition = it },
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                canApply = hasUnsavedChanges || allowUnchangedApply,
                onSettings = ::openLayoutSettings,
                onUndo = ::undoEdit,
                onRedo = ::redoEdit,
                onApply = applyEdits,
            )
        }
        if (dragState.isDragging) {
            Box(
                Modifier.matchParentSize(),
                contentAlignment = AbsoluteAlignment.TopLeft,
            ) {
                PlaybackGroupDropPreview(dragState) {
                    BottomControlSlotSurface(
                        isSelected = true,
                        modifier = Modifier.width(BottomTransportWidth).height(BottomPlayPauseSize),
                    ) { PlaybackGroupIcons() }
                }
            }
        }
    }
    val canvas: @Composable (Modifier) -> Unit = { modifier ->
        BoxWithConstraints(
            modifier = modifier.onGloballyPositioned { dragState.editorBounds = it.boundsInRoot() },
            content = content,
        )
    }
    CompositionLocalProvider(
        LocalUseMaterialYouControls provides history.options.useMaterialYouControls,
        LocalAvoidControlsDisplayCutout provides history.options.avoidControlsDisplayCutout,
        LocalIncludeSystemBarInsets provides history.options.showSystemBarsWithControls,
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
                .semantics { paneTitle = editorTitle }
                .drawBehind {
                    drawRect(
                        Color.Black,
                        alpha = (reveal.value * 2f).coerceAtMost(1f),
                    )
                },
        ) {
            // The editor backdrop intercepts taps while the underlying playback controls fade out.
            Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                },
            )
            if (isPortrait) {
                PortraitControlsEditorChrome(
                    windowWidth = maxWidth,
                    windowHeight = maxHeight,
                    revealControls = revealControls,
                    cancelModifier = Modifier.focusRequester(focusRequester),
                    actionsEnabled = !dragState.isDragging,
                    canApply = hasUnsavedChanges || allowUnchangedApply,
                    canUndo = history.canUndo,
                    canRedo = history.canRedo,
                    onCancel = requestExit,
                    onApply = applyEdits,
                    onSettings = ::openLayoutSettings,
                    onUndo = ::undoEdit,
                    onRedo = ::redoEdit,
                ) { modifier ->
                    // The outer controls already reserve the real screen insets.
                    CompositionLocalProvider(
                        LocalPlayerControlsInsetsOverride provides WindowInsets(0),
                    ) {
                        canvas(modifier)
                    }
                }
            } else {
                canvas(Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
internal fun LayoutSettingsSheet(
    options: PlayerLayoutOptions,
    onOptionsChange: (PlayerLayoutOptions) -> Unit,
    onDismiss: () -> Unit,
    followSystemBarSetting: Boolean = false,
) {
    QuickSettingsSheet(
        onDismiss = onDismiss,
        horizontalPadding = 16.dp,
        reserveSystemBarSpace = followSystemBarSetting,
    ) {
        if (followSystemBarSetting) {
            PlayerSystemBarsEffect(showBars = options.showSystemBarsWithControls)
        }
        QuickSettingsSectionTitle(
            text = stringResource(R.string.layout_settings),
            topPadding = 0.dp,
            bottomPadding = 16.dp,
        )
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            PreferenceSwitch(
                title = stringResource(R.string.material_you_controls),
                icon = NextIcons.Appearance,
                isChecked = options.useMaterialYouControls,
                onClick = {
                    onOptionsChange(
                        options.copy(useMaterialYouControls = !options.useMaterialYouControls),
                    )
                },
                isFirstItem = true,
            )
            PreferenceSwitch(
                title = stringResource(R.string.avoid_controls_display_cutout),
                icon = NextIcons.Rotation,
                isChecked = options.avoidControlsDisplayCutout,
                onClick = {
                    onOptionsChange(
                        options.copy(
                            avoidControlsDisplayCutout = !options.avoidControlsDisplayCutout,
                        ),
                    )
                },
            )
            PreferenceSwitch(
                title = stringResource(R.string.show_system_bars_with_controls),
                icon = NextIcons.NavigationBar,
                isChecked = options.showSystemBarsWithControls,
                onClick = {
                    onOptionsChange(
                        options.copy(
                            showSystemBarsWithControls = !options.showSystemBarsWithControls,
                        ),
                    )
                },
                isLastItem = true,
            )
        }
    }
}

@Composable
private fun AddControlSlotButton(
    label: Int,
    scrollToButton: Boolean,
    slotCount: Int,
    onClick: () -> Unit,
) {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(
        slotCount,
        scrollToButton,
    ) {
        if (scrollToButton) {
            withFrameNanos {}
            requester.bringIntoView()
        }
    }
    FilledTonalIconButton(
        modifier = Modifier.size(BottomUtilityButtonWidth).bringIntoViewRequester(requester),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
        onClick = onClick,
    ) {
        Icon(
            NextIcons.Add,
            contentDescription = stringResource(label),
        )
    }
}

@Composable
private fun EditableSeekbar(
    menuOpen: Boolean,
    style: SeekbarStyle,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onStyleSelected: (SeekbarStyle) -> Unit,
    content: @Composable () -> Unit,
) {
    val label = stringResource(R.string.now_playing_seekbar_style)
    val styleLabel = stringResource(style.seekbarStyleLabel)
    Box {
        BottomControlSlotSurface(
            isSelected = menuOpen,
            modifier = Modifier.fillMaxWidth()
                .clickable(
                    role = Role.Button,
                    onClick = onOpenMenu,
                )
                .semantics {
                    contentDescription = label
                    stateDescription = styleLabel
                },
        ) {
            Box(Modifier.clearAndSetSemantics {}) {
                content()
            }
        }
        NextOverflowMenu(
            expanded = menuOpen,
            onDismissRequest = onDismissMenu,
            visibleAnchorGap = 4.dp,
            shape = MaterialTheme.shapes.medium,
        ) {
            SeekbarStyle.entries.forEach { option ->
                NextOverflowMenuItem(
                    label = stringResource(option.seekbarStyleLabel),
                    selected = option == style,
                    onClick = { onStyleSelected(option) },
                )
            }
        }
    }
}

@Composable
private fun EditableTimeButton(
    menuOpen: Boolean,
    alternateLayout: SeekbarLayout,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onLayoutSelected: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box {
        BottomControlSlotSurface(
            isSelected = menuOpen,
            modifier = Modifier.clickable(
                role = Role.Button,
                onClick = onOpenMenu,
            )
                .semantics { selected = menuOpen },
        ) {
            Box(Modifier.padding(PlayerTimeButtonPadding)) {
                content()
            }
        }
        NextOverflowMenu(
            expanded = menuOpen,
            onDismissRequest = onDismissMenu,
            visibleAnchorGap = 4.dp,
            shape = MaterialTheme.shapes.medium,
        ) {
            NextOverflowMenuItem(
                label = stringResource(
                    when (alternateLayout) {
                        SeekbarLayout.TIME_ABOVE -> R.string.player_seekbar_time_above
                        SeekbarLayout.TIME_ON_SIDES -> R.string.player_seekbar_time_on_sides
                    },
                ),
                onClick = onLayoutSelected,
            )
        }
    }
}

@Composable
private fun EditablePlaybackControls(
    modifier: Modifier,
    position: PlaybackControlsPosition,
    menuOpen: Boolean,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onPositionSelected: (PlaybackControlsPosition) -> Unit,
) {
    val groupLabel = stringResource(R.string.playback_controls_group)
    Box(Modifier.width(BottomTransportWidth)) {
        BottomControlSlotSurface(
            isSelected = menuOpen,
            modifier = Modifier.fillMaxWidth()
                .height(BottomPlayPauseSize)
                .then(modifier)
                .clickable(
                    role = Role.Button,
                    onClick = onOpenMenu,
                )
                .semantics {
                    contentDescription = groupLabel
                    selected = menuOpen
                },
        ) {
            PlaybackGroupIcons()
        }
        NextOverflowMenu(
            expanded = menuOpen,
            onDismissRequest = onDismissMenu,
            visibleAnchorGap = 4.dp,
            shape = MaterialTheme.shapes.medium,
        ) {
            PlaybackControlsPosition.entries.forEach { destination ->
                if (destination != position) {
                    val icon = when (destination) {
                        PlaybackControlsPosition.CENTER -> NextIcons.Move
                        PlaybackControlsPosition.START -> NextIcons.ArrowBack
                        PlaybackControlsPosition.END -> NextIcons.ArrowForward
                        PlaybackControlsPosition.BOTTOM -> NextIcons.ArrowDownward
                    }
                    val label = when (destination) {
                        PlaybackControlsPosition.CENTER -> R.string.move_playback_controls_center
                        PlaybackControlsPosition.START -> R.string.move_playback_controls_start
                        PlaybackControlsPosition.END -> R.string.move_playback_controls_end
                        PlaybackControlsPosition.BOTTOM -> R.string.move_playback_controls_bottom
                    }
                    NextOverflowMenuItem(
                        label = stringResource(label),
                        icon = icon,
                        onClick = { onPositionSelected(destination) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlaybackGroupIcons() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(
            BottomTransportSpacing,
            Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for ((icon, width, iconSize) in listOf(
            Triple(
                R.drawable.ic_skip_prev,
                PlaybackSkipButtonSize,
                PlaybackSkipIconSize,
            ),
            Triple(
                R.drawable.ic_play,
                BottomPlayPauseSize,
                BottomPlayPauseSize - PlayPauseIconInset * 2,
            ),
            Triple(
                R.drawable.ic_skip_next,
                PlaybackSkipButtonSize,
                PlaybackSkipIconSize,
            ),
        )) {
            Box(
                Modifier.width(width),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
private fun ControlPalette(
    layout: BottomControlsLayout,
    orientation: BottomControlsOrientation,
    editableSlots: List<BottomControlSlot>,
    isPipSupported: Boolean,
    chaptersAreFixed: Boolean,
    onPick: (BottomControlAction) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth / 76.dp).toInt().coerceIn(
            1,
            6,
        )
        val tileWidth = maxWidth / columns - 1.dp
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            maxItemsInEachRow = columns,
        ) {
            for (action in BottomControlAction.entries) {
                if (action == BottomControlAction.LOCK ||
                    (action == BottomControlAction.PIP && !isPipSupported) ||
                    (action == BottomControlAction.CHAPTERS && chaptersAreFixed)
                ) {
                    continue
                }
                val assignedSlot = layout.slotOf(
                    action,
                )?.takeIf { it in editableSlots }
                BottomControlPaletteItem(
                    action = action,
                    orientation = orientation,
                    assigned = assignedSlot != null,
                    selected = false,
                    modifier = Modifier.width(tileWidth),
                    onClick = { onPick(action) },
                    enableDrag = false,
                )
            }
        }
    }
}
