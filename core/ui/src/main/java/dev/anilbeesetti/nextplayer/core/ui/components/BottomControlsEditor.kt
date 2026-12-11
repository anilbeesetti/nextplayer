package dev.anilbeesetti.nextplayer.core.ui.components

import android.content.ClipData
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.view.View
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlSlot
import dev.anilbeesetti.nextplayer.core.model.BottomControlsArea
import dev.anilbeesetti.nextplayer.core.model.BottomControlsEdit
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.model.bottomControls
import dev.anilbeesetti.nextplayer.core.model.canEdit
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
fun currentBottomControlsOrientation(): BottomControlsOrientation =
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        BottomControlsOrientation.LANDSCAPE
    } else {
        BottomControlsOrientation.PORTRAIT
    }

@Composable
fun BottomControlsEditorDialog(
    preferences: PlayerPreferences,
    onEdit: (BottomControlsEdit) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.92f),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.customize_bottom_controls),
                    modifier = Modifier.padding(
                        start = 16.dp,
                        top = 20.dp,
                        end = 16.dp,
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                )
                BottomControlsEditor(
                    preferences = preferences,
                    onEdit = onEdit,
                    onDone = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun BottomControlsEditor(
    preferences: PlayerPreferences,
    onEdit: (BottomControlsEdit) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialOrientation = currentBottomControlsOrientation()
    var orientation by rememberSaveable { mutableStateOf(initialOrientation) }
    var selectedArea by rememberSaveable(orientation) {
        mutableStateOf<BottomControlsArea?>(null)
    }
    var selectedIndex by rememberSaveable(orientation) { mutableIntStateOf(0) }
    val selectedSlot = selectedArea?.let {
        BottomControlSlot(
            it,
            selectedIndex,
        )
    }
    val layout = preferences.bottomControls(orientation)
    val chaptersAreFixed = preferences.effectiveSeekbarLayout == SeekbarLayout.TIME_ABOVE

    fun assign(slot: BottomControlSlot, action: BottomControlAction?) {
        onEdit(
            BottomControlsEdit.Assign(
                orientation,
                slot,
                action,
            ),
        )
        selectedArea = null
    }

    fun select(slot: BottomControlSlot) {
        selectedArea = slot.area
        selectedIndex = slot.index
    }

    val slotContent: @Composable (BottomControlsArea, Int) -> Unit = { area, index ->
        val slot = BottomControlSlot(
            area,
            index,
        )
        if (orientation.canEdit(slot)) {
            val aboveSeekbar = area == BottomControlsArea.ABOVE_SEEKBAR
            BottomControlSlotButton(
                slot = slot,
                action = layout.slots(area)[index].takeUnless {
                    chaptersAreFixed && it == BottomControlAction.CHAPTERS
                },
                orientation = orientation,
                isSelected = selectedSlot == slot,
                onClick = { select(slot) },
                onDrop = {
                    assign(
                        slot,
                        it,
                    )
                },
                size = if (aboveSeekbar) AboveSeekbarControlSize else 48.dp,
                inset = if (aboveSeekbar) 0.dp else 4.dp,
            )
        } else {
            Icon(
                painter = bottomControlPainter(BottomControlAction.LOCK),
                contentDescription = stringResource(R.string.controls_lock),
                modifier = Modifier.size(40.dp).padding(8.dp),
            )
        }
    }

    val preview: @Composable () -> Unit = {
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val topAreas = if (orientation == BottomControlsOrientation.LANDSCAPE) {
                    listOf(BottomControlsArea.TITLE)
                } else {
                    listOf(
                        BottomControlsArea.TITLE,
                        BottomControlsArea.SHORTCUTS,
                    )
                }
                val previewAreas = if (chaptersAreFixed) {
                    topAreas + BottomControlsArea.ABOVE_SEEKBAR
                } else {
                    topAreas
                }
                for (area in previewAreas) {
                    Text(
                        text = stringResource(area.labelRes),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(layout.slots(area).size) { index ->
                            slotContent(
                                area,
                                index,
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.bottom_controls_playback_row),
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(BottomControlsArea.BEFORE_PLAYBACK.slotCount) {
                        slotContent(
                            BottomControlsArea.BEFORE_PLAYBACK,
                            it,
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_play),
                        contentDescription = stringResource(R.string.play_pause),
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    repeat(BottomControlsArea.AFTER_PLAYBACK.slotCount) {
                        slotContent(
                            BottomControlsArea.AFTER_PLAYBACK,
                            it,
                        )
                    }
                }
                if (layout.playbackControlsPosition == PlaybackControlsPosition.CENTER) {
                    Text(
                        text = stringResource(R.string.bottom_controls_bottom_center),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(BottomControlsArea.BOTTOM_CENTER.slotCount) {
                            slotContent(
                                BottomControlsArea.BOTTOM_CENTER,
                                it,
                            )
                        }
                    }
                }
            }
        }
    }
    val palette: @Composable () -> Unit = {
        Text(
            text = stringResource(
                if (selectedSlot == null) {
                    R.string.bottom_controls_edit_hint
                } else {
                    R.string.bottom_controls_choose_action
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BottomControlsPalette(
            orientation = orientation,
            chaptersAreFixed = chaptersAreFixed,
            onClick = { action ->
                val slot = selectedSlot
                if (slot != null) {
                    assign(
                        slot,
                        action,
                    )
                } else {
                    layout.slotOf(action)?.takeIf(orientation::canEdit)?.let(::select)
                }
            },
        )
    }

    Column(
        modifier = modifier.fillMaxSize().padding(
            horizontal = 16.dp,
            vertical = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            BottomControlsOrientation.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == orientation,
                    onClick = { orientation = option },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = BottomControlsOrientation.entries.size,
                    ),
                ) {
                    Text(
                        stringResource(
                            if (option == BottomControlsOrientation.PORTRAIT) {
                                R.string.portrait
                            } else {
                                R.string.landscape
                            },
                        ),
                    )
                }
            }
        }
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            if (maxWidth >= 560.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    ) {
                        preview()
                    }
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        palette()
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    preview()
                    palette()
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = {
                onEdit(BottomControlsEdit.Reset(orientation))
                selectedArea = null
            }) {
                Text(stringResource(R.string.reset))
            }
            if (selectedSlot != null &&
                layout.slots(selectedSlot.area)[selectedSlot.index] != null
            ) {
                TextButton(onClick = {
                    assign(
                        selectedSlot,
                        null,
                    )
                }) {
                    Text(stringResource(R.string.remove))
                }
            }
            Button(onClick = onDone) { Text(stringResource(R.string.done)) }
        }
    }
}

