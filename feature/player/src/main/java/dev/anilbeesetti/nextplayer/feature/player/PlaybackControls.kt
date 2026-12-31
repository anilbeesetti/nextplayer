package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.model.NowPlayingSeekbarStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.rememberSliderValueState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun PlaybackSeekControl(
    player: Player,
    snapshot: PlaybackSnapshot,
    controlsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    style: NowPlayingSeekbarStyle = NowPlayingSeekbarStyle.WAVY,
) {
    val observedPlayer = player.takeIf { controlsEnabled }
    val scope = rememberCoroutineScope { Dispatchers.Main.immediate }
    val progress = remember(observedPlayer) {
        ProgressStateWithTickInterval(
            observedPlayer,
            tickIntervalMs = 16,
            scope = scope,
        )
    }
    LaunchedEffect(progress) {
        withContext(Dispatchers.Main.immediate) { progress.observe() }
    }
    val duration = progress.durationMs.takeIf { it > 0 } ?: snapshot.duration
    val position = if (controlsEnabled) progress.currentPositionMs else snapshot.position
    var dragged by remember(snapshot.item?.mediaId) { mutableStateOf<Float?>(null) }
    val enabled = controlsEnabled && duration > 0 &&
        snapshot.commands.contains(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
    val label = stringResource(R.string.player_controls_progress)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val dragging by interaction.collectIsDraggedAsState()
    val seeking = pressed || dragging || dragged != null
    val color = if (enabled) {
        MaterialTheme.colorScheme.onPrimaryContainer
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
        Box(
            Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxWidth().height(24.dp).testTag("playback_seek_track"),
                contentAlignment = Alignment.Center,
            ) {
                val trackColor =
                    playbackInactiveTrackColor(MaterialTheme.colorScheme.onPrimaryContainer)
                when (style) {
                    NowPlayingSeekbarStyle.WAVY -> WavyPlaybackSeekTrack(
                        value = value,
                        color = color,
                        trackColor = trackColor,
                        seeking = seeking,
                        waving = enabled && snapshot.playWhenReady &&
                            snapshot.playbackState == Player.STATE_READY && !seeking,
                    )

                    NowPlayingSeekbarStyle.FLAT,
                    NowPlayingSeekbarStyle.CLASSIC,
                    -> StraightPlaybackSeekTrack(
                        value = value,
                        color = color,
                        trackColor = trackColor,
                        seeking = seeking,
                        showThumb = style == NowPlayingSeekbarStyle.CLASSIC,
                    )
                }
            }
            Slider(
                state = rememberSliderValueState(value),
                onValueChange = { dragged = it },
                onValueChangeFinished = {
                    dragged?.let {
                        if (enabled) {
                            player.seekTo(
                                (it * duration).toLong().coerceIn(
                                    0,
                                    duration,
                                ),
                            )
                        }
                    }
                    dragged = null
                },
                enabled = enabled,
                interactionSource = interaction,
                thumb = {
                    Spacer(
                        Modifier.size(
                            0.dp,
                            24.dp,
                        ),
                    )
                },
                // Native thumb insets must not resize or move the decorative track.
                track = { Spacer(Modifier.fillMaxWidth().height(24.dp)) },
                modifier = Modifier.fillMaxWidth().tvFocusRing()
                    .semantics { contentDescription = label },
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val displayedPosition = dragged?.let { (it * duration.coerceAtLeast(0)).toLong() }
                ?: position
            Text(
                Utils.formatDurationMillis(displayedPosition),
                modifier = Modifier.testTag("playback_position"),
                style = MaterialTheme.typography.labelMedium,
            )
            Text(
                if (duration > 0) Utils.formatDurationMillis(duration) else "—",
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WavyPlaybackSeekTrack(
    value: Float,
    color: Color,
    trackColor: Color,
    seeking: Boolean,
    waving: Boolean,
) {
    val thumbWidth by animateDpAsState(
        if (seeking) 6.dp else 16.dp,
        animationSpec = tween(
            250,
            easing = FastOutSlowInEasing,
        ),
        label = "seek_thumb_width",
    )
    val thumbHeight by animateDpAsState(
        if (seeking) 24.dp else 16.dp,
        animationSpec = tween(
            250,
            easing = FastOutSlowInEasing,
        ),
        label = "seek_thumb_height",
    )
    val stroke = with(LocalDensity.current) {
        Stroke(
            5.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    LinearWavyProgressIndicator(
        progress = { value },
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        color = color,
        trackColor = trackColor,
        stroke = stroke,
        trackStroke = stroke,
        gapSize = when {
            seeking -> 8.4.dp
            waving -> 14.dp
            else -> 12.dp
        },
        stopSize = 3.dp,
        amplitude = { if (waving) 1f else 0f },
        wavelength = 40.dp,
        waveSpeed = if (waving) 20.dp else 0.dp,
    )
    Canvas(Modifier.fillMaxWidth().height(24.dp).clearAndSetSemantics {}) {
        val width = thumbWidth.toPx()
        val height = thumbHeight.toPx()
        val center = playbackThumbCenter(
            value,
            size.width,
            width,
            layoutDirection == LayoutDirection.Rtl,
        )
        drawRoundRect(
            color,
            topLeft = Offset(
                center - width / 2,
                (size.height - height) / 2,
            ),
            size = Size(
                width,
                height,
            ),
            cornerRadius = CornerRadius(width / 2),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StraightPlaybackSeekTrack(
    value: Float,
    color: Color,
    trackColor: Color,
    seeking: Boolean,
    showThumb: Boolean,
) {
    val thickness = if (showThumb) {
        4.dp
    } else {
        animateDpAsState(
            targetValue = if (seeking) 12.dp else 4.dp,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "flat_seek_thickness",
        ).value
    }
    Canvas(Modifier.fillMaxWidth().height(24.dp).clearAndSetSemantics {}) {
        val height = thickness.toPx()
        val top = (size.height - height) / 2
        val corners = CornerRadius(height / 2)
        val rtl = layoutDirection == LayoutDirection.Rtl
        val playedWidth = size.width * value
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(
                0f,
                top,
            ),
            size = Size(
                size.width,
                height,
            ),
            cornerRadius = corners,
        )
        if (playedWidth > 0f) {
            val playedRadius = height.coerceAtMost(playedWidth) / 2
            drawRoundRect(
                color = color,
                topLeft = Offset(
                    if (rtl) size.width - playedWidth else 0f,
                    top,
                ),
                size = Size(
                    playedWidth,
                    height,
                ),
                cornerRadius = CornerRadius(playedRadius),
            )
        }
        if (showThumb) {
            val diameter = 16.dp.toPx()
            drawCircle(
                color = color,
                radius = diameter / 2,
                center = Offset(
                    playbackThumbCenter(
                        value,
                        size.width,
                        diameter,
                        rtl,
                    ),
                    center.y,
                ),
            )
        }
    }
}

internal fun playbackInactiveTrackColor(onContainer: Color): Color = onContainer.copy(alpha = .2f)

internal fun playbackThumbCenter(
    progress: Float,
    trackWidth: Float,
    thumbWidth: Float,
    rtl: Boolean,
): Float {
    val inset = (thumbWidth / 2).coerceAtMost(trackWidth / 2)
    val fraction = if (rtl) 1f - progress else progress
    return (fraction * trackWidth).coerceIn(
        inset,
        trackWidth - inset,
    )
}
