package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackStats
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackStatsPagesTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun selectedVideoAndAudioShowTheirOwnFormatDetails() {
        val stats = PlaybackStats(
            video = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264)
                .setWidth(960).setHeight(540).build(),
            audio = Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AAC)
                .setSampleRate(48_000).build(),
            videoDecoder = null,
            audioDecoder = null,
            droppedFrames = null,
            bufferedMs = 0,
        )
        composeRule.setContent {
            Column {
                TrackStats(
                    player = rememberPreviewPlayer(),
                    stats = stats,
                )
            }
        }

        composeRule.onNodeWithText("Video").assertIsDisplayed()
        composeRule.onNodeWithText("960 × 540").assertIsDisplayed()
        composeRule.onNodeWithText("Audio").assertIsDisplayed()
        composeRule.onNodeWithText("48000 Hz").assertIsDisplayed()
    }
}
