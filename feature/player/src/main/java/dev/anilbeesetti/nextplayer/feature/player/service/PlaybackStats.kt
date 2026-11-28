package dev.anilbeesetti.nextplayer.feature.player.service

import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import kotlinx.coroutines.guava.await

@OptIn(UnstableApi::class)
internal data class PlaybackStats(
    val video: Format?,
    val audio: Format?,
    val videoDecoder: String?,
    val audioDecoder: String?,
    val droppedFrames: Int?,
    val bufferedMs: Long,
) {
    fun toBundle(): Bundle = Bundle().apply {
        putBundle(
            "video",
            video?.toStatsBundle(),
        )
        putBundle(
            "audio",
            audio?.toStatsBundle(),
        )
        putString(
            "videoDecoder",
            videoDecoder,
        )
        putString(
            "audioDecoder",
            audioDecoder,
        )
        droppedFrames?.let {
            putInt(
                "droppedFrames",
                it,
            )
        }
        putLong(
            "bufferedMs",
            bufferedMs,
        )
    }

    companion object {
        fun fromBundle(extras: Bundle): PlaybackStats = PlaybackStats(
            video = extras.getBundle("video")?.let(Format::fromBundle),
            audio = extras.getBundle("audio")?.let(Format::fromBundle),
            videoDecoder = extras.getString("videoDecoder"),
            audioDecoder = extras.getString("audioDecoder"),
            droppedFrames = extras.getInt(
                "droppedFrames",
                -1,
            ).takeIf { it >= 0 },
            bufferedMs = extras.getLong("bufferedMs"),
        )
    }
}

@OptIn(UnstableApi::class)
private fun Format.toStatsBundle(): Bundle = buildUpon()
    .setMetadata(null)
    .setDrmInitData(null)
    .setInitializationData(emptyList())
    .build()
    .toBundle()

@OptIn(UnstableApi::class)
internal fun ExoPlayer.playbackStats(videoDecoder: String?, audioDecoder: String?): Bundle {
    val video = videoFormat
    val audio = audioFormat
    val counters = videoDecoderCounters
    counters?.ensureUpdated()
    return PlaybackStats(
        video = video,
        audio = audio,
        videoDecoder = videoDecoder.takeIf { video != null },
        audioDecoder = audioDecoder.takeIf { audio != null },
        droppedFrames = counters?.droppedBufferCount?.takeIf { video != null },
        bufferedMs = totalBufferedDuration,
    ).toBundle()
}

internal suspend fun MediaController.getPlaybackStats(): PlaybackStats? {
    val command = CustomCommands.GET_PLAYBACK_STATS.sessionCommand
    if (!isConnected || !isSessionCommandAvailable(command)) return null
    val result = sendCustomCommand(
        command,
        Bundle.EMPTY,
    ).await()
    return if (result.resultCode == SessionResult.RESULT_SUCCESS) {
        PlaybackStats.fromBundle(result.extras)
    } else {
        null
    }
}
