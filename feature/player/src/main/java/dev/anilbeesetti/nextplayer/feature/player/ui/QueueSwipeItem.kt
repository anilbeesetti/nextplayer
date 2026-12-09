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
import androidx.compose.ui.draw.clipToBounds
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
    val resistance = with(density) { 60.dp.toPx() }
    val fullIconReveal = with(density) { 56.dp.toPx() }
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
            direction,
        ) {
            detectHorizontalDragGestures(
                onDragStart = { swipe.start(resistance) },
                onHorizontalDrag = { change, delta ->
                    change.consume()
                    swipe.drag(
                        delta = delta * direction,
                        width = size.width.toFloat(),
                        resistance = resistance,
                    )
                },
                onDragEnd = { swipe.finish(size.width.toFloat()) { remove() } },
                onDragCancel = swipe::settle,
            )
        }
    } else {
        Modifier
    }
    val canPlay by remember(swipe) { derivedStateOf { swipe.offset == 0f && !swipe.isDismissing } }
    Box(modifier = Modifier.clipToBounds().then(gesture)) {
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
    private var motion: Job? = null

    fun start(resistance: Float) {
        if (isDismissing) return
        motion?.cancel()
        // Recover the finger distance when a new swipe catches a row that is springing back.
        distance = when {
            offset <= resistance / 3f -> offset * 3f
            offset < resistance * 1.5f -> (offset + resistance * 2f) * 3f / 7f
            else -> offset
        }
    }

    fun drag(delta: Float, width: Float, resistance: Float) {
        if (isDismissing) return
        val previousDistance = distance
        distance = (distance + delta).coerceIn(
            0f,
            width,
        )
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

        if (!atThreshold && previousDistance < resistance && distance >= resistance) {
            feedback(HapticFeedbackConstantsCompat.GESTURE_THRESHOLD_ACTIVATE)
        }
        // Ease out of the resisted range without a jump or an animation chasing the finger.
        offset = when {
            distance <= resistance -> distance / 3f
            distance < resistance * 1.5f -> distance * 7f / 3f - resistance * 2f
            else -> distance
        }
    }

    fun finish(width: Float, remove: () -> Boolean) {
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
                width,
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
