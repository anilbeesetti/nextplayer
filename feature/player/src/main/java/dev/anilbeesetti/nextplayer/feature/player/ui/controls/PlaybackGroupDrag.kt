package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.BottomControlSlotSurface

internal class PlaybackGroupDragState(private val haptics: HapticFeedback) {
    var editorBounds = Rect.Zero
    var rowBounds = Rect.Zero
    var groupBounds = Rect.Zero
    private var pointer by mutableStateOf<Offset?>(null)
    var hovered by mutableStateOf<PlaybackControlsPosition?>(null)
        private set
    var targets by mutableStateOf(emptyMap<PlaybackControlsPosition, Rect>())
        private set
    private var sourcePosition = PlaybackControlsPosition.BOTTOM
    private var grabOffset = Offset.Zero

    val isDragging: Boolean get() = targets.isNotEmpty()

    val ghostTopLeft: Offset
        get() = (pointer ?: Offset.Zero) - grabOffset - editorBounds.topLeft

    fun start(grab: Offset, position: PlaybackControlsPosition, direction: LayoutDirection) {
        if (editorBounds.isEmpty || rowBounds.isEmpty || groupBounds.isEmpty) return
        sourcePosition = position
        grabOffset = grab
        val bottomWidth = minOf(
            groupBounds.width,
            rowBounds.width / 3,
        )
        val left = Rect(
            rowBounds.left,
            rowBounds.top,
            rowBounds.left + bottomWidth,
            rowBounds.bottom,
        )
        val right = Rect(
            rowBounds.right - bottomWidth,
            rowBounds.top,
            rowBounds.right,
            rowBounds.bottom,
        )
        val isLtr = direction == LayoutDirection.Ltr
        targets = mapOf(
            PlaybackControlsPosition.CENTER to
                centeredRect(
                    Offset(
                        rowBounds.center.x,
                        editorBounds.center.y,
                    ),
                    groupBounds.width,
                    groupBounds.height,
                ),
            PlaybackControlsPosition.START to if (isLtr) left else right,
            PlaybackControlsPosition.BOTTOM to
                centeredRect(
                    rowBounds.center,
                    bottomWidth,
                    rowBounds.height,
                ),
            PlaybackControlsPosition.END to if (isLtr) right else left,
        )
        pointer = groupBounds.topLeft + grab
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    fun dragBy(delta: Offset) {
        val next = (pointer ?: return) + delta
        pointer = next
        val destination = targets.entries.firstOrNull { next in it.value }?.key
        if (destination != hovered) {
            hovered = destination
            if (destination != null && destination != sourcePosition) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
        }
    }

    fun finish(): PlaybackControlsPosition? {
        val destination = hovered.takeUnless { it == sourcePosition }
        cancel()
        if (destination != null) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        return destination
    }

    fun cancel() {
        pointer = null
        hovered = null
        targets = emptyMap()
    }
}

private fun centeredRect(center: Offset, width: Float, height: Float): Rect = Rect(
    center.x - width / 2,
    center.y - height / 2,
    center.x + width / 2,
    center.y + height / 2,
)

@Composable
internal fun Modifier.dragPlaybackGroup(
    state: PlaybackGroupDragState,
    position: PlaybackControlsPosition,
    direction: LayoutDirection,
    onDrop: (PlaybackControlsPosition) -> Unit,
): Modifier {
    val currentPosition by rememberUpdatedState(position)
    val currentDirection by rememberUpdatedState(direction)
    val currentDrop by rememberUpdatedState(onDrop)
    return pointerInput(state) {
        detectDragGesturesAfterLongPress(
            onDragStart = {
                state.start(
                    it,
                    currentPosition,
                    currentDirection,
                )
            },
            onDrag = { change, delta ->
                change.consume()
                state.dragBy(delta)
            },
            onDragCancel = state::cancel,
            onDragEnd = { state.finish()?.let(currentDrop) },
        )
    }
}

@Composable
internal fun PlaybackGroupDropPreview(
    state: PlaybackGroupDragState,
    ghost: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    for ((position, bounds) in state.targets) {
        val selected = state.hovered == position
        val alpha by animateFloatAsState(
            if (selected) 1f else 0.8f,
            label = "Drop target",
        )
        val label = when (position) {
            PlaybackControlsPosition.CENTER -> R.string.playback_drop_center
            PlaybackControlsPosition.START -> R.string.playback_drop_bottom_start
            PlaybackControlsPosition.BOTTOM -> R.string.playback_drop_bottom
            PlaybackControlsPosition.END -> R.string.playback_drop_bottom_end
        }
        BottomControlSlotSurface(
            isSelected = selected,
            modifier = Modifier.graphicsLayer {
                translationX = bounds.left - state.editorBounds.left
                translationY = bounds.top - state.editorBounds.top
                this.alpha = alpha
            }.size(
                width = with(density) { bounds.width.toDp() },
                height = with(density) { bounds.height.toDp() },
            ),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(label),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    Box(
        Modifier.graphicsLayer {
            val topLeft = state.ghostTopLeft
            translationX = topLeft.x
            translationY = topLeft.y
            scaleX = 1.06f
            scaleY = 1.06f
            alpha = 0.88f
        },
    ) {
        ghost()
    }
}
