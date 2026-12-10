package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val CenterControlSwapDurationMillis = 250
private const val CenterControlSwapScale = 0.97f
private val CenterControlSwapSpec = tween<Float>(
    durationMillis = CenterControlSwapDurationMillis,
    easing = CubicBezierEasing(
        0.42f,
        0f,
        0.58f,
        1f,
    ),
)

internal val CenterControlEnter = fadeIn(CenterControlSwapSpec) +
    scaleIn(
        initialScale = CenterControlSwapScale,
        animationSpec = CenterControlSwapSpec,
    )

internal val CenterControlExit = fadeOut(CenterControlSwapSpec) +
    scaleOut(
        targetScale = CenterControlSwapScale,
        animationSpec = CenterControlSwapSpec,
    )

@Composable
internal fun PlayerBufferingIndicator(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = CenterControlEnter,
        exit = CenterControlExit,
    ) {
        CircularProgressIndicator(Modifier.size(72.dp))
    }
}
