package dev.anilbeesetti.nextplayer.feature.player.cast

import android.Manifest
import android.content.pm.PackageManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.PlaybackOutputRow
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import java.net.Inet4Address

private const val INITIAL_DISCOVERY_TIMEOUT_MS = 5_000L

@UnstableApi
@Composable
internal fun CastDeviceRows(
    connection: PlaybackConnection,
    deviceName: String?,
    receiverId: String?,
    controller: MediaController?,
    precedingOutputCount: Int,
    precedingOutputs: @Composable (totalOutputCount: Int) -> Unit,
) {
    if (controller?.currentMediaItem?.canCastDirectly() != true) {
        precedingOutputs(precedingOutputCount)
        return
    }
    val context = LocalContext.current
    var permitted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 37 ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_LOCAL_NETWORK,
                ) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            permitted =
                it
        }
    if (!permitted) {
        val outputCount = precedingOutputCount + 1
        precedingOutputs(outputCount)
        PlaybackOutputRow(
            icon = Icons.Rounded.Cast,
            title = stringResource(R.string.cast_to_device),
            summary = stringResource(R.string.allow_nearby_devices),
            selected = false,
            index = precedingOutputCount,
            count = outputCount,
            onClick = { permission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) },
        )
        return
    }

    val manager = remember(context) { context.getSystemService(NsdManager::class.java) }
    if (manager == null) {
        precedingOutputs(precedingOutputCount)
        return
    }
    val devices = remember(manager) { mutableStateMapOf<String, CastEndpoint>() }
    val main = remember { Handler(Looper.getMainLooper()) }
    var searching by remember { mutableStateOf(true) }
    var discoveryFailed by remember { mutableStateOf(false) }
    var transferFailed by remember { mutableStateOf(false) }
    var discoveryToken by remember(manager) { mutableStateOf<Any?>(null) }
    LifecycleStartEffect(manager) {
        val token = Any()
        discoveryToken = token
        searching = true
        discoveryFailed = false
        transferFailed = false
        devices.clear()
        // Keep listening after the initial search so late devices can still appear in the picker.
        val finishInitialSearch = Runnable { searching = false }
        val discovered = mutableMapOf<String, NsdServiceInfo>()
        val pending = linkedSetOf<String>()
        var resolving = false
        fun resolveNext() {
            if (resolving || discoveryToken !== token) return
            val id = pending.firstOrNull() ?: return
            pending.remove(id)
            val service = discovered.getValue(id)
            resolving = true
            resolveCastDevice(
                manager,
                service,
                main,
            ) { device ->
                if (discoveryToken !== token) return@resolveCastDevice
                resolving = false
                if (discovered[id] === service && device != null) devices[id] = device
                resolveNext()
            }
        }
        val multicastLock = runCatching {
            context.applicationContext.getSystemService(WifiManager::class.java)
                ?.createMulticastLock("NextPlayer:CastDiscovery")
                ?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
        }.getOrNull()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) = Unit
            override fun onDiscoveryStopped(type: String) = Unit
            override fun onStopDiscoveryFailed(type: String, error: Int) = Unit
            override fun onStartDiscoveryFailed(type: String, error: Int) {
                main.post { if (discoveryToken === token) discoveryFailed = true }
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                main.post {
                    if (discoveryToken !== token) return@post
                    val id = service.serviceName
                    if (id !in discovered) {
                        discovered[id] = service
                        pending.add(id)
                        resolveNext()
                    }
                }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                main.post {
                    if (discoveryToken !== token) return@post
                    val id = service.serviceName
                    discovered.remove(id)
                    pending.remove(id)
                    devices.remove(id)
                }
            }
        }
        val started = runCatching {
            manager.discoverServices(
                "_googlecast._tcp",
                NsdManager.PROTOCOL_DNS_SD,
                listener,
            )
        }
            .onFailure { discoveryFailed = true }.isSuccess
        if (started) {
            main.postDelayed(
                finishInitialSearch,
                INITIAL_DISCOVERY_TIMEOUT_MS,
            )
        }
        onStopOrDispose {
            discoveryToken = null
            main.removeCallbacks(finishInitialSearch)
            if (started) runCatching { manager.stopServiceDiscovery(listener) }
            if (multicastLock?.isHeld == true) multicastLock.release()
        }
    }

    val sortedDevices = devices.values.sortedBy { it.name }
    val outputCount = precedingOutputCount + sortedDevices.size
    precedingOutputs(outputCount)
    sortedDevices.forEachIndexed { index, device ->
        val isCurrentReceiver = receiverId == device.serviceName
        val name = deviceName.takeIf { isCurrentReceiver } ?: device.name
        PlaybackOutputRow(
            icon = Icons.Rounded.Cast,
            title = name,
            summary = null,
            index = precedingOutputCount + index,
            count = outputCount,
            selected =
                isCurrentReceiver &&
                    connection in setOf(
                        PlaybackConnection.CONNECTING,
                        PlaybackConnection.CAST,
                    ),
            onClick = {
                val token = discoveryToken
                if (token != null) {
                    transferFailed = false
                    val result = controller.sendCustomCommand(
                        CustomCommands.CONNECT_DIRECT_CAST.sessionCommand,
                        device.toBundle(),
                    )
                    result.addListener(
                        {
                            if (discoveryToken === token) {
                                transferFailed = runCatching {
                                    result.get().resultCode != SessionResult.RESULT_SUCCESS
                                }.getOrDefault(true)
                            }
                        },
                        ContextCompat.getMainExecutor(context),
                    )
                }
            },
        )
    }
    if (sortedDevices.isEmpty() || transferFailed) {
        val status = when {
            transferFailed -> R.string.cast_transfer_failed
            discoveryFailed -> R.string.cast_discovery_failed
            searching -> R.string.searching_for_cast_devices
            else -> R.string.no_cast_devices_found
        }
        CastDiscoveryStatus(
            text = stringResource(status),
            showProgress = status == R.string.searching_for_cast_devices,
        )
    }
}

