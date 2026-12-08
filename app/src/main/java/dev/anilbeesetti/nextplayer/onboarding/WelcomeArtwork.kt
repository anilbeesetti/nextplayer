package dev.anilbeesetti.nextplayer.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser

@Composable
internal fun WelcomeArtwork() {
    val colors = MaterialTheme.colorScheme
    Canvas(
        modifier = Modifier.fillMaxWidth().aspectRatio(360f / 224f),
    ) {
        scale(
            size.width / 360f,
            pivot = Offset.Zero,
        ) {
            drawRoundRect(
                color = colors.secondaryContainer,
                topLeft = Offset(
                    173f,
                    48f,
                ),
                size = Size(
                    153f,
                    101f,
                ),
                cornerRadius = CornerRadius(16f),
            )
            drawRoundRect(
                color = colors.primaryContainer,
                topLeft = Offset(
                    184f,
                    57f,
                ),
                size = Size(
                    131f,
                    75f,
                ),
                cornerRadius = CornerRadius(10f),
            )
            drawCircle(
                color = colors.primary,
                radius = 18f,
                center = Offset(
                    250f,
                    94f,
                ),
            )
            drawPath(
                PlayTriangle,
                colors.onPrimary,
            )
            drawRoundRect(
                color = colors.onSecondaryContainer.copy(alpha = 0.32f),
                topLeft = Offset(
                    187f,
                    138f,
                ),
                size = Size(
                    124f,
                    3f,
                ),
                cornerRadius = CornerRadius(2f),
            )
            drawRoundRect(
                color = colors.primary,
                topLeft = Offset(
                    187f,
                    138f,
                ),
                size = Size(
                    53f,
                    3f,
                ),
                cornerRadius = CornerRadius(2f),
            )
            drawCircle(
                color = colors.primary,
                radius = 4f,
                center = Offset(
                    240f,
                    139.5f,
                ),
            )

            drawRoundRect(
                color = colors.tertiaryContainer,
                topLeft = Offset(
                    275f,
                    158f,
                ),
                size = Size(
                    60f,
                    33f,
                ),
                cornerRadius = CornerRadius(11f),
            )
            drawLine(
                color = colors.onTertiaryContainer,
                start = Offset(
                    288f,
                    171f,
                ),
                end = Offset(
                    323f,
                    171f,
                ),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = colors.onTertiaryContainer,
                start = Offset(
                    298f,
                    179f,
                ),
                end = Offset(
                    323f,
                    179f,
                ),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )

            drawWelcomeViewer(colors)
            drawPath(
                Sparkles,
                colors.tertiary,
            )
            drawPath(
                path = Wave,
                color = colors.primary,
                style = Stroke(
                    width = 4f,
                    cap = StrokeCap.Round,
                ),
            )
        }
    }
}

private val PlayTriangle = PathParser().parsePathString(
    "M246 85 Q244 84 244 87 V101 Q244 104 246 103 L258 96 Q261 94 258 92 Z",
).toPath()

private val Sparkles = PathParser().parsePathString(
    "M154 43 Q154 34 145 34 Q154 34 154 25 Q154 34 163 34 Q154 34 154 43 Z " +
        "M308 36 Q308 25 297 25 Q308 25 308 14 Q308 25 319 25 Q308 25 308 36 Z",
).toPath()

private val Wave = PathParser().parsePathString(
    "M12 205 Q24 215 36 205 T60 205 T84 205 T108 205 T132 205 T156 205 T180 205 " +
        "T204 205 T228 205 T252 205 T276 205 T300 205 T324 205 T348 205",
).toPath()
