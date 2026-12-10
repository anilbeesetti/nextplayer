package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaybackSkipButton(
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (LocalUseMaterialYouControls.current) {
        val interactionSource = remember { MutableInteractionSource() }
        val colors = MaterialTheme.colorScheme
        FilledIconButton(
            modifier = modifier
                .size(
                    width = 60.dp,
                    height = 48.dp,
                )
                .playbackButtonBounce(interactionSource)
                .tvFocusRing(shape = CircleShape),
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.secondaryFixedDim,
                contentColor = colors.onSecondaryFixed,
            ),
            interactionSource = interactionSource,
            content = content,
        )
    } else {
        PlayerButton(
            modifier = modifier.size(48.dp),
            onClick = onClick,
            enabled = enabled,
        ) { content() }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun Modifier.playbackButtonBounce(interactionSource: MutableInteractionSource): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "Playback button scale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
