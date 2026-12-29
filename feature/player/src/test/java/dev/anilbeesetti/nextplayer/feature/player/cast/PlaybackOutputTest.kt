package dev.anilbeesetti.nextplayer.feature.player.cast

import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import java.net.InetAddress
import java.net.ServerSocket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class PlaybackOutputTest {
    @Test
    fun localQueueChangeCancelsConnectingEvenForADuplicateMediaId() {
        verifyInterruptedTransfer {
            seekTo(
                1,
                1_000,
            )
        }
    }

    @Test
    fun localPlayCancelsConnectingAndKeepsPhonePlaying() {
        verifyInterruptedTransfer(expectPlaying = true) { play() }
    }

    private fun verifyInterruptedTransfer(
        expectPlaying: Boolean = false,
        interrupt: ExoPlayer.() -> Unit,
    ) {
        val context = RuntimeEnvironment.getApplication()
        val connection = mutableListOf<PlaybackConnection>()
        val player = ExoPlayer.Builder(context).build()
        val output = PlaybackOutput(
            context = context,
            localPlayer = player,
            subtitleTextEncoding = { "" },
            dataSourceFactory = DefaultDataSource.Factory(context),
            onPlayerChanged = {
                error("The receiver cannot take over after local playback changed")
            },
            onPresentationChanged = { connection.add(it.connection) },
        )
        try {
            val item = MediaItem.Builder().setMediaId("same").setUri("file:///video.mp4").build()
            player.setMediaItems(
                listOf(
                    item,
                    item,
                ),
            )
            ServerSocket(
                0,
                1,
                InetAddress.getLoopbackAddress(),
            ).use { receiver ->
                assertTrue(
                    output.connect(
                        CastEndpoint(
                            "127.0.0.1",
                            receiver.localPort,
                            "TV",
                        ),
                    ),
                )
                assertEquals(
                    PlaybackConnection.CONNECTING,
                    connection.last(),
                )
                player.interrupt()
                shadowOf(Looper.getMainLooper()).idle()
                assertEquals(
                    PlaybackConnection.LOCAL,
                    connection.last(),
                )
                assertEquals(
                    expectPlaying,
                    player.playWhenReady,
                )
            }
        } finally {
            output.release()
            player.release()
        }
    }
}
