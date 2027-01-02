package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.LocalPlayerControlBackground
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.LocalPlayerPreviewWidth

internal val PlaybackSkipButtonSize = 48.dp
internal val PlaybackSkipIconSize = 28.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaybackSkipButton(
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val useMaterialYou = LocalPlayerControlBackground.current.isMaterial
    if (useMaterialYou && LocalPlayerPreviewWidth.current == null) {
        FilledIconButton(
            modifier = modifier
                .size(PlaybackSkipButtonSize)
                .tvFocusRing(shape = CircleShape),
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            colors = playbackTransportColors(playPause = false),
            content = content,
        )
    } else {
        PlayerButton(
            modifier = modifier.size(PlaybackSkipButtonSize),
            onClick = onClick,
            enabled = enabled,
            contentPadding = PaddingValues(if (useMaterialYou) 0.dp else 8.dp),
            keepPillShape = true,
            materialYouColors = if (useMaterialYou) {
                playbackTransportColors(
                    playPause = false,
                )
            } else {
                null
            },
        ) { content() }
    }
}
