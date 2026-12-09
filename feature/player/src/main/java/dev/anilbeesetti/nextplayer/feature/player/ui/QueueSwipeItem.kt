package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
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
            density,
            direction,
        ) {
            detectHorizontalDragGestures(
                onDragStart = { swipe.start() },
                onHorizontalDrag = { change, delta ->
                    change.consume()
                    swipe.drag(
                        delta = delta * direction,
                        width = size.width.toFloat(),
                        resistance = with(density) { 60.dp.toPx() },
                    )
                },
                onDragEnd = { swipe.finish(size.width.toFloat()) { remove() } },
                onDragCancel = swipe::settle,
            )
        }
    } else {
        Modifier
    }
    Box(modifier = Modifier.clipToBounds().then(gesture)) {
        Box(modifier = Modifier.matchParentSize()) {
            val reveal = with(density) { swipe.offset.value.toDp() }
            if (reveal > 0.dp) {
                val colors = MaterialTheme.colorScheme
                val target = swipe.inDismissZone
                val background by animateColorAsState(
                    if (target) {
                        colors.errorContainer
                    } else {
                        colors.errorContainer.copy(
                            alpha = 0.82f,
                        )
                    },
                    animationSpec = tween(150),
                )
                val iconAlpha by animateFloatAsState(
                    (reveal / 56.dp).coerceIn(
                        0f,
                        1f,
                    ) * if (target) 1f else 0.88f,
                    animationSpec = tween(120),
                )
                val iconScale by animateFloatAsState(
                    if (target) 1.08f else 0.95f,
                    animationSpec = tween(120),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(reveal)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(background),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        imageVector = NextIcons.Close,
                        contentDescription = null,
                        tint = colors.onErrorContainer,
                        modifier = Modifier.padding(end = 16.dp).graphicsLayer {
                            alpha = iconAlpha
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                    )
                }
            }
        }
        content(
            accessibility.graphicsLayer { translationX = swipe.offset.value * direction },
            swipe.offset.value == 0f && !swipe.isDismissing,
        )
    }
}

private class QueueSwipeMotion(
    private val scope: CoroutineScope,
    private val feedback: (Int) -> Unit,
) {
    val offset = Animatable(0f)
    var inDismissZone by mutableStateOf(false)
        private set
    var isDismissing by mutableStateOf(false)
        private set

    private var distance = 0f
    private var pastResistance = false
    private var motion: Job? = null

    fun start() {
        if (isDismissing) return
        motion?.cancel()
        distance = 0f
        pastResistance = false
        inDismissZone = false
    }

    fun drag(delta: Float, width: Float, resistance: Float) {
        if (isDismissing) return
        distance = (distance + delta).coerceAtLeast(0f)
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

        val target = distance.coerceAtMost(width)
        motion?.cancel()
        motion = scope.launch {
            if (!pastResistance && distance < resistance) {
                offset.snapTo(target / 3f)
            } else {
                val firstSpring = !pastResistance
                pastResistance = true
                if (firstSpring && !atThreshold) {
                    feedback(HapticFeedbackConstantsCompat.GESTURE_THRESHOLD_ACTIVATE)
                }
                offset.animateTo(
                    targetValue = target,
                    animationSpec = if (firstSpring) {
                        spring(
                            dampingRatio = 0.8f,
                            stiffness = Spring.StiffnessLow,
                        )
                    } else {
                        spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessHigh,
                        )
                    },
                )
            }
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
            offset.animateTo(
                width,
                tween(
                    180,
                    easing = FastOutSlowInEasing,
                ),
            )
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

    suspend fun reset() {
        motion?.cancel()
        isDismissing = false
        distance = 0f
        pastResistance = false
        inDismissZone = false
        offset.snapTo(0f)
    }

    private suspend fun springBack() {
        inDismissZone = false
        offset.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        )
    }
}
