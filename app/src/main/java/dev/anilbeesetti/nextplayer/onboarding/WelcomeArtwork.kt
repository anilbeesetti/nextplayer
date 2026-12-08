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

            drawPath(
                Trousers,
                colors.secondary,
            )
            drawPath(
                Sweater,
                colors.primaryContainer,
            )
            drawPath(
                FaceAndHand,
                colors.tertiary,
            )
            drawPath(
                Hair,
                colors.primary,
            )
            drawPath(
                Sleeve,
                colors.onPrimaryContainer.copy(alpha = 0.75f),
            )
            drawRoundRect(
                color = colors.secondary,
                topLeft = Offset(
                    151f,
                    116f,
                ),
                size = Size(
                    24f,
                    9f,
                ),
                cornerRadius = CornerRadius(4f),
            )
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

private val Trousers = PathParser().parsePathString(
    "M66 153 Q87 148 101 152 L130 162 Q138 166 142 175 L154 197 H131 L114 178 L91 184 " +
        "L104 197 H57 Q45 196 48 185 Z",
).toPath()

private val Sweater = PathParser().parsePathString(
    "M82 89 Q98 86 109 100 L124 132 L145 121 L154 136 L124 153 Q113 158 107 149 " +
        "L99 138 L97 164 Q78 174 49 164 Q50 127 65 103 Q71 93 82 89 Z",
).toPath()

private val FaceAndHand = PathParser().parsePathString(
    "M81 65 Q80 48 97 48 Q115 48 118 63 L123 74 Q124 78 119 79 L115 79 Q116 92 105 94 " +
        "L98 92 L97 106 L79 97 L84 84 Z " +
        "M142 123 L149 114 Q154 107 159 111 Q161 113 157 118 L169 119 Q173 121 170 125 " +
        "L161 135 Q157 140 152 137 Z",
).toPath()

private val Hair = PathParser().parsePathString(
    "M83 89 Q69 84 69 67 Q69 44 90 42 Q108 36 118 49 Q126 60 115 65 Q106 65 101 59 " +
        "Q98 70 92 73 Q84 67 83 75 Q82 81 89 81 L88 90 Z",
).toPath()

private val Sleeve = PathParser().parsePathString(
    "M75 122 Q73 118 71 122 Q64 135 67 143 L79 157 Q83 159 86 156 L90 152 " +
        "Q92 149 89 148 L85 151 L73 139 Q72 134 75 122 Z",
).toPath()

private val Sparkles = PathParser().parsePathString(
    "M154 43 Q154 34 145 34 Q154 34 154 25 Q154 34 163 34 Q154 34 154 43 Z " +
        "M308 36 Q308 25 297 25 Q308 25 308 14 Q308 25 319 25 Q308 25 308 36 Z",
).toPath()

private val Wave = PathParser().parsePathString(
    "M12 205 Q24 215 36 205 T60 205 T84 205 T108 205 T132 205 T156 205 T180 205 " +
        "T204 205 T228 205 T252 205 T276 205 T300 205 T324 205 T348 205",
).toPath()
