package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.extensions.getName
import dev.anilbeesetti.nextplayer.feature.player.state.DEFAULT_SUBTITLE_DELAY_MILLISECONDS
import dev.anilbeesetti.nextplayer.feature.player.state.DEFAULT_SUBTITLE_SPEED
import dev.anilbeesetti.nextplayer.feature.player.state.SubtitleOptionsEvent
import dev.anilbeesetti.nextplayer.feature.player.state.rememberSubtitleOptionsState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberTracksState
import java.util.Locale
import kotlin.math.roundToLong
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun BoxScope.SubtitleSelectorView(
    modifier: Modifier = Modifier,
    show: Boolean,
    player: Player,
    onSelectSubtitleClick: () -> Unit,
    onEvent: (SubtitleOptionsEvent) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val subtitleTracksState = rememberTracksState(
        player = player,
        C.TRACK_TYPE_TEXT,
    )
    val subtitleOptionsState = rememberSubtitleOptionsState(
        player = player,
        onEvent = onEvent,
    )

    OverlayView(
        modifier = modifier.widthIn(min = 320.dp),
        show = show,
        title = stringResource(R.string.subtitle),
        titleAction = {
            AddLocalTrackButton(descriptionRes = R.string.open_subtitle) {
                onSelectSubtitleClick()
                onDismiss()
            }
        },
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(state = rememberScrollState())
                .padding(bottom = 24.dp)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val tracks = subtitleTracksState.tracks
                tracks.forEachIndexed { index, track ->
                    TrackSelectorRow(
                        text = track.mediaTrackGroup.getName(
                            C.TRACK_TYPE_TEXT,
                            index = index,
                        ),
                        selected = track.isSelected,
                        isFirstItem = index == 0,
                        onClick = {
                            subtitleTracksState.switchTrack(index = index)
                            onDismiss()
                        },
                    )
                }
                TrackSelectorRow(
                    text = stringResource(R.string.disable),
                    selected = tracks.none { it.isSelected },
                    isFirstItem = tracks.isEmpty(),
                    isLastItem = true,
                    onClick = {
                        subtitleTracksState.switchTrack(index = -1)
                        onDismiss()
                    },
                )
            }
            DelayInput(
                value = subtitleOptionsState.delayMilliseconds,
                enabled = subtitleOptionsState.isTimingReady,
                onValueChange = { subtitleOptionsState.setDelay(delayMillis = it) },
                onStep = subtitleOptionsState::stepDelay,
                onStepFinished = subtitleOptionsState::finishDelayAdjustment,
            )
            SpeedInput(
                value = subtitleOptionsState.speedMultiplier,
                enabled = subtitleOptionsState.isTimingReady,
                onValueChange = { subtitleOptionsState.setSpeed(speed = it) },
                onStep = subtitleOptionsState::stepSpeed,
                onStepFinished = subtitleOptionsState::finishSpeedAdjustment,
            )
        }
    }
}

@Composable
private fun DelayInput(
    value: Long,
    enabled: Boolean,
    onValueChange: (Long) -> Unit,
    onStep: (Long) -> Unit,
    onStepFinished: () -> Unit,
) {
    var valueString by remember {
        mutableStateOf(value = if (value == 0L) "0" else "%.2f".format(value / 1000.0))
    }

    LaunchedEffect(key1 = value) {
        val currentValue = valueString.toDoubleOrNull() ?: 0.0
        if (currentValue == (value / 1000.0)) return@LaunchedEffect
        valueString = if (value == 0L) "0" else "%.2f".format(value / 1000.0)
    }

    NumberChooserInput(
        title = stringResource(R.string.delay),
        value = valueString,
        enabled = enabled,
        suffix = { Text(text = "sec") },
        onValueChange = { newValue ->
            if (newValue.isBlank()) {
                valueString = ""
                onValueChange(0)
                return@NumberChooserInput
            }

            val cleanedValue = newValue.trimStart()

            if (cleanedValue == "-" || cleanedValue == ".") {
                valueString = cleanedValue
                return@NumberChooserInput
            }

            val decimalPattern = "^-?\\d*\\.?\\d{0,2}$".toRegex()
            if (!cleanedValue.matches(regex = decimalPattern)) {
                return@NumberChooserInput
            }

            valueString = cleanedValue

            runCatching {
                val doubleValue = cleanedValue.toDoubleOrNull() ?: 0.0
                val milliseconds = (doubleValue * 1000).roundToLong()
                onValueChange(milliseconds)
            }
        },
        onIncrement = { onStep(100) },
        onDecrement = { onStep(-100) },
        onStepFinished = onStepFinished,
        resetLabel = stringResource(R.string.reset_subtitle_delay),
        onReset = {
            valueString = "0"
            onValueChange(DEFAULT_SUBTITLE_DELAY_MILLISECONDS)
        },
    )
}

