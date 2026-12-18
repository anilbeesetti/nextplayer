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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.PlaybackOutputRow
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.state.rememberMediaController
import java.net.Inet4Address

@UnstableApi
@Composable
internal fun CastDeviceRows(connection: PlaybackConnection, deviceName: String?) {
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
        PlaybackOutputRow(
            icon = Icons.Rounded.Cast,
            title = stringResource(R.string.cast_to_device),
            summary = stringResource(R.string.allow_nearby_devices),
            selected = false,
            onClick = { permission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK) },
        )
        return
    }

    val controller = rememberMediaController(ownsVideoSurface = false)
    val manager = remember(context) { context.getSystemService(NsdManager::class.java) } ?: return
    val devices = remember(manager) { mutableStateMapOf<String, NsdServiceInfo>() }
    val main = remember { Handler(Looper.getMainLooper()) }
    var failed by remember { mutableStateOf(false) }
    var resolving by remember { mutableStateOf(false) }
    var acceptingResults by remember(manager) { mutableStateOf(false) }
    DisposableEffect(manager) {
        acceptingResults = true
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
                main.post { if (acceptingResults) failed = true }
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                main.post { if (acceptingResults) devices[service.serviceName] = service }
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                main.post { if (acceptingResults) devices.remove(service.serviceName) }
            }
        }
        val started = runCatching {
            manager.discoverServices(
                "_googlecast._tcp",
                NsdManager.PROTOCOL_DNS_SD,
                listener,
            )
        }
            .onFailure { failed = true }.isSuccess
        onDispose {
            acceptingResults = false
            if (started) runCatching { manager.stopServiceDiscovery(listener) }
            if (multicastLock?.isHeld == true) multicastLock.release()
        }
    }

    if (devices.isEmpty() || failed) {
        Text(
            stringResource(
                if (failed) R.string.cast_transfer_failed else R.string.searching_for_cast_devices,
            ),
        )
    }
    devices.values.sortedBy { it.serviceName }.forEach { service ->
        val name = service.friendlyName()
        PlaybackOutputRow(
            icon = Icons.Rounded.Cast,
            title = name,
            summary = null,
            selected =
                deviceName == name &&
                    connection in setOf(
                        PlaybackConnection.CONNECTING,
                        PlaybackConnection.CAST,
                    ),
            onClick = {
                if (!resolving && controller != null) {
                    resolving = true
                    failed = false
                    resolveCastDevice(
                        manager,
                        service,
                        main,
                    ) { device ->
                        if (!acceptingResults) return@resolveCastDevice
                        resolving = false
                        failed = device == null
                        if (device != null) {
                            controller.sendCustomCommand(
                                CustomCommands.CONNECT_DIRECT_CAST.sessionCommand,
                                device.toBundle(),
                            )
                        }
                    }
                }
            },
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
        onResult(null)
    }
}
