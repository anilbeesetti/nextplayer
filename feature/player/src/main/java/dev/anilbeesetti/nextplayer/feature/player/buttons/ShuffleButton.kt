package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.annotation.OptIn
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberShuffleButtonState
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.LocalControlsVisibilityState
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.service.setQueueShuffleEnabled

@OptIn(UnstableApi::class)
@Composable
fun ShuffleButton(modifier: Modifier = Modifier, player: Player?) {
    val state = rememberShuffleButtonState(player = player)
    val controlsVisibilityState = LocalControlsVisibilityState.current

    PlayerButton(
        modifier = modifier,
        enabled = state.isEnabled,
        active = state.shuffleOn,
        useBottomRowStyle = true,
        onClick = {
            player?.setQueueShuffleEnabled(!state.shuffleOn)
            controlsVisibilityState?.showControls()
        },
    ) {
        ShufflePlaybackIcon(
            shuffleOn = state.shuffleOn,
            useLegacyIcon = !LocalUseMaterialYouControls.current,
        )
    }
}

@Composable
internal fun ShufflePlaybackIcon(shuffleOn: Boolean, useLegacyIcon: Boolean = false) {
    val description = stringResource(
        if (shuffleOn) coreUiR.string.shuffle_on else coreUiR.string.shuffle_off,
    )
    if (useLegacyIcon) {
        Icon(
            painter = painterResource(
                if (shuffleOn) coreUiR.drawable.ic_shuffle_on else coreUiR.drawable.ic_shuffle,
            ),
            contentDescription = description,
        )
    } else {
        Icon(
            imageVector = NextIcons.Shuffle,
            contentDescription = description,
        )
    }
}
