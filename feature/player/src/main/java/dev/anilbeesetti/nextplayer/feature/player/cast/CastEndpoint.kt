package dev.anilbeesetti.nextplayer.feature.player.cast

import android.os.Bundle
import com.google.common.net.InetAddresses

internal data class CastEndpoint(val host: String, val port: Int, val name: String) {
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
            NAME,
            name,
        )
    }

    companion object {
        private const val HOST = "cast_host"
        private const val PORT = "cast_port"
        private const val NAME = "cast_name"

        fun from(bundle: Bundle): CastEndpoint? {
            val host = bundle.getString(HOST)?.takeIf(InetAddresses::isInetAddress) ?: return null
            val port = bundle.getInt(PORT).takeIf { it in 1..65535 } ?: return null
            val name = bundle.getString(NAME)?.take(128)?.takeIf(String::isNotBlank) ?: return null
            return CastEndpoint(
                host,
                port,
                name,
            )
        }
    }
}
