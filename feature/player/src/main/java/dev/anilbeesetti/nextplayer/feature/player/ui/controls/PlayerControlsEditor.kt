package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.MaximumShortcutSlots
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.model.canEdit
import dev.anilbeesetti.nextplayer.core.model.withPictureInPictureFallback
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlPaletteItem
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlSlotButton
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlSlotSurface
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenu
import dev.anilbeesetti.nextplayer.core.ui.components.NextOverflowMenuItem
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlDropTarget
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlPainter
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.labelRes
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayPauseIconInset
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlaybackSkipButtonSize
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlaybackSkipIconSize
import dev.anilbeesetti.nextplayer.feature.player.state.ChaptersState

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
    onEdit: (BottomControlsEdit) -> Unit,
    onDismiss: () -> Unit,
) {
    val isPortrait = orientation == BottomControlsOrientation.PORTRAIT
    var playbackMenuOpen by remember { mutableStateOf(false) }
    var movePlaybackControls by remember {
        mutableStateOf<BottomControlsEdit.MovePlaybackControls?>(null)
    }
    var alignCenteredUtilities by remember {
        mutableStateOf<BottomControlsEdit.AlignCenteredUtilities?>(null)
    }
    var menuSlot by remember { mutableStateOf<BottomControlSlot?>(null) }
    var pickerSlot by remember { mutableStateOf<BottomControlSlot?>(null) }
    var moveSource by remember {
        mutableStateOf<Pair<BottomControlSlot, BottomControlAction>?>(null)
    }
    var edits by remember { mutableStateOf(emptyList<BottomControlsEdit.Assign>()) }
    var resizeShortcuts by remember { mutableStateOf<BottomControlsEdit.ResizeShortcuts?>(null) }
    var resetDraft by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    val defaultLayout = remember(isPipSupported) {
        BottomControlsLayout.Default.withPictureInPictureFallback(isPipSupported)
    }
    val startingLayout = remember(
        layout,
        isPipSupported,
    ) {
        layout.withPictureInPictureFallback(isPipSupported)
    }
    val draftLayout = remember(
        startingLayout,
        defaultLayout,
        edits,
        resetDraft,
        movePlaybackControls,
        resizeShortcuts,
        alignCenteredUtilities,
    ) {
        val baseLayout = if (resetDraft) defaultLayout else startingLayout
        val updated = edits.fold(baseLayout) { draft, edit -> edit.applyTo(draft) }
        val moved = movePlaybackControls?.applyTo(updated) ?: updated
        val resized = resizeShortcuts?.applyTo(moved) ?: moved
        alignCenteredUtilities?.applyTo(resized) ?: resized
    }
    val hasChapters = chaptersState.chapters.isNotEmpty()
    val draftActions = remember(
        draftLayout,
        isPipSupported,
        hasChapters,
        isTv,
    ) {
        PlayerBottomControlActions(
            layout = draftLayout,
            isPipSupported = isPipSupported,
            hasChapters = hasChapters,
            isTv = isTv,
        )
    }
    val playbackPosition = draftLayout.playbackControlsPosition

    val haptics = LocalHapticFeedback.current
    val dragState = remember(haptics) { PlaybackGroupDragState(haptics) }
    val direction = LocalLayoutDirection.current
    fun movePlaybackGroup(position: PlaybackControlsPosition) {
        playbackMenuOpen = false
        moveSource = null
        movePlaybackControls = BottomControlsEdit.MovePlaybackControls(
            orientation,
            position,
        )
    }

    val hasUnsavedChanges = draftLayout != startingLayout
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
        if (edit.applyTo(draftLayout) != draftLayout) edits = edits + edit
        menuSlot = null
        pickerSlot = null
        moveSource = null
    }

    val slotButton: @Composable (BottomControlSlot, BottomControlAction?, Boolean, Int) -> Unit = {
            slot,
            action,
            automatic,
            displayIndex,
        ->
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
                size = BottomUtilityButtonWidth,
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
                    .onGloballyPositioned { dragState.groupBounds = it.boundsInRoot() }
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
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
            .onGloballyPositioned { dragState.editorBounds = it.boundsInRoot() }
            .semantics { paneTitle = editorTitle }
            .drawBehind {
                drawRect(
                    Color.Black,
                    alpha = (reveal.value * 2f).coerceAtMost(1f),
                )
            },
    ) {
        // Blank space in the editor must intercept taps while the playback controls fade out.
        Box(
            Modifier.matchParentSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
        )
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
        val utilities = placeBottomUtilities(
            width = bottomWidth,
            playbackPosition = playbackPosition,
            alignCenteredUtilitiesToEnd = draftLayout.alignCenteredUtilitiesToEnd,
            before = slots(BottomControlsArea.BEFORE_PLAYBACK),
            after = slots(BottomControlsArea.AFTER_PLAYBACK),
            bottomCenter = slots(BottomControlsArea.BOTTOM_CENTER),
            isAssigned = { draftLayout.slots(it.area)[it.index] != null },
        )
        val topSlots = slots(BottomControlsArea.TITLE).take(inlineTitleSlots)
        val shortcuts = draftActions.shortcutEditorSlots(
            draftActions.utilityPlacement(bottomWidth).overflow,
        )
        val automaticShortcuts = shortcuts.filter { it.isAutomatic }.associate {
            it.slot to
                it.action
        }
        val editableSlots = (
            topSlots + utilities.before + utilities.after +
                shortcuts.map { it.slot }
            )
            .filter(orientation::canEdit)

        pickerSlot?.let { slot ->
            Dialog(onDismissRequest = { pickerSlot = null }) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.extraLarge,
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.bottom_controls_choose_action),
                            style = MaterialTheme.typography.titleLarge,
                        )
                        ControlPalette(
                            layout = draftLayout,
                            orientation = orientation,
                            editableSlots = editableSlots,
                            isPipSupported = isPipSupported,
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

        Column(Modifier.fillMaxSize()) {
            ControlsTopView(
                modifier = revealControls.focusRequester(focusRequester),
                title = stringResource(R.string.media_name),
                titleColor = Color.White.copy(alpha = 0.38f),
                videoDecoderMode = null,
                inlineActionCount = 0,
                onBackClick = requestExit,
                moreEnabled = false,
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

            val canAddShortcut = shortcuts.size < MaximumShortcutSlots
            val addShortcutRequester = remember { BringIntoViewRequester() }
            LaunchedEffect(
                resizeShortcuts,
                canAddShortcut,
            ) {
                if (resizeShortcuts != null && canAddShortcut) {
                    withFrameNanos {}
                    addShortcutRequester.bringIntoView()
                }
            }
            PlayerShortcutRowLayout(
                shortcutAlignment,
                revealControls,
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
                if (canAddShortcut) {
                    FilledTonalIconButton(
                        modifier = Modifier.size(
                            BottomUtilityButtonWidth,
                        ).bringIntoViewRequester(addShortcutRequester),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        ),
                        onClick = {
                            resizeShortcuts = BottomControlsEdit.ResizeShortcuts(
                                orientation,
                                shortcuts.size + 1,
                            )
                        },
                    ) {
                        Icon(
                            NextIcons.Add,
                            contentDescription = stringResource(R.string.add_shortcut_slot),
                        )
                    }
                }
            }

            val editorActions: @Composable () -> Unit = {
                Column(
                    modifier = Modifier.width(IntrinsicSize.Max),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = draftLayout != defaultLayout,
                        onClick = {
                            resetDraft = true
                            edits = emptyList()
                            moveSource = null
                            movePlaybackControls = null
                            resizeShortcuts = null
                            alignCenteredUtilities = null
                        },
                    ) {
                        Icon(
                            NextIcons.Reset,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize),
                        )
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.reset))
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = hasUnsavedChanges,
                        onClick = {
                            onEdit(
                                BottomControlsEdit.Batch(
                                    edits = edits,
                                    reset = BottomControlsEdit.Reset(orientation).takeIf {
                                        resetDraft
                                    },
                                    pictureInPictureFallbackOrientation = orientation.takeUnless {
                                        isPipSupported
                                    },
                                    movePlaybackControls = movePlaybackControls,
                                    resizeShortcuts = resizeShortcuts,
                                    alignCenteredUtilities = alignCenteredUtilities,
                                ),
                            )
                            onDismiss()
                        },
                    ) {
                        Icon(
                            NextIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize),
                        )
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.apply))
                    }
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
                val actionsAlignment =
                    if (!transportAtBottom && bottomWidth < BottomTransportWidth + 256.dp) {
                        Alignment.BottomEnd
                    } else {
                        Alignment.CenterEnd
                    }
                Box(Modifier.align(actionsAlignment)) { editorActions() }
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
                modifier = revealControls.fillMaxWidth(),
                player = null,
                progressState = progressState,
                chaptersState = chaptersState,
                controlsAlignment = Alignment.CenterHorizontally,
                utilityButton = {},
                isPipSupported = false,
                showRemainingTime = showRemainingTime,
                showRemainingTimeAtEnd = showRemainingTimeAtEnd,
                seekbarLayout = seekbarLayout,
                onToggleTimeDisplay = {},
                onChaptersClick = {},
                onPlaybackSpeedClick = {},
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
                        utilityGroup = { modifier, content ->
                            EditableCenteredUtilityGroup(
                                modifier = modifier,
                                alignToEnd = draftLayout.alignCenteredUtilitiesToEnd,
                                onAlign = { alignToEnd ->
                                    moveSource = null
                                    alignCenteredUtilities =
                                        BottomControlsEdit.AlignCenteredUtilities(
                                            orientation,
                                            alignToEnd,
                                        )
                                },
                                content = content,
                            )
                        },
                        transport = playbackGroup.takeIf {
                            playbackPosition != PlaybackControlsPosition.CENTER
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
}

@Composable
private fun EditableCenteredUtilityGroup(
    modifier: Modifier,
    alignToEnd: Boolean,
    onAlign: (Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val label = stringResource(R.string.bottom_controls_utility_group)
    Box(modifier) {
        BottomControlSlotSurface(
            isSelected = menuOpen,
            modifier = Modifier.height(BottomPlayPauseSize)
                .clickable(
                    role = Role.Button,
                    onClick = { menuOpen = true },
                )
                .semantics {
                    contentDescription = label
                    selected = menuOpen
                },
        ) {
            Box(contentAlignment = Alignment.Center) { content() }
        }
        NextOverflowMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            visibleAnchorGap = 4.dp,
            shape = MaterialTheme.shapes.medium,
        ) {
            NextOverflowMenuItem(
                label = stringResource(
                    if (alignToEnd) {
                        R.string.align_controls_to_start
                    } else {
                        R.string.align_controls_to_end
                    },
                ),
                icon = if (alignToEnd) NextIcons.ArrowBack else NextIcons.ArrowForward,
                onClick = {
                    menuOpen = false
                    onAlign(!alignToEnd)
                },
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
                    (action == BottomControlAction.PIP && !isPipSupported)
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
