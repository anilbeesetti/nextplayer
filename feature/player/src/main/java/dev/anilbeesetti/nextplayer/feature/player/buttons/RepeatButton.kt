package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.annotation.OptIn
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberRepeatButtonState
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.feature.player.LocalControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls

@OptIn(UnstableApi::class)
@Composable
fun LoopButton(modifier: Modifier = Modifier, player: Player?) {
    val state = rememberRepeatButtonState(player = player)
    val controlsVisibilityState = LocalControlsVisibilityState.current

    PlayerButton(
        modifier = modifier,
        enabled = state.isEnabled,
        active = state.repeatModeState != Player.REPEAT_MODE_OFF,
        useBottomRowStyle = true,
        onClick = {
            state.onClick()
            controlsVisibilityState?.showControls()
        },
    ) {
        RepeatPlaybackIcon(
            repeatMode = state.repeatModeState,
            useLegacyIcon = !LocalUseMaterialYouControls.current,
        )
    }
}

@Composable
internal fun RepeatPlaybackIcon(
    repeatMode: @Player.RepeatMode Int,
    useLegacyIcon: Boolean = false,
) {
    val icon = when {
        repeatMode == Player.REPEAT_MODE_ONE -> coreUiR.drawable.ic_loop_one
        useLegacyIcon && repeatMode == Player.REPEAT_MODE_OFF -> coreUiR.drawable.ic_loop_off
        else -> coreUiR.drawable.ic_loop_all
    }
    Icon(
        painter = painterResource(icon),
        contentDescription = stringResource(
            when (repeatMode) {
                Player.REPEAT_MODE_OFF -> coreUiR.string.loop_mode_off
                Player.REPEAT_MODE_ONE -> coreUiR.string.loop_mode_one
                else -> coreUiR.string.loop_mode_all
            },
        ),
    )
}
