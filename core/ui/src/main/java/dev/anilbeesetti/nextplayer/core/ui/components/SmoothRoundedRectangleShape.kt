package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.toPath

data class SmoothRoundedRectangleShape(private val cornerRadius: Dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        if (size.width <= 0f || size.height <= 0f) {
            return Outline.Rectangle(
                Rect(
                    offset = Offset.Zero,
                    size = size,
                ),
            )
        }
        val polygon = RoundedPolygon.rectangle(
            width = size.width,
            height = size.height,
            centerX = size.width / 2f,
            centerY = size.height / 2f,
            rounding = CornerRounding(
                radius = with(density) { cornerRadius.toPx() },
                smoothing = 0.6f,
            ),
        )
        return Outline.Generic(polygon.toPath().asComposePath())
    }
}