val AboveSeekbarControlSize = 36.dp

@Composable
fun BottomControlSlotButton(
    slot: BottomControlSlot,
    action: BottomControlAction?,
    orientation: BottomControlsOrientation,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDrop: (BottomControlAction) -> Unit,
    size: Dp = 48.dp,
    inset: Dp = 4.dp,
    highlighted: Boolean = false,
    dropHaptics: Boolean = false,
    displayIndex: Int = slot.index,
) {
    val description = stringResource(
        R.string.bottom_controls_slot,
        stringResource(slot.area.labelRes),
        displayIndex + 1,
        stringResource(action?.labelRes ?: R.string.bottom_controls_empty_slot),
    )
    val dragAction = action?.let {
        rememberControlDragAction(
            it,
            orientation,
        )
    }
    BottomControlSlotSurface(
        modifier = Modifier
            .size(size)
            .padding(inset)
            .bottomControlDropTarget(
                orientation = orientation,
                onDrop = onDrop.takeIf { orientation.canEdit(slot) },
                dropHaptics = dropHaptics,
            )
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = dragAction,
            )
            .semantics { selected = isSelected },
        isSelected = isSelected,
        isEmpty = action == null,
        highlighted = highlighted,
    ) {
        Box(contentAlignment = Alignment.Center) {
            BottomControlGlyph(
                action = action,
                contentDescription = description,
                iconSize = 20.dp,
            )
        }
    }
}

@Composable
fun BottomControlSlotSurface(
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    isEmpty: Boolean = false,
    highlighted: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val outline = if (isSelected) colors.primary else colors.outline
    Surface(
        modifier = modifier
            .then(
                if (highlighted) {
                    Modifier.drawWithCache {
                        val stroke = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(
                                floatArrayOf(
                                    3.dp.toPx(),
                                    3.dp.toPx(),
                                ),
                            ),
                        )
                        val halfStroke = stroke.width / 2
                        onDrawWithContent {
                            drawContent()
                            drawRoundRect(
                                color = outline,
                                topLeft = Offset(
                                    halfStroke,
                                    halfStroke,
                                ),
                                size = Size(
                                    this.size.width - stroke.width,
                                    this.size.height - stroke.width,
                                ),
                                cornerRadius = CornerRadius(8.dp.toPx() - halfStroke),
                                style = stroke,
                            )
                        }
                    }
                } else {
                    Modifier
                },
            ),
        shape = if (highlighted) {
            RoundedCornerShape(8.dp)
        } else {
            CircleShape
        },
        color = when {
            isSelected && highlighted && !isEmpty -> colors.primaryContainer
            isSelected -> colors.primary
            isEmpty -> colors.surfaceVariant
            highlighted -> colors.surfaceContainerHigh
            else -> colors.secondaryContainer
        },
        contentColor = when {
            isSelected && highlighted && !isEmpty -> colors.onPrimaryContainer
            isSelected -> colors.onPrimary
            isEmpty -> colors.onSurfaceVariant
            highlighted -> colors.onSurface
            else -> colors.onSecondaryContainer
        },
        content = content,
    )
}

