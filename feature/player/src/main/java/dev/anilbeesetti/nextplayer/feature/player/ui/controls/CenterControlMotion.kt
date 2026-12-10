package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private const val CenterControlSwapScale = 0.9f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CenterControlVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val fade = motion.fastEffectsSpec<Float>()
    val scale = motion.fastSpatialSpec<Float>()

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(fade) + scaleIn(
            initialScale = CenterControlSwapScale,
            animationSpec = scale,
        ),
        exit = fadeOut(fade) + scaleOut(
            targetScale = CenterControlSwapScale,
            animationSpec = scale,
        ),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerBufferingIndicator(visible: Boolean, modifier: Modifier = Modifier) {
    CenterControlVisibility(
        visible = visible,
        modifier = modifier,
    ) {
        CircularWavyProgressIndicator(Modifier.size(72.dp))
    }
}
