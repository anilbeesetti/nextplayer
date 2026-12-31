package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.MiniPlayerProgressStyle

internal val cardProgressStyles = setOf(
    MiniPlayerProgressStyle.FILL,
    MiniPlayerProgressStyle.LINE,
)

internal fun miniPlayerProgressAlpha(expansion: Float): Float = 1f - smoothStep(
    start = 0f,
    end = 0.1f,
    value = expansion,
)

internal fun Modifier.miniPlayerCardProgress(
    style: MiniPlayerProgressStyle,
    color: Color,
    trackColor: Color,
    progress: () -> Float,
): Modifier = when (style) {
    MiniPlayerProgressStyle.FILL -> drawWithCache {
        val fillColor = color.copy(alpha = 0.16f)
        onDrawBehind {
            val width = size.width * progress()
            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
            drawRect(
                color = fillColor,
                topLeft = Offset(
                    left,
                    0f,
                ),
                size = Size(
                    width,
                    size.height,
                ),
            )
        }
    }

    MiniPlayerProgressStyle.LINE -> drawWithCache {
        val inset = 14.dp.toPx()
        val trackWidth = (size.width - inset * 2f).coerceAtLeast(0f)
        val thickness = 3.dp.toPx()
        val top = size.height - thickness - 3.dp.toPx()
        val radius = CornerRadius(thickness / 2f)
        onDrawBehind {
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(
                    inset,
                    top,
                ),
                size = Size(
                    trackWidth,
                    thickness,
                ),
                cornerRadius = radius,
            )
            val width = trackWidth * progress()
            if (width > 0f) {
                val left = if (layoutDirection ==
                    LayoutDirection.Rtl
                ) {
                    inset + trackWidth - width
                } else {
                    inset
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(
                        left,
                        top,
                    ),
                    size = Size(
                        width,
                        thickness,
                    ),
                    cornerRadius = radius,
                )
            }
        }
    }

    MiniPlayerProgressStyle.RING, MiniPlayerProgressStyle.OFF -> this
}

internal fun Modifier.miniPlayerProgressRing(
    color: Color,
    trackColor: Color,
    progress: () -> Float,
): Modifier = drawWithCache {
    val stroke = Stroke(
        width = 2.5.dp.toPx(),
        cap = StrokeCap.Round,
    )
    val outset = 2.5.dp.toPx() + stroke.width / 2f
    val diameter = size.height + outset * 2f
    val bottom = size.height + outset
    val leftArc = Rect(
        -outset,
        -outset,
        diameter - outset,
        bottom,
    )
    val rightEdge = size.width + outset
    val rightArc = Rect(
        rightEdge - diameter,
        -outset,
        rightEdge,
        bottom,
    )
    // Start at the top centre and follow the perimeter of square or wide artwork.
    val track = Path().apply {
        moveTo(
            size.width / 2f,
            -outset,
        )
        lineTo(
            rightArc.center.x,
            -outset,
        )
        arcTo(
            rightArc,
            -90f,
            180f,
            forceMoveTo = false,
        )
        lineTo(
            leftArc.center.x,
            bottom,
        )
        arcTo(
            leftArc,
            90f,
            180f,
            forceMoveTo = false,
        )
        close()
    }
    val measure = PathMeasure().apply {
        setPath(
            track,
            forceClosed = false,
        )
    }
    val segment = Path()
    onDrawBehind {
        drawPath(
            track,
            trackColor,
            style = stroke,
        )
        val end = measure.length * progress()
        if (end > 0f) {
            segment.reset()
            measure.getSegment(
                0f,
                end,
                segment,
                startWithMoveTo = true,
            )
            drawPath(
                segment,
                color,
                style = stroke,
            )
        }
    }
}
