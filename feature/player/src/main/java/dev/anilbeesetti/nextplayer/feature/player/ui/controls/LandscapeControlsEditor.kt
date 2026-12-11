package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.media3.common.util.Util.getStringForTime
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.canEdit
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlSlotButton
import dev.anilbeesetti.nextplayer.core.ui.components.LandscapeControlPaletteItem
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.toggleSystemBars

@Composable
internal fun LandscapeControlsEditor(
    title: String,
    layout: BottomControlsLayout,
    progressState: ProgressStateWithTickInterval,
    showSystemBars: Boolean,
    onEdit: (BottomControlsEdit) -> Unit,
    onDismiss: () -> Unit,
) {
    val orientation = BottomControlsOrientation.LANDSCAPE
    var selectedSlot by remember { mutableStateOf<BottomControlSlot?>(null) }
    var pendingAction by remember { mutableStateOf<BottomControlAction?>(null) }
    var edits by remember { mutableStateOf(emptyList<BottomControlsEdit.Assign>()) }
    val draftLayout = remember(
        layout,
        edits,
    ) {
        edits.fold(layout) { draft, edit -> edit.applyTo(draft) }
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
                val emptySlot = LandscapeEditableSlots.firstOrNull {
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
            size = 40.dp,
            inset = 0.dp,
            highlighted = true,
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(
            window,
            showSystemBars,
        ) {
            if (window != null) {
                WindowCompat.getInsetsController(
                    window,
                    window.decorView,
                ).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
                window.toggleSystemBars(showSystemBars)
            }
        }
        Column(
            modifier = Modifier.fillMaxSize().background(Color.Black),
        ) {
            ControlsTopView(
                title = title,
                videoDecoderMode = null,
                inlineActionCount = 0,
                onBackClick = onDismiss,
                moreEnabled = false,
                titleSlotContent = {
                    repeat(BottomControlsArea.TITLE.slotCount) {
                        slotButton(
                            BottomControlsArea.TITLE,
                            it,
                        )
                    }
                },
            )

            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.padding(
                        horizontal = 32.dp,
                    ).widthIn(max = 560.dp).fillMaxWidth(),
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
                                pendingAction = pendingAction,
                                onPick = ::pickControl,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(
                                8.dp,
                                Alignment.CenterHorizontally,
                            ),
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(stringResource(R.string.cancel))
                            }
                            Button(
                                enabled = draftLayout != layout,
                                onClick = {
                                    onEdit(BottomControlsEdit.Batch(edits))
                                    onDismiss()
                                },
                            ) { Text(stringResource(R.string.apply)) }
                        }
                    }
                }
            }

            val insets = bottomControlsInsets.asPaddingValues()
            Column(
                modifier = Modifier.fillMaxWidth()
                    .padding(insets.copy(top = 0.dp))
                    .padding(
                        start = BottomControlsHorizontalPadding,
                        end = BottomControlsHorizontalPadding,
                        bottom = if (insets.calculateBottomPadding() == 0.dp) 16.dp else 0.dp,
                    ),
            ) {
                PlaybackProgressPreview(progressState)
                Box(Modifier.fillMaxWidth().height(BottomPlayPauseSize)) {
                    Row(
                        modifier = Modifier.align(Alignment.CenterStart),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FixedControlIcon(
                            icon = R.drawable.ic_lock_open,
                            label = R.string.controls_lock,
                            modifier = Modifier.size(40.dp).padding(8.dp),
                        )
                        slotButton(
                            BottomControlsArea.BEFORE_PLAYBACK,
                            1,
                        )
                    }
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(BottomTransportSpacing),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FixedControlIcon(
                            icon = R.drawable.ic_skip_prev,
                            label = R.string.player_controls_previous,
                            modifier = Modifier.size(48.dp).padding(10.dp),
                        )
                        FixedControlIcon(
                            icon = R.drawable.ic_play,
                            label = R.string.play_pause,
                            modifier = Modifier.size(BottomPlayPauseSize).padding(8.dp),
                        )
                        FixedControlIcon(
                            icon = R.drawable.ic_skip_next,
                            label = R.string.player_controls_next,
                            modifier = Modifier.size(48.dp).padding(10.dp),
                        )
                    }
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(BottomControlsArea.AFTER_PLAYBACK.slotCount) {
                            slotButton(
                                BottomControlsArea.AFTER_PLAYBACK,
                                it,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlPalette(
    layout: BottomControlsLayout,
    pendingAction: BottomControlAction?,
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
                if (action == BottomControlAction.LOCK) continue
                val assignedSlot = layout.slotOf(
                    action,
                )?.takeIf(BottomControlsOrientation.LANDSCAPE::canEdit)
                LandscapeControlPaletteItem(
                    action = action,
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

private val LandscapeEditableSlots = BottomControlsArea.entries.flatMap { area ->
    List(area.slotCount) { index ->
        BottomControlSlot(
            area,
            index,
        )
    }
}.filter(BottomControlsOrientation.LANDSCAPE::canEdit)

@Composable
private fun PlaybackProgressPreview(progressState: ProgressStateWithTickInterval) {
    val position = progressState.currentPositionMs
    val duration = progressState.durationMs
    val tint = Color.White.copy(alpha = 0.38f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            getStringForTime(position),
            color = tint,
            style = MaterialTheme.typography.labelMedium,
        )
        LinearProgressIndicator(
            progress = {
                if (duration >
                    0
                ) {
                    (position.toFloat() / duration).coerceIn(
                        0f,
                        1f,
                    )
                } else {
                    0f
                }
            },
            modifier = Modifier.weight(1f),
            color = tint,
            trackColor = tint.copy(alpha = 0.28f),
        )
        Text(
            getStringForTime(duration),
            color = tint,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
private fun FixedControlIcon(icon: Int, label: Int, modifier: Modifier) {
    Icon(
        painter = painterResource(icon),
        contentDescription = stringResource(label),
        modifier = modifier.semantics {
            role = Role.Button
            disabled()
        },
        tint = Color.White.copy(alpha = 0.38f),
    )
}
