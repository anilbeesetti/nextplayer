package dev.anilbeesetti.nextplayer.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class VideoDecoderPreference {
    HARDWARE,
    HW_PLUS,
    SOFTWARE,
}
