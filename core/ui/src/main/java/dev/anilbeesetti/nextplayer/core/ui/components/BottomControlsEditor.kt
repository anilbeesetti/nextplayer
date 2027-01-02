package dev.anilbeesetti.nextplayer.core.ui.components

import android.content.ClipData
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.view.View
import androidx.annotation.StringRes
import androidx.compose.foundation.border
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
import androidx.compose.material3.IconButtonColors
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
import androidx.compose.ui.graphics.Color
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

val AboveSeekbarControlSize = 36.dp

@Composable
fun BottomControlSlotButton(
    slot: BottomControlSlot,
    action: BottomControlAction?,
    orientation: BottomControlsOrientation,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDrop: (BottomControlSlot, BottomControlAction) -> Unit,
    size: Dp = 48.dp,
    inset: Dp = 4.dp,
    highlighted: Boolean = false,
    dropHaptics: Boolean = false,
    displayIndex: Int = slot.index,
    sourceSlot: BottomControlSlot = slot,
    previewColors: IconButtonColors? = null,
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
            sourceSlot,
        )
    }
    var isDropHovered by remember(
        slot,
        orientation,
    ) { mutableStateOf(false) }
    BottomControlSlotSurface(
        modifier = Modifier
            .size(size)
            .padding(inset)
            .bottomControlDropTarget(
                orientation = orientation,
                onDrop = onDrop.takeIf { orientation.canEdit(slot) },
                dropHaptics = dropHaptics,
                targetSlot = sourceSlot,
                onHoverChanged = { isDropHovered = it },
            )
            .tvFocusRing(shape = if (highlighted) RoundedCornerShape(8.dp) else CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = dragAction,
            )
            .semantics { selected = isSelected },
        isSelected = isSelected,
        isEmpty = action == null,
        highlighted = highlighted,
        isDropHovered = isDropHovered,
        previewColors = previewColors,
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
    isDropHovered: Boolean = false,
    previewColors: IconButtonColors? = null,
    transparentAtRest: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val outline = if (isSelected) colors.primary else colors.outline
    val shape = if (highlighted) RoundedCornerShape(8.dp) else CircleShape
    val preview = previewColors.takeUnless { isEmpty || isSelected || isDropHovered }
    Surface(
        modifier = modifier
            .then(
                when {
                    isDropHovered -> Modifier.border(
                        width = 2.dp,
                        color = colors.onPrimary,
                        shape = shape,
                    )

                    highlighted -> Modifier.drawWithCache {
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

                    else -> Modifier
                },
            ),
        shape = if (preview == null) shape else CircleShape,
        color = when {
            isDropHovered -> colors.primary
            isSelected && highlighted && !isEmpty -> colors.primaryContainer
            isSelected -> colors.primary
            isEmpty -> colors.surfaceVariant
            preview != null -> preview.containerColor
            transparentAtRest -> Color.Transparent
            highlighted -> colors.surfaceContainerHigh
            else -> colors.secondaryContainer
        },
        contentColor = when {
            isDropHovered -> colors.onPrimary
            isSelected && highlighted && !isEmpty -> colors.onPrimaryContainer
            isSelected -> colors.onPrimary
            isEmpty -> colors.onSurfaceVariant
            preview != null -> preview.contentColor
            highlighted -> colors.onSurface
            else -> colors.onSecondaryContainer
        },
        content = content,
    )
}

@Composable
fun Modifier.bottomControlDropTarget(
    orientation: BottomControlsOrientation,
    onDrop: ((BottomControlSlot, BottomControlAction) -> Unit)?,
    dropHaptics: Boolean = false,
    targetSlot: BottomControlSlot? = null,
    onHoverChanged: (Boolean) -> Unit = {},
): Modifier {
    val latestOnDrop by rememberUpdatedState(onDrop)
    val latestOnHoverChanged by rememberUpdatedState(onHoverChanged)
    val hapticFeedback by rememberUpdatedState(LocalHapticFeedback.current)
    val hapticsEnabled by rememberUpdatedState(dropHaptics)
    val target = remember(orientation) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) {
                val acceptsDrop = latestOnDrop != null
                latestOnHoverChanged(acceptsDrop)
                if (hapticsEnabled) {
                    hapticFeedback.performHapticFeedback(
                        if (acceptsDrop) {
                            HapticFeedbackType.GestureThresholdActivate
                        } else {
                            HapticFeedbackType.Reject
                        },
                    )
                }
            }

            override fun onExited(event: DragAndDropEvent) {
                latestOnHoverChanged(false)
            }

            override fun onEnded(event: DragAndDropEvent) {
                latestOnHoverChanged(false)
            }

            override fun onDrop(event: DragAndDropEvent): Boolean {
                latestOnHoverChanged(false)
                val drag = event.toAndroidDragEvent().localState as? DraggedControl ?: return false
                if (drag.orientation != orientation) return false
                val drop = latestOnDrop ?: return false
                drop(
                    drag.slot,
                    drag.action,
                )
                return true
            }
        }
    }
    return dragAndDropTarget(
        shouldStartDragAndDrop = {
            val drag = it.toAndroidDragEvent().localState as? DraggedControl
            drag != null && drag.orientation == orientation && drag.slot != targetSlot
        },
        target = target,
    )
}

private data class DraggedControl(
    val action: BottomControlAction,
    val orientation: BottomControlsOrientation,
    val slot: BottomControlSlot,
)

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
    slot: BottomControlSlot,
): () -> Unit = rememberLocalDragAction(
    DraggedControl(
        action,
        orientation,
        slot,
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
        BottomControlAction.PLAY_PAUSE -> R.string.play_pause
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
    BottomControlAction.PLAY_PAUSE -> painterResource(R.drawable.ic_play)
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
