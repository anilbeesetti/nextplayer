package dev.anilbeesetti.nextplayer.feature.player.cast

import android.net.Uri
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import dev.anilbeesetti.cast.CastIdleReason
import dev.anilbeesetti.cast.CastMedia
import dev.anilbeesetti.cast.CastMediaStatus
import dev.anilbeesetti.cast.CastPlaybackState
import dev.anilbeesetti.cast.CastSession
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
class DirectCastPlayerTest {
    private fun CastSession.set(name: String, value: Any) =
        CastSession::class.java.getDeclaredField(name).apply {
            isAccessible = true
        }.set(
            this,
            value,
        )

    private fun fixture(block: (DirectCastPlayer, ByteArrayOutputStream) -> Unit) {
        val out = ByteArrayOutputStream()
        val channel = CastSession(InetAddress.getLoopbackAddress())
        channel.set(
            "output",
            DataOutputStream(out),
        )
        channel.set(
            "receiverSessionId",
            "r",
        )
        channel.set(
            "mediaSessionId",
            1,
        )
        channel.set(
            "loadedMedia",
            CastMedia(
                "http://x/v.mp4",
                "video/mp4",
            ),
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val player = DirectCastPlayer(
            MediaItem.Builder().setMediaId("a").setUri("file:///a.mp4").build(),
            60_000,
            0,
            channel,
            scope,
            startPlaying = true,
        ) {
            throw it
        }
        try {
            block(
                player,
                out,
            )
        } finally {
            player.release()
            scope.cancel()
            channel.close()
        }
    }
    private fun waitFor(out: ByteArrayOutputStream): String {
        repeat(100) {
            shadowOf(Looper.getMainLooper()).idle()
            if (out.size() >
                0
            ) {
                return out.toString("UTF-8")
            }
            Thread.sleep(20)
        }
        return ""
    }
    private val finished = CastMediaStatus(
        CastPlaybackState.IDLE,
        null,
        60_000,
        CastIdleReason.FINISHED,
    )

    @Test fun seekAfterEndThroughPlayer() = fixture { p, out ->
        p.update(finished)
        p.seekTo(9_000)
        p.play()
        val m = waitFor(out)
        assertTrue(
            m,
            m.contains("\"currentTime\":9.0"),
        )
    }

    @Test fun seekAfterEndThroughSessionController() = fixture { p, out ->
        p.update(finished)
        val context = RuntimeEnvironment.getApplication()
        val session = MediaSession.Builder(
            context,
            p,
        ).build()
        val future = MediaController.Builder(
            context,
            session.token,
        ).buildAsync()
        repeat(100) {
            shadowOf(Looper.getMainLooper()).idle()
            if (!future.isDone) Thread.sleep(10)
        }
        val c = future.get(
            1,
            TimeUnit.SECONDS,
        )
        assertEquals(
            Player.STATE_ENDED,
            c.playbackState,
        )
        c.seekTo(9_000)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(
            9_000,
            p.currentPosition,
        )
        c.play()
        val m = waitFor(out)
        c.release()
        session.release()
        assertTrue(
            m,
            m.contains("\"currentTime\":9.0"),
        )
    }

    @Test fun initialBufferingKeepsPlayIntent() = fixture { p, _ ->
        p.update(
            CastMediaStatus(
                CastPlaybackState.BUFFERING,
                0,
                60_000,
                null,
            ),
        )
        assertTrue(p.playWhenReady)
    }

    @Test fun manifestAliasesRejected() {
        val item = MediaItem.Builder().setUri(Uri.parse("content://p/1")).build()
        val accepted = listOf(
            "application/x-mpegURL",
            "application/x-mpegurl",
            "application/vnd.apple.mpegurl",
            "audio/mpegurl",
            "audio/x-mpegurl",
            "application/dash+xml",
        ).filter {
            item.canCastDirectly(it)
        }
        assertEquals(
            emptyList<String>(),
            accepted,
        )
    }
}
