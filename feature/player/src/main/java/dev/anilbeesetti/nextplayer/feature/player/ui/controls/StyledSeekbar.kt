package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.takeOrElse
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StyledSeekbar(
    style: SeekbarStyle,
    value: Float,
    activeColor: Color,
    inactiveColor: Color,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    sliderModifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    waving: Boolean = false,
    seeking: Boolean = false,
    trackModifier: Modifier = Modifier,
    trackLayoutModifier: Modifier = Modifier,
    trackBottomInset: Dp = 0.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val dragging by interaction.collectIsDraggedAsState()
    val isSeeking = pressed || dragging || seeking
    val thick = style == SeekbarStyle.THICK
    val colors = SliderDefaults.colors(
        thumbColor = activeColor,
        activeTrackColor = activeColor,
        inactiveTrackColor = inactiveColor,
        disabledThumbColor = activeColor,
        disabledActiveTrackColor = activeColor,
        disabledInactiveTrackColor = inactiveColor,
    )
    val minimumHeight = LocalMinimumInteractiveComponentSize.current.takeOrElse { 0.dp }
    val trackHeight = 24.dp
    Box(
        modifier = modifier.fillMaxWidth().heightIn(min = minimumHeight),
        contentAlignment = Alignment.Center,
    ) {
        if (!thick) {
            Box(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = trackBottomInset)
                    .height(trackHeight)
                    .then(trackLayoutModifier),
                contentAlignment = Alignment.Center,
            ) {
                val range = valueRange.endInclusive - valueRange.start
                val progress = if (range > 0f) {
                    ((value - valueRange.start) / range).coerceIn(
                        0f,
                        1f,
                    )
                } else {
                    0f
                }
                if (style == SeekbarStyle.WAVY) {
                    WavyPlaybackSeekTrack(
                        value = progress,
                        color = activeColor,
                        trackColor = inactiveColor,
                        seeking = isSeeking,
                        waving = enabled && waving && !isSeeking,
                        trackModifier = trackModifier,
                    )
                } else {
                    StraightPlaybackSeekTrack(
                        value = progress,
                        color = activeColor,
                        trackColor = inactiveColor,
                        seeking = isSeeking,
                        showThumb = style == SeekbarStyle.CLASSIC,
                        trackModifier = trackModifier,
                    )
                }
            }
        }
        Slider(
            state = rememberSliderValueState(
                value,
                valueRange,
            ),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            colors = colors,
            interactionSource = interaction,
            thumb = {
                if (thick) {
                    SliderDefaults.Thumb(
                        interactionSource = interaction,
                        colors = colors,
                        enabled = enabled,
                    )
                } else {
                    Spacer(
                        Modifier.size(
                            0.dp,
                            24.dp,
                        ),
                    )
                }
            },
            track = {
                if (thick) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(trackHeight)
                            .then(trackLayoutModifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        SliderDefaults.Track(
                            sliderState = it,
                            modifier = trackModifier,
                            colors = colors,
                            enabled = enabled,
                        )
                    }
                } else {
                    Spacer(Modifier.fillMaxWidth().height(trackHeight))
                }
            },
            modifier = if (thick) {
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = trackBottomInset)
                    .height(trackHeight)
                    .then(sliderModifier)
            } else {
                Modifier.fillMaxWidth().then(sliderModifier)
            },
        )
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
    trackModifier: Modifier,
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
        modifier = trackModifier.fillMaxWidth().clearAndSetSemantics {},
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
    trackModifier: Modifier,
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
    Canvas(trackModifier.fillMaxWidth().height(24.dp).clearAndSetSemantics {}) {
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
    }
    if (showThumb) {
        Canvas(Modifier.fillMaxWidth().height(24.dp).clearAndSetSemantics {}) {
            val rtl = layoutDirection == LayoutDirection.Rtl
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

private fun playbackThumbCenter(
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
