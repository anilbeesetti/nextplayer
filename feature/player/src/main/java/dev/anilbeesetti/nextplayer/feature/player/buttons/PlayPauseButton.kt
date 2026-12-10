package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.core.ui.components.SmoothRoundedRectangleShape
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.CenterControlEnter
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.CenterControlExit

private val PlayPauseHeight = 64.dp
private val MaterialPlayPauseWidth = 88.dp

@OptIn(UnstableApi::class)
@Composable
fun PlayPauseButton(modifier: Modifier = Modifier, player: Player?, visible: Boolean = true) {
    val useMaterialYou = LocalUseMaterialYouControls.current
    val restingWidth = if (useMaterialYou) MaterialPlayPauseWidth else PlayPauseHeight
    Box(
        modifier = modifier.size(
            width = restingWidth,
            height = PlayPauseHeight,
        ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = CenterControlEnter,
            exit = CenterControlExit,
            modifier = if (visible) {
                Modifier
            } else {
                Modifier.clearAndSetSemantics { hideFromAccessibility() }
            },
        ) {
            PlayPauseControl(
                player = player,
                interactive = visible,
                useMaterialYou = useMaterialYou,
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayPauseControl(player: Player?, interactive: Boolean, useMaterialYou: Boolean) {
    val state = rememberPlayPauseButtonState(player = player)
    val canActivate by rememberUpdatedState(interactive)
    val focusModifier = Modifier.focusProperties { canFocus = interactive }
    val icon = when (state.showPlay) {
        true -> painterResource(coreUiR.drawable.ic_play)
        false -> painterResource(coreUiR.drawable.ic_pause)
    }
    val contentDescription = stringResource(coreUiR.string.play_pause)
    val content: @Composable () -> Unit = {
        Icon(
            painter = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(48.dp),
        )
    }
    if (useMaterialYou) {
        val interactionSource = remember { MutableInteractionSource() }
        val colors = MaterialTheme.colorScheme
        val cornerRadius by animateDpAsState(
            targetValue = PlayPauseHeight * if (state.showPlay) 0.5f else 0.325f,
            animationSpec = tween(
                durationMillis = 220,
                easing = FastOutSlowInEasing,
            ),
            label = "Play pause corner radius",
        )
        val shape = SmoothRoundedRectangleShape(cornerRadius)
        val width = remember {
            Animatable(
                MaterialPlayPauseWidth,
                Dp.VectorConverter,
            )
        }
        var activationCount by remember { mutableIntStateOf(0) }
        LaunchedEffect(activationCount) {
            if (activationCount == 0) return@LaunchedEffect
            width.animateTo(
                targetValue = MaterialPlayPauseWidth + 24.dp,
                animationSpec = tween(
                    durationMillis = 200,
                    easing = FastOutSlowInEasing,
                ),
            )
            width.animateTo(
                targetValue = MaterialPlayPauseWidth,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            )
        }
        FilledIconToggleButton(
            modifier = focusModifier
                .requiredWidth(width.value)
                .size(PlayPauseHeight)
                .playbackButtonBounce(interactionSource)
                .tvFocusRing(shape = shape),
            checked = !state.showPlay,
            onCheckedChange = {
                if (canActivate) {
                    activationCount++
                    state.onClick()
                }
            },
            enabled = state.isEnabled,
            shape = shape,
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = colors.tertiaryFixedDim,
                contentColor = colors.onTertiaryFixed,
                checkedContainerColor = colors.tertiaryFixedDim,
                checkedContentColor = colors.onTertiaryFixed,
            ),
            interactionSource = interactionSource,
            content = content,
        )
    } else {
        PlayerButton(
            modifier = focusModifier.size(PlayPauseHeight),
            enabled = state.isEnabled,
            onClick = { if (canActivate) state.onClick() },
        ) { content() }
    }
}
