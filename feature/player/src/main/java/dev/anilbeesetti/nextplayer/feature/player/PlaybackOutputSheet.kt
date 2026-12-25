package dev.anilbeesetti.nextplayer.feature.player

import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter2
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.feature.player.cast.CastDeviceRows
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot

/**
 * Where playback goes: the phone's audio outputs, nearby Chromecast devices, and the
 * system picker for anything else. Choosing a phone output while casting brings playback back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackOutputSheet(
    presentation: PlaybackPresentation,
    audioOutput: Int,
    onAudioOutput: (Int) -> Unit,
    onDismiss: () -> Unit,
    controller: MediaController? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Text(
            stringResource(R.string.play_on),
            Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        )
        PlaybackOutputContent(
            presentation,
            audioOutput,
            onAudioOutput,
            Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp),
            controller = controller,
        )
    }
}

/** Output rows and the system picker shortcut, shared by the sheet and player overlay. */
@Composable
internal fun PlaybackOutputContent(
    presentation: PlaybackPresentation,
    audioOutput: Int,
    onAudioOutput: (Int) -> Unit,
    modifier: Modifier = Modifier,
    controller: MediaController? = null,
) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("playback_outputs"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val context = LocalContext.current
        val isTv = context.isTelevision
        val firstOutputFocus = remember { FocusRequester() }
        val audio = remember(context) { context.getSystemService(AudioManager::class.java) }
        val outputs = rememberPhoneOutputs(audio)
        val onPhone = presentation.connection == PlaybackConnection.LOCAL
        val routed = audio.routedOutput(outputs)
        val active = audio.activeOutput(
            outputs,
            audioOutput,
        )?.id
        val initialOutput = active ?: outputs.firstOrNull()?.id
        val showSystemPicker = Build.VERSION.SDK_INT >= 34
        LaunchedEffect(
            isTv,
            initialOutput,
        ) {
            if (isTv && (initialOutput != null || showSystemPicker)) {
                firstOutputFocus.requestFocus()
            }
        }
        Column(
            Modifier.testTag("playback_output_devices").then(
                if (isTv) Modifier else Modifier.clip(RoundedCornerShape(20.dp)),
            ),
            verticalArrangement = Arrangement.spacedBy(if (isTv) 6.dp else 2.dp),
        ) {
            outputs.forEach { device ->
                PlaybackOutputRow(
                    icon = if (isTv && device.kind() == OutputKind.SPEAKER) {
                        Icons.Rounded.VolumeUp
                    } else {
                        device.icon()
                    },
                    title = device.label(isTv),
                    summary = null,
                    selected = onPhone && device.id == active,
                    modifier = if (isTv && device.id == initialOutput) {
                        Modifier.focusRequester(firstOutputFocus)
                    } else {
                        Modifier
                    },
                    onClick = {
                        onAudioOutput(
                            if (device.id ==
                                routed
                            ) {
                                CustomCommands.SYSTEM_AUDIO_OUTPUT
                            } else {
                                device.id
                            },
                        )
                    },
                )
            }
            if (!isTv) {
                CastDeviceRows(
                    presentation.connection,
                    presentation.deviceName,
                    presentation.receiverId,
                    controller,
                )
            }
        }
        if (Build.VERSION.SDK_INT >= 34) {
            PlaybackOutputRow(
                icon = Icons.Rounded.Devices,
                title = stringResource(R.string.more_devices),
                summary = stringResource(R.string.more_devices_summary),
                selected = false,
                modifier = if (isTv && initialOutput == null) {
                    Modifier.focusRequester(firstOutputFocus)
                } else {
                    Modifier
                },
                onClick = { MediaRouter2.getInstance(context).showSystemOutputSwitcher() },
                trailing = Icons.AutoMirrored.Rounded.OpenInNew,
                isShortcut = true,
            )
        }
    }
}

/** The icon of where playback goes now: the cast device, or the phone output in use. */
@Composable
internal fun playbackOutputIcon(
    connection: PlaybackConnection,
    isRemote: Boolean,
    audioOutput: Int,
): ImageVector {
    val context = LocalContext.current
    if (context.isTelevision) return Icons.Rounded.VolumeUp
    val audio = remember(context) { context.getSystemService(AudioManager::class.java) }
    val outputs = rememberPhoneOutputs(audio)
    return when {
        isRemote -> Icons.Rounded.CastConnected

        connection == PlaybackConnection.CONNECTING -> Icons.Rounded.Cast

        else -> audio.activeOutput(
            outputs,
            audioOutput,
        )?.icon() ?: Icons.Rounded.PhoneAndroid
    }
}

