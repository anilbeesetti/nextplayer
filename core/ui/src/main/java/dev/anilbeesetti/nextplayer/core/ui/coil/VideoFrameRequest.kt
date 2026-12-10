package dev.anilbeesetti.nextplayer.core.ui.coil

import coil3.Extras
import coil3.getExtra
import coil3.request.ImageRequest
import coil3.request.Options

private val VideoFrameTimeMillis = Extras.Key<Long?>(null)

val Options.videoFrameTimeMillis: Long?
    get() = getExtra(VideoFrameTimeMillis)

fun ImageRequest.Builder.videoFrameAt(timeMillis: Long): ImageRequest.Builder = apply {
    extras[VideoFrameTimeMillis] = timeMillis
    memoryCacheKeyExtra(
        "video-frame-time-ms",
        timeMillis.toString(),
    )
}
