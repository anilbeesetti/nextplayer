package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.text.Bidi
import kotlinx.coroutines.isActive

private const val TitleFrameIntervalNanos = 1_000_000_000L / 60
private const val FrameToleranceNanos = 2_000_000L

@Composable
internal fun PlaybackTitle(
    title: String,
    style: TextStyle,
    scrolling: Boolean,
    modifier: Modifier = Modifier,
) {
    val interfaceRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val textRtl = remember(
        title,
        interfaceRtl,
    ) {
        val baseDirection = if (interfaceRtl) {
            Bidi.DIRECTION_DEFAULT_RIGHT_TO_LEFT
        } else {
            Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT
        }
        !Bidi(
            title,
            baseDirection,
        ).baseIsLeftToRight()
    }
    var widths by remember {
        mutableStateOf(
            TitleWidths(
                0,
                0,
            ),
        )
    }
    val overflowing = widths.text > widths.viewport && widths.viewport > 0
    val density = LocalDensity.current
    val gap = with(density) { 30.dp.roundToPx() }
    val loopWidth = widths.text + gap
    val motion = remember(
        title,
        widths,
        density,
    ) { TitleMotion() }

    LaunchedEffect(
        motion,
        scrolling,
        overflowing,
    ) {
        if (!scrolling || !overflowing) return@LaunchedEffect
        val pixelsPerSecond = with(density) { 25.dp.toPx() }
        val travelSeconds = loopWidth / pixelsPerSecond
        var lastFrame = withFrameNanos { it }
        var nextFrame = lastFrame + TitleFrameIntervalNanos
        while (isActive) {
            withFrameNanos { frame ->
                if (frame + FrameToleranceNanos < nextFrame) return@withFrameNanos
                // A suspended frame clock must not fast-forward the title on return.
                val stepNanos = (frame - lastFrame).coerceAtMost(100_000_000L)
                motion.elapsedSeconds += stepNanos / 1_000_000_000.0
                lastFrame = frame
                nextFrame = if (frame - nextFrame < TitleFrameIntervalNanos) {
                    nextFrame + TitleFrameIntervalNanos
                } else {
                    frame + TitleFrameIntervalNanos
                }
                if (motion.elapsedSeconds >= travelSeconds) {
                    motion.elapsedSeconds = -1.2 + (motion.elapsedSeconds - travelSeconds)
                }
                motion.offset =
                    (motion.elapsedSeconds.coerceAtLeast(0.0) * pixelsPerSecond).toFloat()
            }
        }
    }

    Text(
        text = title,
        style = style.copy(textDirection = if (textRtl) TextDirection.Rtl else TextDirection.Ltr),
        maxLines = 1,
        softWrap = false,
        modifier = modifier.fillMaxWidth()
            .then(
                if (overflowing) {
                    Modifier.graphicsLayer {
                        clip = true
                        compositingStrategy = CompositingStrategy.Offscreen
                    }.drawWithCache {
                        val fade = 24.dp.toPx().coerceAtMost(size.width / 2f)
                        val start = if (textRtl) size.width else 0f
                        val end = size.width - start
                        val inward = if (textRtl) -fade else fade
                        val startFade = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Black,
                                Color.Transparent,
                            ),
                            startX = start,
                            endX = start + inward,
                        )
                        val endFade = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Black,
                                Color.Transparent,
                            ),
                            startX = end - inward,
                            endX = end,
                        )
                        onDrawWithContent {
                            val offset = motion.offset
                            val first = if (textRtl) size.width - widths.text + offset else -offset
                            val second = first + if (textRtl) -loopWidth else loopWidth
                            translate(left = first) { this@onDrawWithContent.drawContent() }
                            if (second < size.width && second + widths.text > 0f) {
                                translate(left = second) { this@onDrawWithContent.drawContent() }
                            }
                            val fromRest = minOf(
                                offset,
                                loopWidth - offset,
                            )
                            drawRect(
                                brush = startFade,
                                alpha = (fromRest / (fade / 2f)).coerceIn(
                                    0f,
                                    1f,
                                ),
                                blendMode = BlendMode.DstOut,
                            )
                            drawRect(
                                brush = endFade,
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    }
                } else {
                    Modifier.clipToBounds()
                },
            )
            .layout { measurable, constraints ->
                val text = measurable.measure(
                    constraints.copy(
                        minWidth = 0,
                        maxWidth = Constraints.Infinity,
                    ),
                )
                val viewport = constraints.maxWidth
                widths = TitleWidths(
                    text.width,
                    viewport,
                )
                layout(
                    viewport,
                    text.height,
                ) {
                    val left = if (interfaceRtl &&
                        text.width < viewport
                    ) {
                        viewport - text.width
                    } else {
                        0
                    }
                    text.placeWithLayer(
                        left,
                        0,
                    )
                }
            },
    )
}

private data class TitleWidths(val text: Int, val viewport: Int)

private class TitleMotion {
    var elapsedSeconds = -2.0
    var offset by mutableFloatStateOf(0f)
}
