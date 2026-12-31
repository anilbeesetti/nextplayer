package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath

private val GlyphCorner = CornerRounding(radius = .08f)
private val Seam = CornerRounding.Unrounded

// The play triangle has two overlapping pieces. Each becomes one bar of the pause glyph.
private val LeftGlyph = Morph(
    start = RoundedPolygon(
        vertices = floatArrayOf(
            .32f,
            .20f,
            .56f,
            .35f,
            .56f,
            .65f,
            .32f,
            .80f,
        ),
        perVertexRounding = listOf(
            GlyphCorner,
            Seam,
            Seam,
            GlyphCorner,
        ),
    ),
    end = RoundedPolygon(
        vertices = floatArrayOf(
            .24f,
            .20f,
            .41f,
            .20f,
            .41f,
            .80f,
            .24f,
            .80f,
        ),
        rounding = GlyphCorner,
    ),
)

private val RightGlyph = Morph(
    start = RoundedPolygon(
        vertices = floatArrayOf(
            .54f,
            .34f,
            .79f,
            .48f,
            .79f,
            .52f,
            .54f,
            .66f,
        ),
        perVertexRounding = listOf(
            Seam,
            GlyphCorner,
            GlyphCorner,
            Seam,
        ),
    ),
    end = RoundedPolygon(
        vertices = floatArrayOf(
            .59f,
            .20f,
            .76f,
            .20f,
            .76f,
            .80f,
            .59f,
            .80f,
        ),
        rounding = GlyphCorner,
    ),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaybackPlayPauseIcon(playing: Boolean, label: String, size: Dp) {
    val morphProgress = animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "playback_play_pause_icon",
    )
    val tint = LocalContentColor.current
    val left = remember { android.graphics.Path() }
    val right = remember { android.graphics.Path() }
    val leftPath = remember { left.asComposePath() }
    val rightPath = remember { right.asComposePath() }
    val glyph = remember { Path() }

    Canvas(Modifier.size(size).semantics { contentDescription = label }) {
        val progress = morphProgress.value.coerceIn(
            0f,
            1f,
        )
        LeftGlyph.toPath(
            progress,
            left,
        )
        RightGlyph.toPath(
            progress,
            right,
        )
        glyph.rewind()
        glyph.addPath(leftPath)
        glyph.addPath(rightPath)
        scale(
            this.size.minDimension,
            pivot = Offset.Zero,
        ) {
            drawPath(
                glyph,
                tint,
            )
        }
    }
}
