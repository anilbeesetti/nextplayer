package dev.anilbeesetti.nextplayer.feature.player

import android.media.AudioManager
import android.media.VolumeProvider
import android.media.session.MediaController
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.anilbeesetti.cast.CastMediaStatus
import dev.anilbeesetti.cast.CastPlaybackState
import dev.anilbeesetti.cast.CastReceiverVolume
import dev.anilbeesetti.cast.CastSession
import dev.anilbeesetti.nextplayer.feature.player.cast.DirectCastPlayer
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.InetAddress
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
class CastVolumeTest {
    @get:Rule
    val activityRule = ActivityScenarioRule(ComponentActivity::class.java)

    @Test
    fun hardwareVolumeCommandsFollowTheMediaSessionPlayer() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val output = ByteArrayOutputStream()
        val scope = CoroutineScope(Dispatchers.Main.immediate)
        CastSession(InetAddress.getLoopbackAddress()).use { channel ->
            // Seed an active receiver and capture wire commands without a physical Cast device.
            mapOf(
                "output" to DataOutputStream(output),
                "receiverSessionId" to "receiver-session",
                "receiverVolume" to CastReceiverVolume(
                    40,
                    false,
                ),
            ).forEach { (name, value) ->
                CastSession::class.java.getDeclaredField(name).apply {
                    isAccessible = true
                    set(
                        channel,
                        value,
                    )
                }
            }

            lateinit var local: ExoPlayer
            lateinit var remote: DirectCastPlayer
            lateinit var session: MediaSession
            lateinit var controller: MediaController
            instrumentation.runOnMainSync {
                local = ExoPlayer.Builder(context).build()
                remote = DirectCastPlayer(
                    MediaItem.fromUri("file:///video.mp4"),
                    fallbackDuration = 60_000,
                    startPosition = 0,
                    channel = channel,
                    scope = scope,
                    startPlaying = true,
                    onFailure = { throw it },
                )
                remote.update(
                    CastMediaStatus(
                        CastPlaybackState.PLAYING,
                        0,
                        60_000,
                        null,
                    ),
                )
                session = MediaSession.Builder(
                    context,
                    local,
                ).build()
                controller = MediaController(
                    context,
                    session.platformToken,
                )
            }
            try {
                val phoneAudio = context.getSystemService(AudioManager::class.java)
                val phoneVolume = phoneAudio.getStreamVolume(AudioManager.STREAM_MUSIC)
                assertEquals(
                    MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL,
                    controller.playbackInfo?.playbackType,
                )
                activityRule.scenario.onActivity { activity ->
                    session.player = remote
                    activity.mediaController = controller
                }
                assertEquals(
                    MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE,
                    controller.playbackInfo?.playbackType,
                )
                assertEquals(
                    VolumeProvider.VOLUME_CONTROL_ABSOLUTE,
                    controller.playbackInfo?.volumeControl,
                )
                assertEquals(
                    40,
                    controller.playbackInfo?.currentVolume,
                )

                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_VOLUME_UP)
                waitForLevel(
                    output,
                    0.45,
                )
                assertEquals(
                    phoneVolume,
                    phoneAudio.getStreamVolume(AudioManager.STREAM_MUSIC),
                )

                instrumentation.runOnMainSync {
                    remote.updateReceiverVolume(
                        CastReceiverVolume(
                            45,
                            false,
                        ),
                    )
                    remote.update(
                        CastMediaStatus(
                            CastPlaybackState.PAUSED,
                            0,
                            60_000,
                            null,
                        ),
                    )
                }
                // Let Android's provisional keypress value settle to the receiver's level.
                for (attempt in 1..100) {
                    if (controller.playbackInfo?.currentVolume == 45) break
                    Thread.sleep(20)
                }
                assertEquals(
                    45,
                    controller.playbackInfo?.currentVolume,
                )
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_VOLUME_DOWN)
                waitForLevel(
                    output,
                    0.4,
                )
                assertEquals(
                    phoneVolume,
                    phoneAudio.getStreamVolume(AudioManager.STREAM_MUSIC),
                )

                activityRule.scenario.onActivity { activity ->
                    session.player = local
                    activity.mediaController = null
                }
                assertEquals(
                    MediaController.PlaybackInfo.PLAYBACK_TYPE_LOCAL,
                    controller.playbackInfo?.playbackType,
                )
            } finally {
                instrumentation.runOnMainSync {
                    session.release()
                    remote.release()
                    local.release()
                    scope.cancel()
                }
            }
        }
    }

    private fun waitForLevel(output: ByteArrayOutputStream, level: Double) {
        val payload = """"volume":{"level":$level}"""
        repeat(100) {
            if (output.toString(Charsets.UTF_8.name()).contains(payload)) return
            Thread.sleep(20)
        }
        val commands = output.toString(Charsets.UTF_8.name())
        assertTrue(
            commands,
            commands.contains(payload),
        )
    }
}
