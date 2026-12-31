package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.annotation.OptIn
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.buttons.NextButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayPauseButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PreviousButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.SkipBackButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.SkipForwardButton
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer

/** The width of the buttons and the gaps between them, at their normal size. */
internal fun playbackButtonsWidth(showSkip: Boolean, showPreviousNext: Boolean): Dp {
    var width = 64.dp
    if (showSkip) {
        width += (
            52.dp + playbackButtonSpacing(
                showSkip,
                showPreviousNext,
            )
            ) * 2
    }
    if (showPreviousNext) {
        width += (
            48.dp + playbackButtonSpacing(
                showSkip,
                showPreviousNext,
            )
            ) * 2
    }
    return width
}

// Five buttons have to fit on a narrow portrait screen.
private fun playbackButtonSpacing(showSkip: Boolean, showPreviousNext: Boolean): Dp =
    if (showSkip && showPreviousNext) 12.dp else 40.dp

@OptIn(UnstableApi::class)
@Composable
fun ControlsMiddleView(
    modifier: Modifier = Modifier,
    player: Player?,
    skipSeconds: Int? = null,
    showPreviousNext: Boolean = true,
) {
    val playPauseFocusRequester = remember { FocusRequester() }
    Row(
        modifier = modifier
            .focusProperties { onEnter = { playPauseFocusRequester.requestFocus() } }
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(
            playbackButtonSpacing(
                showSkip = skipSeconds != null,
                showPreviousNext = showPreviousNext,
            ),
            alignment = Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Skip buttons are used more often than previous and next, so they are on the outside.
        if (skipSeconds != null) {
            SkipBackButton(
                player = player,
                seconds = skipSeconds,
            )
        }
        if (showPreviousNext) {
            PreviousButton(player = player)
        }
        PlayPauseButton(
            player = player,
            modifier = Modifier.focusRequester(focusRequester = playPauseFocusRequester),
        )
        if (showPreviousNext) {
            NextButton(player = player)
        }
        if (skipSeconds != null) {
            SkipForwardButton(
                player = player,
                seconds = skipSeconds,
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Preview
@Composable
private fun ControlsMiddleViewPreview() {
    NextPlayerTheme(darkTheme = true) {
        Surface {
            ControlsMiddleView(
                player = rememberPreviewPlayer(),
            )
        }
    }
}
