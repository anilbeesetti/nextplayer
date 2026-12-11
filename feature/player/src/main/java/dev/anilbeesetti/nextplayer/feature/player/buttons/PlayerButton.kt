package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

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
    content: @Composable BoxScope.() -> Unit,
) {
    val useMaterialYou = LocalUseMaterialYouControls.current
    val interactionSource = remember { MutableInteractionSource() }
    val viewConfiguration = LocalViewConfiguration.current
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }

    if (onLongClick != null) {
        val latestClick by rememberUpdatedState(onClick)
        val latestLongClick by rememberUpdatedState(onLongClick)
        LaunchedEffect(key1 = interactionSource) {
            var isLongPressClicked = false
            interactionSource.interactions.collectLatest { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        isLongPressClicked = false
                        delay(viewConfiguration.longPressTimeoutMillis.milliseconds)
                        isLongPressClicked = true
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestLongClick()
                    }

                    is PressInteraction.Release -> {
                        if (!isLongPressClicked) {
                            latestClick()
                        }
                    }
                }
            }
        }
    }

    val colors = if (useMaterialYou) {
        val group = LocalPlayerButtonGroup.current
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
                !useBottomRowStyle -> containerColor

                active -> MaterialTheme.colorScheme.primary.copy(
                    alpha = ActiveClassicPlayerButtonAlpha,
                )

                else -> PlayerButtonBlackAlpha
            },
            disabledContainerColor = if (useBottomRowStyle) {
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

    CompositionLocalProvider(
        LocalContentColor provides if (enabled) {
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
                    color = if (enabled) colors.containerColor else colors.disabledContainerColor,
                )
                .clickable(
                    interactionSource = interactionSource,
                    enabled = enabled,
                    onClick = if (onLongClick == null) onClick else ({}),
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
