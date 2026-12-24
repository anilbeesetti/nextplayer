package dev.anilbeesetti.cast

import java.io.IOException

/** The receiver must be able to fetch [url] and decode the supplied media. */
data class CastMedia(val url: String, val mimeType: String, val title: String? = null)

/** Identifies the previous receiver and media for a guarded reconnection. */
data class CastRecoveryTarget internal constructor(
    val receiverSessionId: String,
    val mediaUrl: String,
)

/** The sender channel closed without a media replacement status. */
class CastConnectionClosedException internal constructor() :
    IOException("The TV closed the Cast connection")

/** The platform receiver has returned to its idle screen. */
class CastReceiverIdleException internal constructor() : IOException("The Cast receiver is idle")

data class CastMediaStatus(
    val state: CastPlaybackState,
    val positionMs: Long?,
    val durationMs: Long?,
    val idleReason: CastIdleReason?,
)

enum class CastPlaybackState { IDLE, BUFFERING, LOADING, PAUSED, PLAYING, UNKNOWN }

enum class CastIdleReason { FINISHED, ERROR, CANCELED, INTERRUPTED, UNKNOWN }
