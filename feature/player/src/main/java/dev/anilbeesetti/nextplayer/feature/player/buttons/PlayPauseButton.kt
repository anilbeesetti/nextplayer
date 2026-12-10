package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.annotation.OptIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.CenterControlVisibility

private val PlayPauseSize = 64.dp

@OptIn(UnstableApi::class)
@Composable
fun PlayPauseButton(
    modifier: Modifier = Modifier,
    player: Player?,
    visible: Boolean = true,
    onActivate: () -> Unit = {},
) {
    val useMaterialYou = LocalUseMaterialYouControls.current
    Box(
        modifier = modifier.size(PlayPauseSize),
        contentAlignment = Alignment.Center,
    ) {
        CenterControlVisibility(
            visible = visible,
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
                onActivate = onActivate,
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayPauseControl(
    player: Player?,
    interactive: Boolean,
    useMaterialYou: Boolean,
    onActivate: () -> Unit,
) {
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
        FilledIconToggleButton(
            modifier = focusModifier
                .size(PlayPauseSize)
                .playbackButtonBounce(interactionSource)
                .tvFocusRing(shape = CircleShape),
            checked = !state.showPlay,
            onCheckedChange = {
                if (canActivate) {
                    onActivate()
                    state.onClick()
                }
            },
            enabled = state.isEnabled,
            shape = CircleShape,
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
            modifier = focusModifier.size(PlayPauseSize),
            enabled = state.isEnabled,
            onClick = { if (canActivate) state.onClick() },
        ) { content() }
    }
}
