package dev.anilbeesetti.cast

/** The receiver must be able to fetch [url] and decode the supplied media. */
data class CastMedia(val url: String, val mimeType: String, val title: String? = null)

data class CastMediaStatus(
    val state: CastPlaybackState,
    val positionMs: Long?,
    val durationMs: Long?,
    val idleReason: CastIdleReason?,
)

enum class CastPlaybackState { IDLE, BUFFERING, LOADING, PAUSED, PLAYING, UNKNOWN }

enum class CastIdleReason { FINISHED, ERROR, CANCELED, INTERRUPTED, UNKNOWN }
