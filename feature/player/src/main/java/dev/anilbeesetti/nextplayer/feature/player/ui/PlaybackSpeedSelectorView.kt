package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.common.extensions.round
import dev.anilbeesetti.nextplayer.core.common.extensions.toString
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.CancelButton
import dev.anilbeesetti.nextplayer.core.ui.components.DoneButton
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextModalBottomSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaybackParametersState
import java.text.DecimalFormatSymbols
import kotlin.math.roundToInt

private val PlaybackSpeedRange = 0.25f..8f
private const val PlaybackSpeedStep = 0.05f
private val PlaybackSpeedPresets = listOf(
    0.25f,
    0.5f,
    0.75f,
    1f,
    1.25f,
    1.5f,
    1.75f,
    2f,
    2.5f,
    3f,
    4f,
    5f,
    6f,
    7f,
    8f,
)

@OptIn(UnstableApi::class)
@kotlin.OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun BoxScope.PlaybackSpeedSelectorView(
    modifier: Modifier = Modifier,
    show: Boolean,
    player: Player,
) {
    PlaybackSpeedOptions(
        show = show,
        player = player,
    ) { title, action, content ->
        OverlayView(
            modifier = modifier,
            show = show,
            title = title,
            titleAction = action,
            content = content,
        )
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackSpeedBottomSheet(player: Player, onDismiss: () -> Unit) {
    PlaybackSpeedOptions(
        show = true,
        player = player,
    ) { title, action, content ->
        NextModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                action()
            }
            content()
        }
    }
}

@OptIn(UnstableApi::class)
@kotlin.OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun PlaybackSpeedOptions(
    show: Boolean,
    player: Player,
    container: @Composable (
        String,
        @Composable () -> Unit,
        @Composable ColumnScope.() -> Unit,
    ) -> Unit,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val playbackParametersState = rememberPlaybackParametersState(player = player)
    val speed = playbackParametersState.speed
    val skipSilence = playbackParametersState.skipSilenceEnabled
    var editingSpeed by rememberSaveable(show) { mutableStateOf(false) }
    val title = stringResource(R.string.playback_speed)
    val editLabel = stringResource(R.string.edit_playback_speed)

    container(
        title,
        {
            TextButton(
                onClick = { editingSpeed = true },
                modifier = Modifier.tvFocusRing().semantics { contentDescription = editLabel },
            ) {
                Icon(
                    imageVector = NextIcons.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(
                        R.string.playback_speed_multiplier,
                        speed.toString(2),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalIconButton(
                    onClick = {
                        playbackParametersState.setPlaybackSpeed(
                            (speed - PlaybackSpeedStep).round(2).coerceIn(PlaybackSpeedRange),
                        )
                    },
                    enabled = speed > PlaybackSpeedRange.start,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(IconButtonDefaults.smallContainerSize()).tvFocusRing(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_remove),
                        contentDescription = stringResource(R.string.decrease_playback_speed),
                    )
                }
                val sliderState = remember {
                    SliderState(
                        value = speed,
                        steps = (
                            (PlaybackSpeedRange.endInclusive - PlaybackSpeedRange.start) /
                                PlaybackSpeedStep
                            ).roundToInt() - 1,
                        trackRange = PlaybackSpeedRange,
                    ).apply { shouldAutoSnap = false }
                }
                sliderState.value = speed.coerceIn(PlaybackSpeedRange)
                Slider(
                    state = sliderState,
                    onValueChange = {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        playbackParametersState.setPlaybackSpeed(it.round(2))
                    },
                    track = {
                        SliderDefaults.Track(
                            sliderState = it,
                            drawTick = { _, _ -> },
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusRing()
                        .semantics { contentDescription = title },
                )
                FilledTonalIconButton(
                    onClick = {
                        playbackParametersState.setPlaybackSpeed(
                            (speed + PlaybackSpeedStep).round(2).coerceIn(PlaybackSpeedRange),
                        )
                    },
                    enabled = speed < PlaybackSpeedRange.endInclusive,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(IconButtonDefaults.smallContainerSize()).tvFocusRing(),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.increase_playback_speed),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.playback_speed_presets),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val gap = 8.dp
                    val density = LocalDensity.current
                    val minWidth = 64.dp * density.fontScale.coerceAtLeast(1f)
                    val columns = ((maxWidth + gap) / (minWidth + gap)).toInt().coerceIn(
                        1,
                        5,
                    )
                    val chipWidth = with(density) {
                        ((maxWidth.roundToPx() - gap.roundToPx() * (columns - 1)) / columns).toDp()
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        maxItemsInEachRow = columns,
                    ) {
                        PlaybackSpeedPresets.forEach { preset ->
                            FilterChip(
                                selected = speed.round(2) == preset,
                                onClick = { playbackParametersState.setPlaybackSpeed(preset) },
                                modifier = Modifier
                                    .width(chipWidth)
                                    .tvFocusRing(shape = MaterialTheme.shapes.small),
                                label = {
                                    Text(
                                        text = stringResource(
                                            R.string.playback_speed_multiplier,
                                            preset.toString(if (preset % 1f == 0f) 0 else 2),
                                        ),
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            PreferenceSwitch(
                title = stringResource(R.string.skip_silence),
                modifier = Modifier.fillMaxWidth().semantics {
                    role = Role.Switch
                    toggleableState = ToggleableState(skipSilence)
                },
                isChecked = skipSilence,
                isFirstItem = true,
                isLastItem = true,
                onClick = {
                    playbackParametersState.setIsSkipSilenceEnabled(enabled = !skipSilence)
                },
            )
        }
    }

    if (show && editingSpeed) {
        EditPlaybackSpeedDialog(
            speed = speed,
            onDismiss = { editingSpeed = false },
            onConfirm = {
                playbackParametersState.setPlaybackSpeed(it)
                editingSpeed = false
            },
        )
    }
}

@Composable
private fun EditPlaybackSpeedDialog(
    speed: Float,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit,
) {
    var value by rememberSaveable { mutableStateOf(speed.toString(2)) }
    val decimalSeparator = DecimalFormatSymbols.getInstance().decimalSeparator
    val parsed = value.trim().map { char ->
        when (char) {
            ',', decimalSeparator -> '.'
            else -> char.digitToIntOrNull()?.digitToChar() ?: char
        }
    }.joinToString("").toFloatOrNull()?.takeIf { it in PlaybackSpeedRange }?.round(2)
    val confirm: () -> Unit = { parsed?.let(onConfirm) }

    NextDialog(
        title = stringResource(R.string.edit_playback_speed),
        onDismissRequest = onDismiss,
        confirmButton = {
            DoneButton(
                onClick = confirm,
                enabled = parsed != null,
            )
        },
        dismissButton = { CancelButton(onClick = onDismiss) },
        content = {
            NextOutlinedTextField(
                value = value,
                onValueChange = { value = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.speed)) },
                suffix = { Text("×") },
                supportingText = {
                    Text(
                        stringResource(
                            R.string.playback_speed_range,
                            PlaybackSpeedRange.start.toString(2),
                            PlaybackSpeedRange.endInclusive.toString(0),
                        ),
                    )
                },
                isError = value.isNotBlank() && parsed == null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { confirm() }),
            )
        },
    )
}
