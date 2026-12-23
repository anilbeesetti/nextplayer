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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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

@UnstableApi
@Composable
internal fun CastDeviceRows(
    connection: PlaybackConnection,
    deviceName: String?,
    receiverId: String?,
    controller: MediaController?,
) {
    if (controller == null) return
    if (controller.currentMediaItem?.canCastDirectly() != true) return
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

    val manager = remember(context) { context.getSystemService(NsdManager::class.java) } ?: return
    val devices = remember(manager) { mutableStateMapOf<String, CastEndpoint>() }
    val main = remember { Handler(Looper.getMainLooper()) }
    var failed by remember { mutableStateOf(false) }
    var discoveryToken by remember(manager) { mutableStateOf<Any?>(null) }
    LifecycleStartEffect(manager) {
        val token = Any()
        discoveryToken = token
        failed = false
        devices.clear()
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
                if (discovered[id] === service) {
                    if (device != null) {
                        devices[id] = device
                        failed = false
                    } else if (devices.isEmpty() && pending.isEmpty()) {
                        failed = true
                    }
                }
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
                main.post { if (discoveryToken === token) failed = true }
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
            .onFailure { failed = true }.isSuccess
        onStopOrDispose {
            discoveryToken = null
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
    devices.values.sortedBy { it.name }.forEach { device ->
        val isCurrentReceiver = receiverId == device.serviceName
        val name = deviceName.takeIf { isCurrentReceiver } ?: device.name
        PlaybackOutputRow(
            icon = Icons.Rounded.Cast,
            title = name,
            summary = null,
            selected =
                isCurrentReceiver &&
                    connection in setOf(
                        PlaybackConnection.CONNECTING,
                        PlaybackConnection.CAST,
                    ),
            onClick = {
                val token = discoveryToken
                if (token != null) {
                    failed = false
                    val result = controller.sendCustomCommand(
                        CustomCommands.CONNECT_DIRECT_CAST.sessionCommand,
                        device.toBundle(),
                    )
                    result.addListener(
                        {
                            if (discoveryToken === token) {
                                failed = runCatching {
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
