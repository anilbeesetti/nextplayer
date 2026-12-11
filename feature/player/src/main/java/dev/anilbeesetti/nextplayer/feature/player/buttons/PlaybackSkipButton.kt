package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls

internal val PlaybackSkipButtonSize = 48.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaybackSkipButton(
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit,
    showEnabledColors: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (LocalUseMaterialYouControls.current) {
        val colors = MaterialTheme.colorScheme
        FilledIconButton(
            modifier = modifier
                .size(PlaybackSkipButtonSize)
                .tvFocusRing(shape = CircleShape),
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.secondaryFixedDim,
                contentColor = colors.onSecondaryFixed,
                disabledContainerColor = if (showEnabledColors) {
                    colors.secondaryFixedDim
                } else {
                    Color.Unspecified
                },
                disabledContentColor = if (showEnabledColors) {
                    colors.onSecondaryFixed
                } else {
                    Color.Unspecified
                },
            ),
            content = content,
        )
    } else {
        PlayerButton(
            modifier = modifier.size(PlaybackSkipButtonSize),
            onClick = onClick,
            enabled = enabled,
            showEnabledColors = showEnabledColors,
        ) { content() }
    }
}
