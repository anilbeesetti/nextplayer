package dev.anilbeesetti.cast

import java.io.IOException

/** The receiver must be able to fetch [url] and decode the supplied media. */
data class CastMedia(
    val url: String,
    val mimeType: String,
    val title: String? = null,
    val subtitles: List<CastSubtitle> = emptyList(),
    val activeSubtitleIds: Set<Long> = emptySet(),
)

data class CastSubtitle(val id: Long, val url: String, val name: String?, val language: String?)

data class CastTrack(
    val id: Long,
    val type: CastTrackType,
    val name: String?,
    val language: String?,
)

enum class CastTrackType { AUDIO, TEXT, VIDEO }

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

/** The receiver's device volume, with [level] expressed as a percentage. */
data class CastReceiverVolume(val level: Int, val muted: Boolean)

data class CastMediaStatus(
    val state: CastPlaybackState,
    val positionMs: Long?,
    val durationMs: Long?,
    val idleReason: CastIdleReason?,
    val tracks: List<CastTrack>? = null,
    val activeTrackIds: Set<Long>? = null,
    val loadedMediaUrl: String? = null,
)

enum class CastPlaybackState { IDLE, BUFFERING, LOADING, PAUSED, PLAYING, UNKNOWN }

enum class CastIdleReason { FINISHED, ERROR, CANCELED, INTERRUPTED, UNKNOWN }
