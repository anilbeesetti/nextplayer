package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.common.extensions.round
import dev.anilbeesetti.nextplayer.core.common.extensions.toString
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ConnectedSingleChoiceButtonGroup
import dev.anilbeesetti.nextplayer.core.ui.components.NextSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.rememberSwitchHapticFeedback
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaybackParametersState

@OptIn(UnstableApi::class)
@Composable
fun BoxScope.PlaybackSpeedSelectorView(
    modifier: Modifier = Modifier,
    show: Boolean,
    player: Player,
    onDismiss: () -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val switchHapticFeedback = rememberSwitchHapticFeedback()
    val playbackParametersState = rememberPlaybackParametersState(player = player)

    OverlayView(
        modifier = modifier,
        show = show,
        title = stringResource(R.string.select_playback_speed),
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(state = rememberScrollState())
                .padding(bottom = 24.dp)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val minValue = 0.25f
            val maxValue = 8.0f
            val stepSize = 0.05f
            val steps = ((maxValue - minValue) / stepSize).toInt() - 1
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(
                    onClick = {
                        val newSpeed = (playbackParametersState.speed - stepSize).coerceAtLeast(
                            minimumValue = minValue,
                        )
                        playbackParametersState.setPlaybackSpeed(speed = newSpeed)
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_remove),
                        contentDescription = null,
                    )
                }

                Text(
                    text = playbackParametersState.speed.toString(decimalPlaces = 2),
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(weight = 1f),
                )

                FilledTonalIconButton(
                    onClick = {
                        val newSpeed = (playbackParametersState.speed + stepSize).coerceAtMost(
                            maximumValue = maxValue,
                        )
                        playbackParametersState.setPlaybackSpeed(speed = newSpeed)
                    },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Slider(
                    value = playbackParametersState.speed,
                    valueRange = minValue..maxValue,
                    steps = steps,
                    onValueChange = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playbackParametersState.setPlaybackSpeed(speed = it)
                    },
                    modifier = Modifier.weight(weight = 1f),
                )
                IconButton(onClick = { playbackParametersState.setPlaybackSpeed(speed = 1f) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_reset),
                        contentDescription = null,
                    )
                }
            }
            val presets = listOf(
                0.25f,
                0.5f,
                0.75f,
                1.0f,
                1.25f,
                1.5f,
                1.75f,
                2.0f,
                2.5f,
                3.0f,
                4.0f,
                5.0f,
                6.0f,
                7.0f,
                8.0f,
            )
            BoxWithConstraints {
                val textMeasurer = rememberTextMeasurer()
                val labelStyle = ButtonDefaults.textStyleFor(ToggleButtonDefaults.size.height)
                val widestLabel = presets.maxOf { speed ->
                    textMeasurer.measure(
                        text = "${speed}x",
                        style = labelStyle,
                    ).size.width
                }
                val buttonPadding = 6.dp
                val minWidth = maxOf(
                    48.dp,
                    // Leave room for both sides of the label and for press compression.
                    with(LocalDensity.current) { widestLabel.toDp() } + buttonPadding * 3,
                )
                val gap = ButtonGroupDefaults.ConnectedSpaceBetween
                val columns = ((maxWidth + gap) / (minWidth + gap)).toInt().coerceIn(
                    minimumValue = 1,
                    maximumValue = 5,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.chunked(columns).forEach { speeds ->
                        ConnectedSingleChoiceButtonGroup(
                            options = speeds,
                            selectedOption = playbackParametersState.speed,
                            onSelect = playbackParametersState::setPlaybackSpeed,
                            label = { "${it}x" },
                            contentPadding = PaddingValues(
                                horizontal = buttonPadding,
                                vertical = 8.dp,
                            ),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .clip(shape = RoundedCornerShape(4.dp))
                    .toggleable(
                        value = playbackParametersState.skipSilenceEnabled,
                        onValueChange = {
                            switchHapticFeedback()
                            playbackParametersState.setIsSkipSilenceEnabled(enabled = it)
                        },
                    )
                    .fillMaxWidth()
                    .padding(8.dp)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.skip_silence),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(weight = 1f),
                )
                NextSwitch(
                    checked = playbackParametersState.skipSilenceEnabled,
                    onCheckedChange = null,
                )
            }
        }
    }
}
