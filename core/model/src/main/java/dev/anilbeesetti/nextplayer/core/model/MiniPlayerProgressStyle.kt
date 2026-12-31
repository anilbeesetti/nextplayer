package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class MiniPlayerProgressStyle {
    RING,
    FILL,
    LINE,
    OFF,
    ;

    companion object {
        val DEFAULT = RING
    }
}