@Composable
private fun SpeedInput(
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onStep: (Int) -> Unit,
    onStepFinished: () -> Unit,
) {
    var valueString by remember {
        mutableStateOf(value = formatSubtitleSpeed(value))
    }

    LaunchedEffect(key1 = value) {
        val currentValue = valueString.toFloatOrNull()
        if (currentValue == value) return@LaunchedEffect
        valueString = formatSubtitleSpeed(value)
    }

    NumberChooserInput(
        title = stringResource(R.string.speed),
        value = valueString,
        enabled = enabled,
        suffix = { Text(text = "x") },
        onValueChange = { newValue ->
            if (newValue.isBlank()) {
                valueString = ""
                onValueChange(1f)
                return@NumberChooserInput
            }

            val cleanedValue = newValue.trimStart()

            if (cleanedValue == ".") {
                valueString = cleanedValue
                return@NumberChooserInput
            }

            val decimalPattern = "^\\d*\\.?\\d{0,3}$".toRegex()
            if (!cleanedValue.matches(regex = decimalPattern)) {
                return@NumberChooserInput
            }

            valueString = cleanedValue

            runCatching {
                val floatValue = cleanedValue.toFloatOrNull() ?: 1f
                onValueChange(floatValue)
            }
        },
        onIncrement = { onStep(1) },
        onDecrement = { onStep(-1) },
        onStepFinished = onStepFinished,
        resetLabel = stringResource(R.string.reset_subtitle_speed),
        onReset = {
            valueString = "1"
            onValueChange(DEFAULT_SUBTITLE_SPEED)
        },
    )
}

private fun formatSubtitleSpeed(value: Float): String = "%.3f".format(
    Locale.ROOT,
    value,
)
    .trimEnd('0')
    .trimEnd('.')

@Composable
private fun NumberChooserInput(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    resetLabel: String,
    onReset: () -> Unit,
    onIncrement: () -> Unit = {},
    onDecrement: () -> Unit = {},
    onStepFinished: () -> Unit = {},
    suffix: @Composable (() -> Unit)? = null,
) {
    val fieldShape = MaterialTheme.shapes.large
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(
            enabled = enabled,
            onClick = {},
            modifier = Modifier.tvFocusRing().repeatingClickable(
                enabled = enabled,
                onClick = onDecrement,
                onFinished = onStepFinished,
            ),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_remove),
                contentDescription = null,
            )
        }
        NextOutlinedTextField(
            label = { Text(text = title) },
            enabled = enabled,
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(weight = 1f)
                .tvFocusRing(shape = fieldShape),
            suffix = suffix,
            singleLine = true,
            shape = fieldShape,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
            ),
        )
        FilledTonalIconButton(
            enabled = enabled,
            onClick = {},
            modifier = Modifier.tvFocusRing().repeatingClickable(
                enabled = enabled,
                onClick = onIncrement,
                onFinished = onStepFinished,
            ),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
            )
        }
        FilledTonalIconButton(
            modifier = Modifier.tvFocusRing(),
            onClick = onReset,
        ) {
            Icon(
                imageVector = NextIcons.History,
                contentDescription = resetLabel,
            )
        }
    }
}

private fun Modifier.repeatingClickable(
    enabled: Boolean = true,
    maxDelayMillis: Long = 200,
    minDelayMillis: Long = 20,
    delayDecayFactor: Float = .20f,
    onClick: () -> Unit,
    onFinished: () -> Unit,
): Modifier = composed {
    val updatedOnClick by rememberUpdatedState(newValue = onClick)
    val updatedOnFinished by rememberUpdatedState(newValue = onFinished)

    this.pointerInput(key1 = enabled) {
        coroutineScope {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val heldButtonJob = launch {
                    var currentDelayMillis = maxDelayMillis
                    while (enabled && down.pressed) {
                        updatedOnClick()
                        delay(timeMillis = currentDelayMillis)
                        val nextMillis =
                            currentDelayMillis - (currentDelayMillis * delayDecayFactor)
                        currentDelayMillis =
                            nextMillis.toLong().coerceAtLeast(minimumValue = minDelayMillis)
                    }
                }
                try {
                    waitForUpOrCancellation()
                } finally {
                    heldButtonJob.cancel()
                    updatedOnFinished()
                }
            }
        }
    }
}
