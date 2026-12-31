package dev.anilbeesetti.nextplayer.feature.player

import android.os.Bundle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.compose.state.rememberRepeatButtonState
import androidx.media3.ui.compose.state.rememberShuffleButtonState
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.CancelButton
import dev.anilbeesetti.nextplayer.core.ui.components.DoneButton
import dev.anilbeesetti.nextplayer.core.ui.components.NextDialog
import dev.anilbeesetti.nextplayer.core.ui.components.NextModalBottomSheet
import dev.anilbeesetti.nextplayer.core.ui.components.NextOutlinedTextField
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.core.ui.components.destructiveButtonColors
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.player.buttons.RepeatPlaybackIcon
import dev.anilbeesetti.nextplayer.feature.player.buttons.ShufflePlaybackIcon
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import dev.anilbeesetti.nextplayer.feature.player.service.setQueueShuffleEnabled
import dev.anilbeesetti.nextplayer.feature.player.state.rememberPlaybackParametersState
import dev.anilbeesetti.nextplayer.feature.player.ui.PlaybackSpeedBottomSheet
import org.koin.compose.viewmodel.koinViewModel

internal val QueueToolbarHeight = 70.dp
internal val QueueToolbarBottomMargin = 16.dp
private val QueueTimerPresets = listOf(
    5,
    10,
    15,
    30,
    45,
    60,
)

@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaybackQueueToolbar(
    player: Player,
    hasCurrentItem: Boolean,
    canClearQueue: Boolean,
    hasQueue: Boolean,
    canChangeSpeed: Boolean,
    onLocateCurrent: () -> Unit,
    onClearQueue: () -> Unit,
    queueVideoUris: () -> List<String>,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shuffle = rememberShuffleButtonState(player)
    val repeat = rememberRepeatButtonState(player)
    val speed = rememberPlaybackParametersState(player).speed
    val timerDeadline by PlayerService.playbackSleepTimerDeadline.collectAsStateWithLifecycle()
    val controller = player as? MediaController
    val timerCommand = CustomCommands.SET_SLEEP_TIMER.sessionCommand
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var dialog by rememberSaveable { mutableStateOf<QueueToolbarDialog?>(null) }
    var playlistUris by rememberSaveable { mutableStateOf(arrayListOf<String>()) }

    Row(
        modifier = modifier.widthIn(max = 344.dp).fillMaxWidth().height(QueueToolbarHeight),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            shape = RoundedCornerShape(
                topStart = 50.dp,
                topEnd = 8.dp,
                bottomStart = 50.dp,
                bottomEnd = 8.dp,
            ),
            color = colors.surfaceContainerHighest,
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                QueueToolbarButton(
                    active = shuffle.shuffleOn,
                    enabled = shuffle.isEnabled,
                    onClick = { player.setQueueShuffleEnabled(!shuffle.shuffleOn) },
                ) { ShufflePlaybackIcon(shuffleOn = shuffle.shuffleOn) }
                QueueToolbarButton(
                    active = repeat.repeatModeState != Player.REPEAT_MODE_OFF,
                    enabled = repeat.isEnabled,
                    onClick = repeat::onClick,
                ) { RepeatPlaybackIcon(repeatMode = repeat.repeatModeState) }
                QueueToolbarButton(
                    active = timerDeadline > 0L,
                    enabled = controller?.isSessionCommandAvailable(timerCommand) == true,
                    onClick = { dialog = QueueToolbarDialog.TIMER },
                ) {
                    Icon(
                        NextIcons.Timer,
                        stringResource(R.string.sleep_timer),
                    )
                }
                QueueToolbarButton(
                    active = speed != 1f,
                    enabled = canChangeSpeed,
                    onClick = { dialog = QueueToolbarDialog.SPEED },
                ) {
                    Icon(
                        NextIcons.Speed,
                        stringResource(R.string.playback_speed),
                    )
                }
            }
        }
        Box {
            FilledTonalIconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(QueueToolbarHeight).tvFocusRing(),
                shapes = IconButtonDefaults.shapes(
                    shape = RoundedCornerShape(
                        topStart = 8.dp,
                        topEnd = 50.dp,
                        bottomStart = 8.dp,
                        bottomEnd = 50.dp,
                    ),
                ),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = colors.tertiaryContainer,
                    contentColor = colors.onTertiaryContainer,
                ),
            ) {
                Icon(
                    Icons.Rounded.MoreHoriz,
                    stringResource(R.string.queue_actions),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                QueueMenuItem(
                    title = stringResource(R.string.queue_locate_current_video),
                    icon = Icons.Rounded.MyLocation,
                    enabled = hasCurrentItem,
                    onClick = {
                        menuOpen = false
                        onLocateCurrent()
                    },
                )
                QueueMenuItem(
                    title = stringResource(R.string.queue_clear),
                    icon = NextIcons.DeleteSweep,
                    enabled = canClearQueue,
                    onClick = {
                        menuOpen = false
                        dialog = QueueToolbarDialog.CLEAR
                    },
                )
                QueueMenuItem(
                    title = stringResource(R.string.queue_save_as_playlist),
                    icon = NextIcons.PlaylistAdd,
                    enabled = hasQueue,
                    onClick = {
                        menuOpen = false
                        playlistUris = ArrayList(queueVideoUris())
                        dialog = QueueToolbarDialog.SAVE
                    },
                )
            }
        }
    }

    val dismiss = { dialog = null }
    when (dialog) {
        QueueToolbarDialog.TIMER -> QueueSleepTimerSheet(
            active = timerDeadline > 0L,
            onDismiss = dismiss,
            onSelect = { minutes ->
                controller?.sendCustomCommand(
                    timerCommand,
                    Bundle().apply {
                        putInt(
                            CustomCommands.SLEEP_TIMER_MINUTES_KEY,
                            minutes,
                        )
                    },
                )
                dismiss()
            },
        )

        QueueToolbarDialog.SPEED -> PlaybackSpeedBottomSheet(
            player = player,
            onDismiss = dismiss,
        )

        QueueToolbarDialog.CLEAR -> NextDialog(
            title = stringResource(R.string.queue_clear),
            onDismissRequest = dismiss,
            content = { Text(stringResource(R.string.queue_clear_description)) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearQueue()
                        dismiss()
                    },
                    colors = destructiveButtonColors(),
                ) { Text(stringResource(R.string.queue_clear)) }
            },
            dismissButton = { CancelButton(onClick = dismiss) },
        )

        QueueToolbarDialog.SAVE -> SaveQueuePlaylistDialog(
            uris = playlistUris,
            onDismiss = dismiss,
        )

        null -> Unit
    }
}

