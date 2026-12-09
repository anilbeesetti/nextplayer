package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun QueueSwipeItem(
    enabled: Boolean,
    leadingInset: Dp,
    removeLabel: String,
    onRemove: () -> Boolean,
    content: @Composable (Modifier, Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val swipe = remember(
        scope,
        view,
    ) {
        QueueSwipeMotion(scope) {
            ViewCompat.performHapticFeedback(
                view,
                it,
            )
        }
    }
    val remove by rememberUpdatedState(onRemove)
    val density = LocalDensity.current
    val resistance = with(density) { 100.dp.toPx() }
    val fullIconReveal = with(density) { 56.dp.toPx() }
    val exitInset = with(density) { leadingInset.roundToPx().toFloat() }
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) -1f else 1f

    LaunchedEffect(
        enabled,
        direction,
    ) {
        swipe.reset()
    }

    val accessibility = if (enabled) {
        Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction(removeLabel) { remove() },
            )
        }
    } else {
        Modifier
    }
    val gesture = if (enabled) {
        Modifier.pointerInput(
            swipe,
            resistance,
            exitInset,
            direction,
        ) {
            detectHorizontalDragGestures(
                onDragStart = { swipe.start(resistance) },
                onHorizontalDrag = { change, delta ->
                    change.consume()
                    swipe.drag(
                        delta = delta * direction,
                        width = size.width.toFloat(),
                        exitInset = exitInset,
                        resistance = resistance,
                    )
                },
                onDragEnd = {
                    swipe.finish(
                        size.width.toFloat(),
                        exitInset,
                    ) { remove() }
                },
                onDragCancel = swipe::settle,
            )
        }
    } else {
        Modifier
    }
    val canPlay by remember(swipe) { derivedStateOf { swipe.offset == 0f && !swipe.isDismissing } }
    Box(modifier = gesture) {
        if (enabled) {
            val colors = MaterialTheme.colorScheme
            val background by animateColorAsState(
                if (swipe.inDismissZone) {
                    colors.errorContainer
                } else {
                    colors.errorContainer.copy(
                        alpha = 0.82f,
                    )
                },
                animationSpec = tween(150),
            )
            val iconScale by animateFloatAsState(
                if (swipe.inDismissZone) 1.08f else 0.95f,
                animationSpec = tween(120),
            )
            Box(
                modifier = Modifier.matchParentSize().drawBehind {
                    val reveal = swipe.offset.coerceIn(
                        0f,
                        size.width,
                    )
                    if (reveal > 0f) {
                        drawRoundRect(
                            color = background,
                            topLeft = Offset(
                                if (direction < 0f) size.width - reveal else 0f,
                                0f,
                            ),
                            size = Size(
                                reveal,
                                size.height,
                            ),
                            cornerRadius = CornerRadius(
                                minOf(
                                    reveal,
                                    size.height,
                                ) / 2f,
                            ),
                        )
                    }
                },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = NextIcons.Close,
                    contentDescription = null,
                    tint = colors.onErrorContainer,
                    modifier = Modifier.padding(end = 16.dp).graphicsLayer {
                        alpha = (swipe.offset / fullIconReveal).coerceIn(
                            0f,
                            1f,
                        )
                        scaleX = iconScale
                        scaleY = iconScale
                    },
                )
            }
        }
        content(
            accessibility.graphicsLayer { translationX = swipe.offset * direction },
            canPlay,
        )
    }
}

private const val ResistedTravelRatio = 0.3f

private enum class SwipePhase { Resisted, Snapping, Free }

private class QueueSwipeMotion(
    private val scope: CoroutineScope,
    private val feedback: (Int) -> Unit,
) {
    var offset by mutableFloatStateOf(0f)
        private set
    var inDismissZone by mutableStateOf(false)
        private set
    var isDismissing by mutableStateOf(false)
        private set

    private var distance = 0f
    private var phase = SwipePhase.Resisted
    private var snapProgress = 0f
    private var motion: Job? = null

    fun start(resistance: Float) {
        if (isDismissing) return
        motion?.cancel()
        // Keep the row under the finger when a new swipe catches the return animation.
        val stillResisted = offset < resistance * ResistedTravelRatio
        phase = if (stillResisted) SwipePhase.Resisted else SwipePhase.Free
        distance = if (stillResisted) offset / ResistedTravelRatio else offset
        snapProgress = 0f
    }

    fun drag(delta: Float, width: Float, exitInset: Float, resistance: Float) {
        if (isDismissing) return
        distance = (distance + delta).coerceIn(
            0f,
            width + exitInset,
        )
        if (phase == SwipePhase.Resisted && distance >= resistance) {
            phase = SwipePhase.Snapping
            feedback(HapticFeedbackConstantsCompat.LONG_PRESS)
            // Animate the release of resistance once while continuing to track new drag events.
            motion = scope.launch {
                AnimationState(0f).animateTo(
                    1f,
                    spring(
                        dampingRatio = 0.8f,
                        stiffness = Spring.StiffnessLow,
                    ),
                ) {
                    snapProgress = value.coerceIn(
                        0f,
                        1f,
                    )
                    updateDragOffset(resistance)
                }
                phase = SwipePhase.Free
                updateDragOffset(resistance)
            }
        }

        val atThreshold = distance > width * 0.4f
        if (atThreshold != inDismissZone) {
            inDismissZone = atThreshold
            feedback(
                if (atThreshold) {
                    HapticFeedbackConstantsCompat.GESTURE_THRESHOLD_ACTIVATE
                } else {
                    HapticFeedbackConstantsCompat.GESTURE_THRESHOLD_DEACTIVATE
                },
            )
        }

        updateDragOffset(resistance)
    }

    private fun updateDragOffset(resistance: Float) {
        val resistedOffset = minOf(
            distance,
            resistance,
        ) * ResistedTravelRatio
        offset = when (phase) {
            SwipePhase.Resisted -> resistedOffset
            SwipePhase.Snapping -> resistedOffset + (distance - resistedOffset) * snapProgress
            SwipePhase.Free -> distance
        }
    }

    fun finish(width: Float, exitInset: Float, remove: () -> Boolean) {
        if (isDismissing) return
        if (width <= 0f || distance <= width * 0.4f) {
            settle()
            return
        }
        isDismissing = true
        feedback(HapticFeedbackConstantsCompat.GESTURE_END)
        motion?.cancel()
        motion = scope.launch {
            AnimationState(offset).animateTo(
                width + exitInset,
                tween(
                    180,
                    easing = FastOutSlowInEasing,
                ),
            ) { offset = value }
            if (remove()) delay(1_000)
            springBack()
            isDismissing = false
        }
    }

    fun settle() {
        if (isDismissing) return
        motion?.cancel()
        motion = scope.launch { springBack() }
    }

    fun reset() {
        motion?.cancel()
        isDismissing = false
        distance = 0f
        phase = SwipePhase.Resisted
        snapProgress = 0f
        inDismissZone = false
        offset = 0f
    }

    private suspend fun springBack() {
        inDismissZone = false
        AnimationState(offset).animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        ) { offset = value.coerceAtLeast(0f) }
    }
}