/** One place playback can go; the chosen one is tinted and checked. */
@Composable
internal fun PlaybackOutputRow(
    icon: ImageVector,
    title: String,
    summary: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: ImageVector? = if (selected) Icons.Rounded.Check else null,
    isShortcut: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) colors.secondaryContainer else colors.surfaceContainerLowest,
        MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "output_container",
    )
    val isTv = LocalContext.current.isTelevision
    val shape = RoundedCornerShape(if (isShortcut || isTv) 20.dp else 4.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().tvFocusRing(
            isTv,
            shape,
        ).semantics {
            role = if (isShortcut) Role.Button else Role.RadioButton
            if (!isShortcut) this.selected = selected
        },
        shape = shape,
        color = container,
        contentColor = if (selected) colors.onSecondaryContainer else colors.onSurface,
    ) {
        Row(
            Modifier.padding(
                horizontal = 16.dp,
                vertical = 12.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isShortcut) {
                Surface(
                    shape = CircleShape,
                    color = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            icon,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            } else {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                Modifier.weight(1f).padding(horizontal = 12.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (selected ||
                        isShortcut
                    ) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Normal
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (summary != null) {
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selected) {
                            colors.onSecondaryContainer
                        } else {
                            colors.onSurfaceVariant
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (trailing != null) {
                Icon(
                    trailing,
                    contentDescription = null,
                )
            }
        }
    }
}

@Composable
private fun rememberPhoneOutputs(audio: AudioManager): List<AudioDeviceInfo> {
    var outputs by remember(audio) { mutableStateOf(audio.phoneOutputs()) }
    DisposableEffect(audio) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                outputs = audio.phoneOutputs()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                outputs = audio.phoneOutputs()
            }
        }
        audio.registerAudioDeviceCallback(
            callback,
            Handler(Looper.getMainLooper()),
        )
        onDispose { audio.unregisterAudioDeviceCallback(callback) }
    }
    return outputs
}

/** Speaker, wired and wireless outputs; a headset listed once per kind even if it has two links. */
private fun AudioManager.phoneOutputs(): List<AudioDeviceInfo> =
    getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .filter { it.kind() != OutputKind.OTHER }
        .distinctBy { it.kind() to it.productName.toString() }
        .sortedBy { it.kind().ordinal }

/** The app's chosen output when it is still attached, otherwise the system's media route. */
private fun AudioManager.activeOutput(
    outputs: List<AudioDeviceInfo>,
    audioOutput: Int,
): AudioDeviceInfo? {
    outputs.find { it.id == audioOutput }?.let { return it }
    val routed = routedOutput(outputs)
    return outputs.find { it.id == routed }
}

/** The output the system plays media on when the app has no preference. */
private fun AudioManager.routedOutput(outputs: List<AudioDeviceInfo>): Int? {
    if (Build.VERSION.SDK_INT >= 33) {
        val routed = getAudioDevicesForAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build(),
        ).firstOrNull()
        if (routed != null) {
            outputs.find {
                it.kind() == routed.kind() && it.productName == routed.productName
            }?.let { return it.id }
        }
    }
    return outputs.firstOrNull()?.id
}

private enum class OutputKind { WIRELESS, WIRED, SPEAKER, OTHER }

private fun AudioDeviceInfo.kind(): OutputKind = when (type) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLE_SPEAKER,
    AudioDeviceInfo.TYPE_HEARING_AID,
    -> OutputKind.WIRELESS

    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    -> OutputKind.WIRED

    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> OutputKind.SPEAKER

    else -> OutputKind.OTHER
}

private fun AudioDeviceInfo.icon(): ImageVector = when (kind()) {
    OutputKind.WIRELESS -> Icons.Rounded.Bluetooth
    OutputKind.WIRED -> Icons.Rounded.Headphones
    else -> Icons.Rounded.PhoneAndroid
}

@Composable
private fun AudioDeviceInfo.label(isTv: Boolean): String = when (kind()) {
    OutputKind.SPEAKER -> stringResource(if (isTv) R.string.this_tv else R.string.this_phone)

    else -> productName?.toString()?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.headphones)
}
