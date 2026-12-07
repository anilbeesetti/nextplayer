package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.toPath

val NextListViewportShape = RoundedCornerShape(
    topStart = 24.dp,
    topEnd = 24.dp,
)

fun Modifier.listScrollTopFade(state: ScrollableState, backgroundColor: Color): Modifier =
    drawWithCache {
        val fadeHeight = 16.dp.toPx()
        val fade = Brush.verticalGradient(
            colors = listOf(
                backgroundColor,
                backgroundColor.copy(alpha = 0f),
            ),
            endY = fadeHeight,
        )
        onDrawWithContent {
            drawContent()
            if (state.canScrollBackward) {
                drawRect(
                    brush = fade,
                    size = Size(
                        width = size.width,
                        height = fadeHeight.coerceAtMost(size.height),
                    ),
                )
            }
        }
    }

object NextListBackgroundShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = if (size.width <= 0f || size.height <= 0f) {
        Outline.Rectangle(
            Rect(
                offset = Offset.Zero,
                size = size,
            ),
        )
    } else {
        val topCorner = CornerRounding(
            radius = with(density) { 34.dp.toPx() },
            smoothing = 0.6f,
        )
        val polygon = RoundedPolygon.rectangle(
            width = size.width,
            height = size.height,
            centerX = size.width / 2f,
            centerY = size.height / 2f,
            perVertexRounding = listOf(
                CornerRounding.Unrounded,
                CornerRounding.Unrounded,
                topCorner,
                topCorner,
            ),
        )
        Outline.Generic(polygon.toPath().asComposePath())
    }
}
