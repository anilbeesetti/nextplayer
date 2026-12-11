package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.canEdit
import dev.anilbeesetti.nextplayer.core.model.withPictureInPictureFallback
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlPaletteItem
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlSlotButton
import dev.anilbeesetti.nextplayer.core.ui.components.bottomControlDropTarget
import dev.anilbeesetti.nextplayer.feature.player.state.ChaptersState

@Composable
internal fun PlayerControlsEditor(
    layout: BottomControlsLayout,
    progressState: ProgressStateWithTickInterval,
    chaptersState: ChaptersState,
    showRemainingTime: Boolean,
    showRemainingTimeAtEnd: Boolean,
    isPipSupported: Boolean = true,
    orientation: BottomControlsOrientation = BottomControlsOrientation.LANDSCAPE,
    onEdit: (BottomControlsEdit) -> Unit,
    onDismiss: () -> Unit,
) {
    val isPortrait = orientation == BottomControlsOrientation.PORTRAIT
    val editableSlots = remember(orientation) { ControlSlots.filter(orientation::canEdit) }
    var selectedSlot by remember { mutableStateOf<BottomControlSlot?>(null) }
    var pendingAction by remember { mutableStateOf<BottomControlAction?>(null) }
    var edits by remember { mutableStateOf(emptyList<BottomControlsEdit.Assign>()) }
    var resetDraft by remember { mutableStateOf(false) }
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
    ) {
        val baseLayout = if (resetDraft) defaultLayout else startingLayout
        edits.fold(baseLayout) { draft, edit -> edit.applyTo(draft) }
    }

    val paletteHint = when {
        selectedSlot != null -> R.string.bottom_controls_choose_action
        pendingAction != null -> R.string.bottom_controls_choose_slot
        else -> R.string.landscape_controls_palette_hint
    }

    fun assign(slot: BottomControlSlot, action: BottomControlAction?) {
        val edit = BottomControlsEdit.Assign(
            orientation,
            slot,
            action,
        )
        if (edit.applyTo(draftLayout) != draftLayout) edits = edits + edit
        selectedSlot = null
        pendingAction = null
    }

    fun pickControl(action: BottomControlAction, assignedSlot: BottomControlSlot?) {
        val slot = selectedSlot
        when {
            slot != null -> assign(
                slot,
                action.takeUnless { assignedSlot == slot },
            )

            assignedSlot != null -> assign(
                assignedSlot,
                null,
            )

            else -> {
                val emptySlot = editableSlots.firstOrNull {
                    draftLayout.slots(it.area)[it.index] == null
                }
                if (emptySlot != null) {
                    assign(
                        emptySlot,
                        action,
                    )
                } else {
                    pendingAction = action.takeUnless { it == pendingAction }
                }
            }
        }
    }

    val slotButton: @Composable (BottomControlsArea, Int) -> Unit = { area, index ->
        val slot = BottomControlSlot(
            area,
            index,
        )
        BottomControlSlotButton(
            slot = slot,
            action = draftLayout.slots(area)[index],
            orientation = orientation,
            isSelected = slot == selectedSlot,
            onClick = {
                val action = pendingAction
                if (action == null) {
                    selectedSlot = slot.takeUnless { it == selectedSlot }
                } else {
                    assign(
                        slot,
                        action,
                    )
                }
            },
            onDrop = {
                assign(
                    slot,
                    it,
                )
            },
            size = BottomUtilityButtonWidth,
            inset = 0.dp,
            highlighted = true,
            dropHaptics = true,
        )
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
        val direction = LocalLayoutDirection.current
        val bottomWidth = maxWidth - padding.calculateStartPadding(direction) -
            padding.calculateEndPadding(direction) - BottomControlsHorizontalPadding * 2
        val bottomSlots = BottomActionPlacement.forWidth(bottomWidth).slotsPerSide
        val inlineTitleSlots = if (isPortrait) {
            (inlineTopActionCount(maxWidth) + 1).coerceAtMost(BottomControlsArea.TITLE.slotCount)
        } else {
            BottomControlsArea.TITLE.slotCount
        }
        val title = draftLayout.slots(BottomControlsArea.TITLE)
        val before = draftLayout.slots(BottomControlsArea.BEFORE_PLAYBACK)
        val after = draftLayout.slots(BottomControlsArea.AFTER_PLAYBACK)
        // Keep the real slot indices while previewing the compact portrait controls.
        val titleOrder = if (isPortrait) {
            title.indices.sortedBy {
                title[it] == null
            }
        } else {
            title.indices.toList()
        }
        val beforeOrder = if (isPortrait) {
            before.indices.sortedBy {
                before[it] == null
            }
        } else {
            before.indices.toList()
        }
        val afterOrder = if (isPortrait) {
            after.indices.sortedBy {
                after[it] != null
            }
        } else {
            after.indices.toList()
        }
        val bottomBefore = if (isPortrait) beforeOrder.take(bottomSlots) else beforeOrder
        val bottomAfter = if (isPortrait) afterOrder.takeLast(bottomSlots) else afterOrder
        Column(Modifier.fillMaxSize()) {
            ControlsTopView(
                modifier = revealControls.focusRequester(focusRequester),
                title = stringResource(R.string.media_name),
                titleColor = Color.White.copy(alpha = 0.38f),
                videoDecoderMode = null,
                inlineActionCount = 0,
                onBackClick = onDismiss,
                moreEnabled = false,
                titleSlotContent = {
                    titleOrder.take(inlineTitleSlots).forEach {
                        slotButton(
                            BottomControlsArea.TITLE,
                            it,
                        )
                    }
                },
            )

            if (isPortrait) {
                FlowRow(
                    modifier = revealControls.fillMaxWidth().padding(
                        start = padding.calculateStartPadding(direction) + 16.dp,
                        end = padding.calculateEndPadding(direction) + 16.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (index in beforeOrder.drop(bottomSlots)) {
                        slotButton(
                            BottomControlsArea.BEFORE_PLAYBACK,
                            index,
                        )
                    }
                    for (index in afterOrder.dropLast(bottomSlots)) {
                        slotButton(
                            BottomControlsArea.AFTER_PLAYBACK,
                            index,
                        )
                    }
                    repeat(BottomControlsArea.SHORTCUTS.slotCount) {
                        slotButton(
                            BottomControlsArea.SHORTCUTS,
                            it,
                        )
                    }
                    for (index in titleOrder.drop(inlineTitleSlots)) {
                        slotButton(
                            BottomControlsArea.TITLE,
                            index,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = revealControls
                        .padding(horizontal = if (isPortrait) 16.dp else 32.dp)
                        .widthIn(max = 560.dp)
                        .fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.extraLarge,
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = 16.dp,
                            vertical = 8.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(
                                1f,
                                fill = false,
                            ).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    paletteHint,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                            ControlPalette(
                                layout = draftLayout,
                                orientation = orientation,
                                pendingAction = pendingAction,
                                isPipSupported = isPipSupported,
                                onPick = ::pickControl,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TextButton(
                                enabled = draftLayout != defaultLayout,
                                onClick = {
                                    resetDraft = true
                                    edits = emptyList()
                                    selectedSlot = null
                                    pendingAction = null
                                },
                            ) { Text(stringResource(R.string.reset)) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.cancel))
                            }
                            Button(
                                enabled = draftLayout != startingLayout,
                                onClick = {
                                    onEdit(
                                        BottomControlsEdit.Batch(
                                            edits = edits,
                                            reset = BottomControlsEdit.Reset(orientation).takeIf {
                                                resetDraft
                                            },
                                            pictureInPictureFallbackOrientation =
                                                orientation.takeUnless { isPipSupported },
                                        ),
                                    )
                                    onDismiss()
                                },
                            ) { Text(stringResource(R.string.apply)) }
                        }
                    }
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
                onToggleTimeDisplay = {},
                onChaptersClick = {},
                onPlaybackSpeedClick = {},
                onSeek = {},
                onSeekEnd = {},
                playbackControlsEnabled = false,
                bottomTransport = {
                    BottomTransportRow(
                        beforePlayback = bottomBefore.map(before::get),
                        afterPlayback = bottomAfter.map(after::get),
                        slotContent = { area, index, _ ->
                            val slotIndex = if (area == BottomControlsArea.BEFORE_PLAYBACK) {
                                bottomBefore[index]
                            } else {
                                bottomAfter[index]
                            }
                            if (!orientation.canEdit(
                                    BottomControlSlot(
                                        area,
                                        slotIndex,
                                    ),
                                )
                            ) {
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
                            } else {
                                slotButton(
                                    area,
                                    slotIndex,
                                )
                            }
                        },
                    ) { transportModifier ->
                        ControlsMiddleView(
                            modifier = transportModifier,
                            player = null,
                            buttonSpacing = BottomTransportSpacing,
                            playPauseSize = BottomPlayPauseSize,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun ControlPalette(
    layout: BottomControlsLayout,
    orientation: BottomControlsOrientation,
    pendingAction: BottomControlAction?,
    isPipSupported: Boolean,
    onPick: (BottomControlAction, BottomControlSlot?) -> Unit,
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
                if ((
                        action == BottomControlAction.LOCK &&
                            orientation == BottomControlsOrientation.LANDSCAPE
                        ) ||
                    (action == BottomControlAction.PIP && !isPipSupported)
                ) {
                    continue
                }
                val assignedSlot = layout.slotOf(
                    action,
                )?.takeIf(orientation::canEdit)
                BottomControlPaletteItem(
                    action = action,
                    orientation = orientation,
                    assigned = assignedSlot != null,
                    selected = pendingAction == action,
                    modifier = Modifier.width(tileWidth),
                    onClick = {
                        onPick(
                            action,
                            assignedSlot,
                        )
                    },
                )
            }
        }
    }
}

private val ControlSlots = BottomControlsArea.entries.flatMap { area ->
    List(area.slotCount) { index ->
        BottomControlSlot(
            area,
            index,
        )
    }
}
