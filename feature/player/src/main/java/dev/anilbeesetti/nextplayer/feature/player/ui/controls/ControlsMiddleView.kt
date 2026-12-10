package dev.anilbeesetti.nextplayer.feature.player.ui.controls

import androidx.annotation.OptIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import dev.anilbeesetti.nextplayer.feature.player.buttons.NextButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayPauseButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PreviousButton
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import kotlinx.coroutines.delay

private enum class TransportButton { PREVIOUS, PLAY_PAUSE, NEXT }

private const val TransportReleaseDelayMillis = 220L
private val TransportWidthAnimation = tween<Dp>(
    durationMillis = 240,
    easing = FastOutSlowInEasing,
)

@OptIn(UnstableApi::class)
@Composable
fun ControlsMiddleView(
    modifier: Modifier = Modifier,
    player: Player?,
    showPlayPause: Boolean = true,
    buttonSpacing: Dp = 40.dp,
) {
    val playPauseFocusRequester = remember { FocusRequester() }
    val useMaterialYou = LocalUseMaterialYouControls.current
    var activeButton by remember(useMaterialYou) { mutableStateOf<TransportButton?>(null) }
    var activationCount by remember(useMaterialYou) { mutableIntStateOf(0) }
    fun activate(button: TransportButton) {
        if (useMaterialYou) {
            activeButton = button
            activationCount++
        }
    }
    LaunchedEffect(activationCount) {
        if (activeButton == null) return@LaunchedEffect
        delay(TransportReleaseDelayMillis)
        activeButton = null
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .focusProperties {
                onEnter = {
                    if (showPlayPause) playPauseFocusRequester.requestFocus()
                }
            }
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(
            buttonSpacing,
            alignment = Alignment.CenterHorizontally,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PreviousButton(
            player = player,
            modifier = transportWidth(
                TransportButton.PREVIOUS,
                activeButton,
                useMaterialYou,
            ),
            onActivate = { activate(TransportButton.PREVIOUS) },
        )
        PlayPauseButton(
            player = player,
            modifier = transportWidth(
                TransportButton.PLAY_PAUSE,
                activeButton,
                useMaterialYou,
            )
                .focusRequester(focusRequester = playPauseFocusRequester),
            visible = showPlayPause,
            onActivate = { activate(TransportButton.PLAY_PAUSE) },
        )
        NextButton(
            player = player,
            modifier = transportWidth(
                TransportButton.NEXT,
                activeButton,
                useMaterialYou,
            ),
            onActivate = { activate(TransportButton.NEXT) },
        )
    }
}

@Composable
private fun transportWidth(
    button: TransportButton,
    active: TransportButton?,
    useMaterialYou: Boolean,
): Modifier {
    if (!useMaterialYou) return Modifier
    val isPlayPause = button == TransportButton.PLAY_PAUSE
    // Each configuration totals 208 dp so the group stays centered during activation.
    val target = when (active) {
        null -> if (isPlayPause) 88.dp else 60.dp
        button -> if (isPlayPause) 104.dp else 80.dp
        else -> if (isPlayPause) 76.dp else 52.dp
    }
    val width by animateDpAsState(
        targetValue = target,
        animationSpec = TransportWidthAnimation,
        label = "Transport button width",
    )
    return Modifier.width(width)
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
