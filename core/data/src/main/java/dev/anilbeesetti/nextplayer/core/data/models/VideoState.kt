package dev.anilbeesetti.nextplayer.core.data.models

import android.net.Uri
import dev.anilbeesetti.nextplayer.core.model.VideoDecoderPreference

data class VideoState(
    val path: String,
    val position: Long?,
    val audioTrackIndex: Int?,
    val subtitleTrackIndex: Int?,
    val externalSubs: List<Uri>,
    val externalAudio: List<Uri> = emptyList(),
    val videoScale: Float,
    val subtitleDelayMilliseconds: Long,
    val subtitleSpeed: Float,
    val videoDecoder: VideoDecoderPreference? = null,
)