@Composable
private fun CastDiscoveryStatus(text: String, showProgress: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(
            horizontal = 16.dp,
            vertical = 12.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showProgress) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
            )
        }
        Text(
            text = text,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun NsdServiceInfo.friendlyName(): String =
    attributes["fn"]?.toString(Charsets.UTF_8)?.takeIf(String::isNotBlank) ?: serviceName

@Suppress("DEPRECATION")
private fun resolveCastDevice(
    manager: NsdManager,
    service: NsdServiceInfo,
    main: Handler,
    onResult: (CastEndpoint?) -> Unit,
) {
    try {
        manager.resolveService(
            service,
            object : NsdManager.ResolveListener {
                override fun onResolveFailed(service: NsdServiceInfo, error: Int) {
                    Log.d(
                        "NextPlayerCast",
                        "Cast device resolution failed: $error",
                    )
                    main.post { onResult(null) }
                }

                override fun onServiceResolved(resolved: NsdServiceInfo) {
                    val address = if (Build.VERSION.SDK_INT >= 34) {
                        resolved.hostAddresses.firstOrNull { it is Inet4Address }
                            ?: resolved.hostAddresses.firstOrNull { !it.isLinkLocalAddress }
                    } else {
                        resolved.host?.takeUnless { it.isLinkLocalAddress }
                    }
                    val device = address?.hostAddress?.substringBefore('%')?.let {
                        CastEndpoint(
                            it,
                            resolved.port,
                            resolved.friendlyName(),
                            service.serviceName,
                        )
                    }
                    main.post { onResult(device) }
                }
            },
        )
    } catch (error: RuntimeException) {
        Log.w(
            "NextPlayerCast",
            "Could not resolve Cast device",
            error,
        )
        main.post { onResult(null) }
    }
}
