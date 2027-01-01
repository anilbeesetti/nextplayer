package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaybackSeekPosition
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.StyledSeekbar

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackSeekControl(
    player: Player,
    snapshot: PlaybackSnapshot,
    controlsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    style: SeekbarStyle = SeekbarStyle.WAVY,
) {
    val progress = rememberPlaybackSeekPosition(
        player = player.takeIf { controlsEnabled },
        mediaId = snapshot.item?.mediaId,
    )
    val duration = progress.durationMs.takeIf { it > 0 } ?: snapshot.duration
    val position = if (controlsEnabled) progress.positionMs else snapshot.position
    var dragged by remember(progress) { mutableStateOf<Float?>(null) }
    val enabled = controlsEnabled && duration > 0 &&
        snapshot.commands.contains(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
    val label = stringResource(R.string.player_controls_progress)
    val timeTextColor = MaterialTheme.colorScheme.onPrimaryContainer
    val color = if (enabled) {
        timeTextColor
    } else {
        MaterialTheme.colorScheme.onSurface.copy(
            alpha = .38f,
        )
    }
    val value = (dragged ?: if (duration > 0) position.toFloat() / duration else 0f).coerceIn(
        0f,
        1f,
    )
    Column(modifier.heightIn(min = 70.dp)) {
        StyledSeekbar(
            style = style,
            value = value,
            activeColor = color,
            inactiveColor = timeTextColor.copy(alpha = .2f),
            enabled = enabled,
            waving = snapshot.playWhenReady && snapshot.playbackState == Player.STATE_READY,
            seeking = dragged != null,
            trackBottomInset = 8.dp,
            trackLayoutModifier = Modifier.testTag("playback_seek_track"),
            sliderModifier = Modifier.tvFocusRing().semantics { contentDescription = label },
            onValueChange = { dragged = it },
            onValueChangeFinished = {
                dragged?.let {
                    if (enabled) {
                        progress.seekTo(
                            (it * duration).toLong().coerceIn(
                                0,
                                duration,
                            ),
                        )
                    }
                }
                dragged = null
            },
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val displayedPosition = dragged?.let { (it * duration.coerceAtLeast(0)).toLong() }
                ?: position
            val timeTextStyle = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                Utils.formatDurationMillis(displayedPosition),
                modifier = Modifier.testTag("playback_position"),
                style = timeTextStyle,
                color = timeTextColor,
                maxLines = 1,
            )
            Text(
                if (duration > 0) Utils.formatDurationMillis(duration) else "—",
                style = timeTextStyle,
                color = timeTextColor,
                maxLines = 1,
            )
        }
    }
}
