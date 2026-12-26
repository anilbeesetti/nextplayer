package dev.anilbeesetti.nextplayer.feature.player

import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.anilbeesetti.cast.CastMediaStatus
import dev.anilbeesetti.cast.CastPlaybackState
import dev.anilbeesetti.cast.CastSession
import dev.anilbeesetti.cast.CastTrack
import dev.anilbeesetti.cast.CastTrackType
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.cast.DirectCastPlayer
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@UnstableApi
@RunWith(AndroidJUnit4::class)
class CastTrackControlsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun expandedControlsChangeReceiverAudioAndTurnSubtitlesOff() {
        val output = ByteArrayOutputStream()
        val channel = CastSession(InetAddress.getLoopbackAddress())
        // Feed receiver status directly and capture the commands sent on the channel.
        CastSession::class.java.getDeclaredField("output").apply {
            isAccessible = true
            set(
                channel,
                DataOutputStream(output),
            )
        }
        CastSession::class.java.getDeclaredField("mediaSessionId").apply {
            isAccessible = true
            set(
                channel,
                1,
            )
        }
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        val status = CastMediaStatus(
            state = CastPlaybackState.PAUSED,
            positionMs = 1_000,
            durationMs = 60_000,
            idleReason = null,
            tracks = listOf(
                CastTrack(
                    1,
                    CastTrackType.AUDIO,
                    "English",
                    "en",
                ),
                CastTrack(
                    2,
                    CastTrackType.AUDIO,
                    "Japanese",
                    "ja",
                ),
                CastTrack(
                    3,
                    CastTrackType.TEXT,
                    "Captions",
                    "en",
                ),
            ),
            activeTrackIds = setOf(
                1,
                3,
            ),
        )
        val player = composeRule.runOnUiThread {
            DirectCastPlayer(
                mediaItem = MediaItem.fromUri("file:///video.mp4"),
                fallbackDuration = 60_000,
                startPosition = 1_000,
                channel = channel,
                scope = scope,
                startPlaying = false,
                onFailure = { throw it },
            ).apply { update(status) }
        }
        val session = composeRule.runOnUiThread {
            MediaSession.Builder(
                composeRule.activity,
                player,
            ).build()
        }
        val controllerFuture = composeRule.runOnUiThread {
            MediaController.Builder(
                composeRule.activity,
                session.token,
            ).buildAsync()
        }
        try {
            val controller = controllerFuture.get(
                5,
                TimeUnit.SECONDS,
            )
            composeRule.setContent {
                NextPlayerTheme {
                    PlaybackOverlayContent(
                        player = controller,
                        snapshot = PlaybackSnapshot.from(controller),
                        presentation = PlaybackPresentation(connection = PlaybackConnection.CAST),
                        expanded = true,
                        onExpandedChanged = {},
                        compactBottom = 0.dp,
                        compactStart = 0.dp,
                        hidden = false,
                        focusRequester = remember { FocusRequester() },
                        onCompactHeightChanged = {},
                        onDismissPlayback = {},
                        onCommand = {},
                        onStop = {},
                        onWatchVideo = {},
                    )
                }
            }
            val controls = listOf(
                R.string.player_controls_shuffle,
                R.string.player_controls_repeat,
                R.string.audio,
                R.string.subtitle,
                R.string.stop_player_session,
            ).map { composeRule.onNodeWithContentDescription(composeRule.activity.getString(it)) }
            val bounds = controls.map { it.getUnclippedBoundsInRoot() }
            assertTrue(bounds.zipWithNext().all { (left, right) -> left.right < right.left })
            assertTrue(bounds.all { it.top == bounds.first().top })
            val pixelInDp = with(composeRule.density) { 1.toDp().value }
            bounds.forEach { button ->
                assertEquals(
                    48f,
                    (button.bottom - button.top).value,
                    pixelInDp,
                )
            }
            assertEquals(
                bounds.minOf { it.right.value - it.left.value },
                bounds.maxOf { it.right.value - it.left.value },
                1f,
            )
            controls[2].performClick()
            composeRule.onNodeWithText(
                "Japanese",
                substring = true,
            ).performClick()
            composeRule.waitUntil {
                output.toString("UTF-8").contains(""""activeTrackIds":[3,2]""")
            }
            composeRule.runOnIdle {
                player.update(
                    status.copy(
                        activeTrackIds = setOf(
                            3,
                            2,
                        ),
                    ),
                )
            }

            controls[3].performClick()
            val disableSubtitles = composeRule.activity.getString(R.string.disable)
            composeRule.onNodeWithText(disableSubtitles).performClick()
            composeRule.waitUntil { output.toString("UTF-8").contains(""""activeTrackIds":[2]""") }
        } finally {
            composeRule.runOnUiThread {
                MediaController.releaseFuture(controllerFuture)
                session.release()
                player.release()
            }
            scope.cancel()
            channel.close()
        }
    }
}