private enum class QueueToolbarDialog { TIMER, SPEED, CLEAR, SAVE }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QueueToolbarButton(
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    FilledTonalIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp).tvFocusRing(),
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = if (active) colors.primary else colors.surfaceContainer,
            contentColor = if (active) colors.onPrimary else colors.onSurfaceVariant,
        ),
        content = content,
    )
}

@Composable
private fun QueueMenuItem(title: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(title) },
        leadingIcon = {
            Icon(
                icon,
                contentDescription = null,
            )
        },
        enabled = enabled,
        onClick = onClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QueueSleepTimerSheet(active: Boolean, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    NextModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.sleep_timer),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            val minutes = if (active) listOf(0) + QueueTimerPresets else QueueTimerPresets
            minutes.forEachIndexed { index, duration ->
                NextSegmentedListItem(
                    onClick = { onSelect(duration) },
                    isFirstItem = index == 0,
                    isLastItem = index == minutes.lastIndex,
                    content = {
                        Text(
                            if (duration == 0) {
                                stringResource(R.string.sleep_timer_cancel)
                            } else {
                                pluralStringResource(
                                    R.plurals.sleep_timer_minutes,
                                    duration,
                                    duration,
                                )
                            },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SaveQueuePlaylistDialog(uris: List<String>, onDismiss: () -> Unit) {
    val viewModel = koinViewModel<QueuePlaylistViewModel>()
    val state by viewModel.state.collectAsStateWithLifecycle()
    var name by rememberSaveable { mutableStateOf("") }
    val saving = state == QueuePlaylistSaveState.SAVING
    LaunchedEffect(state) {
        if (state == QueuePlaylistSaveState.SAVED) {
            viewModel.reset()
            onDismiss()
        }
    }
    val dismiss = {
        if (!saving) {
            viewModel.reset()
            onDismiss()
        }
    }
    NextDialog(
        title = stringResource(R.string.queue_save_as_playlist),
        onDismissRequest = dismiss,
        content = {
            NextOutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.playlist_name)) },
                singleLine = true,
                enabled = !saving,
                supportingText = {
                    Text(
                        stringResource(
                            when (state) {
                                QueuePlaylistSaveState.NO_LIBRARY_VIDEOS ->
                                    R.string.queue_no_library_videos

                                QueuePlaylistSaveState.FAILED -> R.string.playlist_save_failed

                                else -> R.string.queue_save_library_videos
                            },
                        ),
                    )
                },
            )
        },
        confirmButton = {
            DoneButton(
                enabled = name.isNotBlank() && !saving,
                onClick = {
                    viewModel.save(
                        name,
                        uris,
                    )
                },
            )
        },
        dismissButton = {
            CancelButton(
                onClick = dismiss,
                enabled = !saving,
            )
        },
    )
}
