package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import dev.anilbeesetti.nextplayer.core.ui.R

private val LocalDurationShimmer = staticCompositionLocalOf<State<Float>?> { null }

@Composable
internal fun WithDurationShimmer(enabled: Boolean, content: @Composable () -> Unit) {
    val progress = if (enabled) {
        rememberInfiniteTransition(label = "Duration shimmer").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(
                    durationMillis = 1_100,
                    easing = LinearEasing,
                ),
            ),
            label = "Highlight position",
        )
    } else {
        null
    }
    CompositionLocalProvider(
        LocalDurationShimmer provides progress,
        content = content,
    )
}

@Composable
internal fun DurationChip(text: String, isLoading: Boolean, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.extraSmall
    val loadingModifier = if (isLoading) {
        val progress = LocalDurationShimmer.current
        val loadingLabel = stringResource(R.string.loading_duration)
        Modifier
            .clearAndSetSemantics { contentDescription = loadingLabel }
            .clip(shape)
            .drawWithCache {
                val bandWidth = size.width * 0.8f
                val highlight = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.25f),
                        Color.Transparent,
                    ),
                    endX = bandWidth,
                )
                onDrawWithContent {
                    drawContent()
                    val position = progress?.value ?: 0.5f
                    translate(left = (size.width + bandWidth) * position - bandWidth) {
                        drawRect(
                            brush = highlight,
                            size = Size(
                                bandWidth,
                                size.height,
                            ),
                        )
                    }
                }
            }
    } else {
        Modifier
    }

    InfoChip(
        text = if (isLoading) "00:00" else text,
        modifier = modifier.then(loadingModifier),
        backgroundColor = Color.Black.copy(alpha = 0.6f),
        contentColor = if (isLoading) Color.Transparent else Color.White,
        shape = shape,
    )
}
