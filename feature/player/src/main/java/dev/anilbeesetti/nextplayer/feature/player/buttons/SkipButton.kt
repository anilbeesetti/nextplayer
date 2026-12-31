package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberSeekBackButtonState
import androidx.media3.ui.compose.state.rememberSeekForwardButtonState
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.LocalControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.extensions.setIsScrubbingModeEnabled

@OptIn(UnstableApi::class)
@Composable
internal fun SkipBackButton(player: Player?, seconds: Int, modifier: Modifier = Modifier) {
    val state = rememberSeekBackButtonState(player = player)
    SkipButton(
        modifier = modifier,
        player = player,
        offsetMs = -seconds * 1_000L,
        enabled = state.isEnabled,
        forward = false,
        seconds = seconds,
    )
}

@OptIn(UnstableApi::class)
@Composable
internal fun SkipForwardButton(player: Player?, seconds: Int, modifier: Modifier = Modifier) {
    val state = rememberSeekForwardButtonState(player = player)
    SkipButton(
        modifier = modifier,
        player = player,
        offsetMs = seconds * 1_000L,
        enabled = state.isEnabled,
        forward = true,
        seconds = seconds,
    )
}

// The media3 buttons use the player's fixed increment, so seek by the preference instead.
@Composable
private fun SkipButton(
    player: Player?,
    offsetMs: Long,
    enabled: Boolean,
    forward: Boolean,
    seconds: Int,
    modifier: Modifier,
) {
    val controlsVisibilityState = LocalControlsVisibilityState.current
    // The video in which the button is being held down.
    var heldItemIndex by remember { mutableStateOf<Int?>(null) }
    PlayerButton(
        modifier = modifier.size(52.dp),
        enabled = enabled,
        repeatWhileHeld = true,
        onRepeatingChange = { repeating ->
            heldItemIndex = player?.currentMediaItemIndex?.takeIf { repeating }
            // Scrubbing mode is made for rapid seeks and pauses playback, so there is no stutter.
            player?.setIsScrubbingModeEnabled(repeating)
        },
        contentPadding = PaddingValues(2.dp),
        onClick = {
            // Holding on past the end must not go on skipping through the next video.
            val movedOn = heldItemIndex != null && heldItemIndex != player?.currentMediaItemIndex
            player?.takeUnless { movedOn }?.let {
                val end = it.duration.takeIf { duration -> duration != C.TIME_UNSET }
                val target = (it.currentPosition + offsetMs).coerceAtLeast(0L)
                it.seekTo(if (end == null) target else target.coerceAtMost(end))
            }
            controlsVisibilityState?.showControls()
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = NextIcons.Replay,
                contentDescription = stringResource(
                    if (forward) {
                        coreUiR.string.skip_forward_seconds
                    } else {
                        coreUiR.string.skip_back_seconds
                    },
                    seconds,
                ),
                modifier = Modifier
                    .size(28.dp)
                    // The same arrow mirrored turns clockwise.
                    .scale(
                        scaleX = if (forward) -1f else 1f,
                        scaleY = 1f,
                    ),
            )
            Text(
                text = seconds.toString(),
                // The circle of the arrow sits slightly below the icon center.
                modifier = Modifier.offset(y = 1.dp),
                // Sized in dp so that the number stays inside the arrow with large system fonts.
                fontSize = with(LocalDensity.current) { 8.dp.toSp() },
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
