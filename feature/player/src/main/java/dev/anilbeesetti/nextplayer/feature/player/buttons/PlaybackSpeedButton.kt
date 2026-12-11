package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberPlaybackSpeedState
import dev.anilbeesetti.nextplayer.core.common.extensions.round
import dev.anilbeesetti.nextplayer.core.ui.R
import java.text.NumberFormat

@OptIn(UnstableApi::class)
@Composable
fun PlaybackSpeedButton(
    player: Player?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    useBottomRowStyle: Boolean = false,
) {
    val state = rememberPlaybackSpeedState(player = player)
    val description = stringResource(R.string.select_playback_speed)
    val isActive = state.playbackSpeed != 1f
    val speed = state.playbackSpeed.round(decimalPlaces = 2)
    val isWholeSpeed = speed % 1f == 0f
    val fontSize = if (isWholeSpeed) 16.sp else 12.sp
    val locale = LocalConfiguration.current.locales[0]
    val speedLabel = remember(
        speed,
        locale,
    ) {
        val formatter = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = if (isWholeSpeed) 0 else 2
            maximumFractionDigits = 2
        }
        "${formatter.format(speed.toDouble())}X"
    }
    PlayerLabelButton(
        label = speedLabel,
        fontSize = fontSize,
        modifier = modifier.semantics {
            contentDescription = description
            selected = isActive
        },
        enabled = state.isEnabled,
        onClick = onClick,
        onLongClick = { player?.setPlaybackSpeed(1f) },
        useBottomRowStyle = useBottomRowStyle,
        active = isActive,
    )
}
