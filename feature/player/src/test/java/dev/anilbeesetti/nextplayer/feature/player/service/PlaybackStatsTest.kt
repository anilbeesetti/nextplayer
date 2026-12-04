package dev.anilbeesetti.nextplayer.feature.player.service

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackStatsTest {
    @Test
    fun audioOnlySnapshotPreservesAbsentVideoCounters() {
        val stats = PlaybackStats(
            video = null,
            audio = Format.Builder()
                .setSampleMimeType(MimeTypes.AUDIO_AAC)
                .setSampleRate(48_000)
                .setChannelCount(2)
                .build(),
            videoDecoder = null,
            audioDecoder = "c2.android.aac.decoder",
            droppedFrames = null,
            bufferedMs = 1_500,
        )

        assertEquals(
            stats,
            PlaybackStats.fromBundle(stats.toBundle()),
        )
    }

    @Test
    fun preservesFrameTimingAndBufferStateIncludingZeroCounters() {
        val stats = PlaybackStats(
            video = Format.Builder()
                .setSampleMimeType(MimeTypes.VIDEO_H264)
                .setWidth(960)
                .setHeight(540)
                .setFrameRate(30f)
                .build(),
            audio = null,
            videoDecoder = "c2.android.avc.decoder",
            audioDecoder = null,
            droppedFrames = 0,
            bufferedMs = 1_500,
            renderedFrames = 64,
            skippedFrames = 0,
            maxConsecutiveDroppedFrames = 0,
            meanFrameOffsetMs = -2.75,
            positionMs = 2_000,
            bufferedPositionMs = 3_500,
            isLoading = true,
            playbackState = Player.STATE_BUFFERING,
        )

        assertEquals(
            stats,
            PlaybackStats.fromBundle(stats.toBundle()),
        )
    }
}
