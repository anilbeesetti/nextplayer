package dev.anilbeesetti.nextplayer.core.ui.components

import android.graphics.Matrix
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.graphics.shapes.transformed
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistIconColor
import dev.anilbeesetti.nextplayer.core.model.PlaylistIconShape

@Composable
internal fun PlaylistIconArtwork(artwork: PlaylistArtwork.Icon, modifier: Modifier = Modifier) {
    val shape = remember(artwork) { artwork.coverShape() }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(shape)
            .background(artwork.color.background(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = artwork.icon.imageVector,
            contentDescription = null,
            tint = artwork.color.foreground(colors),
            modifier = Modifier.fillMaxSize(
                if (artwork.shape == PlaylistIconShape.STAR) 0.30f * artwork.starScale else 0.48f,
            ),
        )
    }
}

internal fun PlaylistArtwork.Icon.coverShape(): Shape {
    val polygon = when (shape) {
        PlaylistIconShape.CIRCLE -> RoundedPolygon.circle()

        PlaylistIconShape.ROUNDED_RECTANGLE -> RoundedPolygon.rectangle(
            rounding = CornerRounding(
                radius = cornerRadius.coerceIn(
                    0f,
                    50f,
                ) / 90f,
                smoothing = smoothness.coerceIn(
                    0f,
                    1f,
                ),
            ),
        )

        PlaylistIconShape.ROTATED_PILL -> RoundedPolygon.rectangle(
            width = 0.9f,
            height = 1.8f,
            rounding = CornerRounding(0.45f),
        )

        PlaylistIconShape.STAR -> RoundedPolygon.star(
            numVerticesPerRadius = starSides.coerceIn(
                3,
                20,
            ),
            radius = 0.66f,
            innerRadius = 0.40f,
            rounding = CornerRounding(
                starCurve.coerceIn(
                    0f,
                    0.5f,
                ),
            ),
        )
    }
    val rotation = when (shape) {
        PlaylistIconShape.ROTATED_PILL -> 45f
        PlaylistIconShape.STAR -> starRotation
        else -> 0f
    }
    val scale = if (shape == PlaylistIconShape.STAR) {
        starScale.coerceIn(
            0.5f,
            1.5f,
        )
    } else {
        1f
    }
    return GenericShape { size, _ ->
        val matrix = Matrix().apply {
            setRotate(rotation)
            postScale(
                size.width * scale / 2f,
                size.height * scale / 2f,
            )
            postTranslate(
                size.width / 2f,
                size.height / 2f,
            )
        }
        addPath(polygon.transformed(matrix).toPath().asComposePath())
    }
}

internal fun PlaylistIconColor.background(colors: ColorScheme): Color = when (this) {
    PlaylistIconColor.PRIMARY -> colors.primary
    PlaylistIconColor.PRIMARY_CONTAINER -> colors.primaryContainer
    PlaylistIconColor.SECONDARY -> colors.secondary
    PlaylistIconColor.SECONDARY_CONTAINER -> colors.secondaryContainer
    PlaylistIconColor.TERTIARY -> colors.tertiary
    PlaylistIconColor.TERTIARY_CONTAINER -> colors.tertiaryContainer
    PlaylistIconColor.ERROR -> colors.error
    PlaylistIconColor.ERROR_CONTAINER -> colors.errorContainer
    PlaylistIconColor.SURFACE -> colors.surfaceContainerHigh
    PlaylistIconColor.INVERSE_SURFACE -> colors.inverseSurface
}

private fun PlaylistIconColor.foreground(colors: ColorScheme): Color = when (this) {
    PlaylistIconColor.PRIMARY -> colors.onPrimary
    PlaylistIconColor.PRIMARY_CONTAINER -> colors.onPrimaryContainer
    PlaylistIconColor.SECONDARY -> colors.onSecondary
    PlaylistIconColor.SECONDARY_CONTAINER -> colors.onSecondaryContainer
    PlaylistIconColor.TERTIARY -> colors.onTertiary
    PlaylistIconColor.TERTIARY_CONTAINER -> colors.onTertiaryContainer
    PlaylistIconColor.ERROR -> colors.onError
    PlaylistIconColor.ERROR_CONTAINER -> colors.onErrorContainer
    PlaylistIconColor.SURFACE -> colors.onSurface
    PlaylistIconColor.INVERSE_SURFACE -> colors.inverseOnSurface
}
