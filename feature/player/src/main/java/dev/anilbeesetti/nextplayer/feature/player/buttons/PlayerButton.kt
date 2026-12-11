package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls

val PlayerButtonBlackAlpha = Color.Black.copy(alpha = 0.3f)
internal const val ActiveClassicPlayerButtonAlpha = 0.6f

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerButton(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    containerColor: Color = Color.Transparent,
    contentPadding: PaddingValues = PaddingValues(8.dp),
    active: Boolean = false,
    keepPillShape: Boolean = false,
    materialYouColors: IconButtonColors? = null,
    useBottomRowStyle: Boolean = false,
    showEnabledColors: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val useMaterialYou = LocalUseMaterialYouControls.current
    val interactionSource = remember { MutableInteractionSource() }
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val group = LocalPlayerButtonGroup.current

    val colors = if (useMaterialYou) {
        if (active) {
            group?.materialColors(active = true)
                ?: PlayerButtonGroup.TIMELINE.materialColors(active = true)
        } else {
            materialYouColors ?: group?.materialColors()
                ?: IconButtonDefaults.filledTonalIconButtonColors()
        }
    } else {
        IconButtonDefaults.iconButtonColors(
            contentColor = Color.White,
            disabledContentColor = Color.White.copy(alpha = 0.38f),
            containerColor = when {
                group == PlayerButtonGroup.TITLE -> Color.Transparent

                !useBottomRowStyle -> containerColor

                active -> MaterialTheme.colorScheme.primary.copy(
                    alpha = ActiveClassicPlayerButtonAlpha,
                )

                else -> PlayerButtonBlackAlpha
            },
            disabledContainerColor = if (useBottomRowStyle && group != PlayerButtonGroup.TITLE) {
                PlayerButtonBlackAlpha
            } else {
                Color.Transparent
            },
        )
    }

    val shape = if (useMaterialYou && !keepPillShape) {
        val pressed by interactionSource.collectIsPressedAsState()
        val corners by animateIntAsState(
            targetValue = when {
                pressed -> 20
                active -> 32
                else -> 50
            },
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "Player button corners",
        )
        RoundedCornerShape(
            percent = corners.coerceIn(
                0,
                50,
            ),
        )
    } else {
        CircleShape
    }
    val styledModifier = if (useMaterialYou) {
        modifier.playbackButtonBounce(interactionSource)
    } else {
        modifier
    }

    val rippleConfiguration = if (useMaterialYou) {
        LocalRippleConfiguration.current
    } else {
        RippleConfiguration(
            color = Color.White,
            rippleAlpha = RippleAlpha(
                pressedAlpha = 0.5f,
                focusedAlpha = 0.5f,
                draggedAlpha = 0.5f,
                hoveredAlpha = 0.5f,
            ),
        )
    }

    val useEnabledColors = enabled || showEnabledColors
    CompositionLocalProvider(
        LocalContentColor provides if (useEnabledColors) {
            colors.contentColor
        } else {
            colors.disabledContentColor
        },
        LocalRippleConfiguration provides rippleConfiguration,
    ) {
        Box(
            modifier = styledModifier
                .clip(shape = shape)
                .background(
                    color = if (useEnabledColors) {
                        colors.containerColor
                    } else {
                        colors.disabledContainerColor
                    },
                )
                .combinedClickable(
                    interactionSource = interactionSource,
                    enabled = enabled,
                    onLongClick = onLongClick,
                    onClick = onClick,
                )
                .padding(paddingValues = contentPadding)
                .tvFocusRing(
                    isTv = isTv,
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Modifier.playbackButtonBounce(interactionSource: MutableInteractionSource): Modifier {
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
