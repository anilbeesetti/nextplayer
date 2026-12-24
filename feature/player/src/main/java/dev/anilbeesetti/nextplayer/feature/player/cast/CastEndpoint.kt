package dev.anilbeesetti.nextplayer.feature.player.cast

import android.os.Bundle
import com.google.common.net.InetAddresses

internal data class CastEndpoint(
    val host: String,
    val port: Int,
    val name: String,
    val serviceName: String = name,
) {
    fun toBundle() = Bundle().apply {
        putString(
            HOST,
            host,
        )
        putInt(
            PORT,
            port,
        )
        putString(
            SERVICE_NAME,
            serviceName,
        )
        putString(
            NAME,
            name,
        )
    }

    companion object {
        private const val HOST = "cast_host"
        private const val PORT = "cast_port"
        private const val NAME = "cast_name"
        private const val SERVICE_NAME = "cast_service_name"

        fun from(bundle: Bundle): CastEndpoint? {
            val host = bundle.getString(HOST)?.takeIf(InetAddresses::isInetAddress) ?: return null
            val port = bundle.getInt(PORT).takeIf { it in 1..65535 } ?: return null
            val name = bundle.getString(NAME)?.take(128)?.takeIf(String::isNotBlank) ?: return null
            return CastEndpoint(
                host,
                port,
                name,
                bundle.getString(SERVICE_NAME)?.take(256) ?: name,
            )
        }
    }
}
