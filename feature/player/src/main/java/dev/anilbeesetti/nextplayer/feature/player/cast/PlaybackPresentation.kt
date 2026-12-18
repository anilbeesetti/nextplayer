package dev.anilbeesetti.nextplayer.feature.player.cast

import android.os.Bundle

internal enum class PlaybackConnection { LOCAL, CONNECTING, CAST, LOST }

internal data class PlaybackPresentation(
    val connection: PlaybackConnection = PlaybackConnection.LOCAL,
    val deviceName: String? = null,
) {
    fun writeTo(extras: Bundle) {
        extras.putString(
            CONNECTION,
            connection.name,
        )
        extras.putString(
            DEVICE,
            deviceName,
        )
    }

    companion object {
        private const val CONNECTION = "cast_connection"
        private const val DEVICE = "cast_device_name"

        fun from(extras: Bundle) = PlaybackPresentation(
            PlaybackConnection.entries.firstOrNull { it.name == extras.getString(CONNECTION) }
                ?: PlaybackConnection.LOCAL,
            extras.getString(DEVICE),
        )
    }
}
