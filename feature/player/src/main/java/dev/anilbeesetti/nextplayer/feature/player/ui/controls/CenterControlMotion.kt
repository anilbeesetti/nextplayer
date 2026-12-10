package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut

internal val CenterControlEnter = fadeIn(
    tween(
        durationMillis = 150,
        delayMillis = 50,
    ),
) +
    scaleIn(
        initialScale = 0.9f,
        animationSpec = tween(
            durationMillis = 200,
            delayMillis = 50,
        ),
    )

internal val CenterControlExit = fadeOut(tween(durationMillis = 100)) +
    scaleOut(
        targetScale = 0.9f,
        animationSpec = tween(durationMillis = 100),
    )