@Composable
fun BottomControlPaletteItem(
    action: BottomControlAction,
    orientation: BottomControlsOrientation,
    assigned: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enableDrag: Boolean = true,
) {
    val dragAction = if (enableDrag) {
        rememberControlDragAction(
            action,
            orientation,
        )
    } else {
        null
    }
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = dragAction,
            )
            .semantics { this.selected = assigned || selected }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = if (selected) colors.primary else colors.surfaceContainerHighest,
                contentColor = if (selected) colors.onPrimary else colors.onSurface,
                border = if (assigned) {
                    BorderStroke(
                        1.dp,
                        colors.primary,
                    )
                } else {
                    null
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BottomControlGlyph(
                        action = action,
                        iconSize = 22.dp,
                    )
                }
            }
            if (assigned) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).size(16.dp),
                    shape = CircleShape,
                    color = colors.primary,
                    contentColor = colors.onPrimary,
                ) {
                    Icon(
                        NextIcons.Check,
                        contentDescription = null,
                        modifier = Modifier.padding(2.dp),
                    )
                }
            }
        }
        Text(
            text = stringResource(action.labelRes),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun Modifier.bottomControlDropTarget(
    orientation: BottomControlsOrientation,
    onDrop: ((BottomControlAction) -> Unit)?,
    dropHaptics: Boolean = false,
): Modifier {
    val latestOnDrop by rememberUpdatedState(onDrop)
    val hapticFeedback by rememberUpdatedState(LocalHapticFeedback.current)
    val hapticsEnabled by rememberUpdatedState(dropHaptics)
    val target = remember(orientation) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                if (hapticsEnabled) {
                    hapticFeedback.performHapticFeedback(
                        if (latestOnDrop != null) {
                            HapticFeedbackType.GestureThresholdActivate
                        } else {
                            HapticFeedbackType.Reject
                        },
                    )
                }
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                val drag = event.toAndroidDragEvent().localState as? DraggedControl ?: return false
                if (drag.orientation != orientation) return false
                val drop = latestOnDrop ?: return false
                drop(drag.action)
                return true
            }
        }
    }
    return dragAndDropTarget(
        shouldStartDragAndDrop = {
            (it.toAndroidDragEvent().localState as? DraggedControl)?.orientation == orientation
        },
        target = target,
    )
}

private data class DraggedControl(
    val action: BottomControlAction,
    val orientation: BottomControlsOrientation,
)

@Composable
fun BottomControlsPalette(
    orientation: BottomControlsOrientation,
    onClick: (BottomControlAction) -> Unit,
    modifier: Modifier = Modifier,
    chaptersAreFixed: Boolean = false,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (action in BottomControlAction.entries) {
            if (action == BottomControlAction.LOCK ||
                (chaptersAreFixed && action == BottomControlAction.CHAPTERS)
            ) {
                continue
            }
            ControlPickerChip(
                action = action,
                orientation = orientation,
                onClick = { onClick(action) },
            )
        }
    }
}

