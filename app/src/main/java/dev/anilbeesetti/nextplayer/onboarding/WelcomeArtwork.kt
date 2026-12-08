package dev.anilbeesetti.nextplayer.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun WelcomeArtwork() {
    val colors = MaterialTheme.colorScheme
    val wave = remember { Path() }
    val wavePhase = rememberInfiniteTransition(label = "Welcome wave").animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 2_000,
                easing = LinearEasing,
            ),
        ),
        label = "Wave phase",
    )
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
            val phase = wavePhase.value
            val frequency = 7.6f * 2f * PI.toFloat()
            wave.reset()
            wave.moveTo(
                x = 12f,
                y = 205f + 5f * sin(phase),
            )
            for (sample in 1..192) {
                val fraction = sample / 192f
                wave.lineTo(
                    x = 12f + 336f * fraction,
                    y = 205f + 5f * sin(frequency * fraction + phase),
                )
            }
            drawPath(
                path = wave,
                color = colors.primary,
                alpha = 0.95f,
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
