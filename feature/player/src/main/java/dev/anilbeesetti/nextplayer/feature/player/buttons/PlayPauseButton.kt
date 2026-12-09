package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.annotation.OptIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import dev.anilbeesetti.nextplayer.core.ui.R as coreUiR
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayPauseButton(modifier: Modifier = Modifier, player: Player?) {
    val state = rememberPlayPauseButtonState(player = player)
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
    val buttonModifier = modifier.size(64.dp)
    if (LocalUseMaterialYouControls.current) {
        val interactionSource = remember { MutableInteractionSource() }
        val colors = MaterialTheme.colorScheme
        FilledIconToggleButton(
            modifier = buttonModifier
                .playbackButtonBounce(interactionSource)
                .tvFocusRing(),
            checked = !state.showPlay,
            onCheckedChange = { state.onClick() },
            enabled = state.isEnabled,
            shapes = IconButtonDefaults.toggleableShapes(),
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
            modifier = buttonModifier,
            enabled = state.isEnabled,
            onClick = state::onClick,
        ) { content() }
    }
}