@Composable
private fun ControlPickerChip(
    action: BottomControlAction,
    orientation: BottomControlsOrientation,
    onClick: () -> Unit,
) {
    val dragAction = rememberControlDragAction(
        action,
        orientation,
    )
    Surface(
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.combinedClickable(
            role = Role.Button,
            onClick = onClick,
            onLongClick = dragAction,
        ),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 40.dp).padding(
                horizontal = 10.dp,
                vertical = 6.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BottomControlGlyph(
                action = action,
                iconSize = 18.dp,
            )
            Text(
                text = stringResource(action.labelRes),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun BottomControlGlyph(
    action: BottomControlAction?,
    iconSize: Dp,
    contentDescription: String? = null,
) {
    val label = when (action) {
        BottomControlAction.DECODER -> stringResource(R.string.decoder_mode_hardware)

        BottomControlAction.SPEED -> stringResource(
            R.string.playback_speed_button_label,
            1,
        )

        else -> null
    }
    if (label != null) {
        Text(
            text = label,
            modifier = Modifier.semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
            },
            style = MaterialTheme.typography.labelLarge,
            fontSize = if (action == BottomControlAction.SPEED) 16.sp else 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    } else {
        Icon(
            painter = if (action ==
                null
            ) {
                painterResource(R.drawable.ic_add)
            } else {
                bottomControlPainter(action)
            },
            contentDescription = contentDescription,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun rememberControlDragAction(
    action: BottomControlAction,
    orientation: BottomControlsOrientation,
): () -> Unit = rememberLocalDragAction(
    DraggedControl(
        action,
        orientation,
    ),
)

@Composable
private fun rememberLocalDragAction(localState: Any): () -> Unit {
    val view = LocalView.current
    val shadowSize = with(LocalDensity.current) { 40.dp.roundToPx() }
    val shadowColor = MaterialTheme.colorScheme.primary.toArgb()
    return remember(
        view,
        localState,
        shadowSize,
        shadowColor,
    ) {
        {
            view.startDragAndDrop(
                ClipData.newPlainText(
                    "",
                    "",
                ),
                ControlDragShadow(
                    shadowSize,
                    shadowColor,
                ),
                localState,
                0,
            )
        }
    }
}

private class ControlDragShadow(private val size: Int, color: Int) : View.DragShadowBuilder() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    override fun onProvideShadowMetrics(shadowSize: Point, shadowTouchPoint: Point) {
        shadowSize.set(
            size,
            size,
        )
        shadowTouchPoint.set(
            size / 2,
            size / 2,
        )
    }

    override fun onDrawShadow(canvas: Canvas) {
        val radius = size / 2f
        canvas.drawCircle(
            radius,
            radius,
            radius,
            paint,
        )
    }
}

@get:StringRes
val BottomControlAction.labelRes: Int
    get() = when (this) {
        BottomControlAction.DECODER -> R.string.select_decoders
        BottomControlAction.AUDIO -> R.string.audio_track
        BottomControlAction.SUBTITLE -> R.string.subtitle_track
        BottomControlAction.CHAPTERS -> R.string.chapters
        BottomControlAction.SPEED -> R.string.playback_speed
        BottomControlAction.ROTATION -> R.string.screen_rotation
        BottomControlAction.BACKGROUND_PLAY -> R.string.background_play
        BottomControlAction.REPEAT -> R.string.loop_mode
        BottomControlAction.SHUFFLE -> R.string.bottom_controls_shuffle
        BottomControlAction.LOCK -> R.string.controls_lock
        BottomControlAction.PIP -> R.string.player_pip
        BottomControlAction.ZOOM -> R.string.video_zoom
        BottomControlAction.QUEUE -> R.string.now_playing
    }

@Composable
fun bottomControlPainter(action: BottomControlAction): Painter = when (action) {
    BottomControlAction.DECODER -> rememberVectorPainter(NextIcons.Decoder)
    BottomControlAction.AUDIO -> painterResource(R.drawable.ic_audio_track)
    BottomControlAction.SUBTITLE -> painterResource(R.drawable.ic_subtitle_track)
    BottomControlAction.CHAPTERS -> rememberVectorPainter(Icons.AutoMirrored.Rounded.List)
    BottomControlAction.SPEED -> painterResource(R.drawable.ic_speed)
    BottomControlAction.ROTATION -> painterResource(R.drawable.ic_screen_rotation)
    BottomControlAction.BACKGROUND_PLAY -> painterResource(R.drawable.ic_headset)
    BottomControlAction.REPEAT -> painterResource(R.drawable.ic_loop_all)
    BottomControlAction.SHUFFLE -> rememberVectorPainter(NextIcons.Shuffle)
    BottomControlAction.LOCK -> painterResource(R.drawable.ic_lock_open)
    BottomControlAction.PIP -> painterResource(R.drawable.ic_pip)
    BottomControlAction.ZOOM -> painterResource(R.drawable.ic_fit_screen)
    BottomControlAction.QUEUE -> painterResource(R.drawable.ic_playlist)
}

@get:StringRes
private val BottomControlsArea.labelRes: Int
    get() = when (this) {
        BottomControlsArea.TITLE -> R.string.bottom_controls_title_actions
        BottomControlsArea.SHORTCUTS -> R.string.bottom_controls_shortcuts
        BottomControlsArea.BEFORE_PLAYBACK -> R.string.bottom_controls_before_playback
        BottomControlsArea.AFTER_PLAYBACK -> R.string.bottom_controls_after_playback
        BottomControlsArea.BOTTOM_CENTER -> R.string.bottom_controls_bottom_center
        BottomControlsArea.ABOVE_SEEKBAR -> R.string.bottom_controls_above_seekbar
    }
