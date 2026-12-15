package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval

@UnstableApi
@Composable
internal fun rememberVisiblePlaybackProgress(
    player: Player,
    visible: Boolean,
): ProgressStateWithTickInterval {
    val scope = rememberCoroutineScope()
    val progress = remember(player) {
        ProgressStateWithTickInterval(
            player = player,
            scope = scope,
        )
    }
    LaunchedEffect(
        progress,
        visible,
    ) {
        if (visible) progress.observe()
    }
    return progress
}
