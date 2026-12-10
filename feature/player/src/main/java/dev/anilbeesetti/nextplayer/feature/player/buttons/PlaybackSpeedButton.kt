package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
    PlayerButton(
        modifier = modifier.semantics {
            contentDescription = description
            selected = isActive
        },
        enabled = state.isEnabled,
        onClick = onClick,
        onLongClick = { player?.setPlaybackSpeed(1f) },
        containerColor = if (isActive) {
            MaterialTheme.colorScheme.primary.copy(alpha = ActiveClassicPlayerButtonAlpha)
        } else {
            PlayerButtonBlackAlpha
        },
        useBottomRowStyle = useBottomRowStyle,
        active = isActive,
        contentPadding = PaddingValues(2.dp),
    ) {
        Box(
            modifier = Modifier.size(if (useBottomRowStyle) 36.dp else 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                text = speedLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = LocalContentColor.current,
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(
                    maxFontSize = fontSize,
                    minFontSize = 6.sp,
                    stepSize = 0.5.sp,
                ),
            )
        }
    }
}
