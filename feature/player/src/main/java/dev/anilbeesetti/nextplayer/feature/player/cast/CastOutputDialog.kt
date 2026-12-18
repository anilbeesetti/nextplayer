package dev.anilbeesetti.nextplayer.feature.player.cast

import android.os.Bundle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun CastOutputDialog(
    controller: MediaController,
    presentation: PlaybackPresentation,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.play_on)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val name = presentation.deviceName.orEmpty()
                when (presentation.connection) {
                    PlaybackConnection.CONNECTING -> Text(
                        stringResource(
                            R.string.connecting_to_cast_device,
                            name,
                        ),
                    )

                    PlaybackConnection.CAST -> Text(
                        stringResource(
                            R.string.casting_on_device,
                            name,
                        ),
                    )

                    PlaybackConnection.LOST -> Text(
                        stringResource(
                            R.string.cast_connection_lost,
                            name,
                        ),
                    )

                    PlaybackConnection.LOCAL -> Unit
                }
                CastOutputRow(
                    icon = Icons.Rounded.PhoneAndroid,
                    title = stringResource(R.string.play_on_phone),
                    selected = presentation.connection == PlaybackConnection.LOCAL,
                    onClick = {
                        controller.sendCustomCommand(
                            CustomCommands.PLAY_ON_PHONE.sessionCommand,
                            Bundle.EMPTY,
                        )
                        onDismiss()
                    },
                )
                if (presentation.connection == PlaybackConnection.LOST) {
                    TextButton(onClick = {
                        controller.sendCustomCommand(
                            CustomCommands.RETRY_CAST.sessionCommand,
                            Bundle.EMPTY,
                        )
                    }) { Text(stringResource(R.string.retry)) }
                }
                CastDeviceRows(
                    presentation.connection,
                    presentation.deviceName,
                    controller,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) }
        },
    )
}

@Composable
internal fun CastOutputRow(
    icon: ImageVector,
    title: String,
    summary: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = {
            Icon(
                icon,
                contentDescription = null,
            )
        },
        supportingContent = summary?.let { { Text(it) } },
        modifier = Modifier.fillMaxWidth().clickable(
            enabled = !selected,
            onClick = onClick,
        ),
    )
}
