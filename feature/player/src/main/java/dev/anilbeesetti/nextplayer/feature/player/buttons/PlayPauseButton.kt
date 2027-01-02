package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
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
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.LocalPlayerControlBackground
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.CenterControlVisibility
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.LocalPlayerPreviewWidth

internal val PlayPauseSize = 64.dp
internal val PlayPauseIconInset = 8.dp

@OptIn(UnstableApi::class)
@Composable
fun PlayPauseButton(
    modifier: Modifier = Modifier,
    player: Player?,
    visible: Boolean = true,
    size: Dp = PlayPauseSize,
) {
    val useMaterialYou = LocalPlayerControlBackground.current.isMaterial
    Box(
        modifier = modifier.size(size),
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
                size = size,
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
    size: Dp,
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
            modifier = Modifier.size(size - PlayPauseIconInset * 2),
        )
    }
    if (useMaterialYou && LocalPlayerPreviewWidth.current == null) {
        val colors = playbackTransportColors(playPause = true)
        FilledIconToggleButton(
            modifier = focusModifier
                .size(size)
                .tvFocusRing(shape = CircleShape),
            checked = !state.showPlay,
            onCheckedChange = {
                if (canActivate) {
                    state.onClick()
                }
            },
            enabled = state.isEnabled,
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = colors.containerColor,
                contentColor = colors.contentColor,
                checkedContainerColor = colors.containerColor,
                checkedContentColor = colors.contentColor,
            ),
            content = content,
        )
    } else {
        PlayerButton(
            modifier = focusModifier.size(size),
            enabled = state.isEnabled,
            onClick = { if (canActivate) state.onClick() },
            contentPadding = PaddingValues(if (useMaterialYou) 0.dp else 8.dp),
            keepPillShape = true,
            materialYouColors = if (useMaterialYou) {
                playbackTransportColors(
                    playPause = true,
                )
            } else {
                null
            },
        ) { content() }
    }
}
