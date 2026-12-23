package dev.anilbeesetti.cast

import com.google.protobuf.CodedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CastSessionTest {
    @Test
    fun replacedMediaReleasesSenderWithoutStoppingReceiver() {
        val output = ByteArrayOutputStream()
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                output,
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":2,"playerState":"PLAYING"}]}""",
            )

            val error = assertThrows(IOException::class.java) { session.readStatus() }
            assertEquals("Cast media was replaced or cleared", error.message)
            session.disconnect()
            assertEquals(0, output.size())
        }
    }

    @Test
    fun emptyStatusAfterFinishedKeepsReplayAvailable() {
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            val finished =
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":1,"playerState":"IDLE","idleReason":"FINISHED"}]}"""
            session.installMediaStatusFrames(
                ByteArrayOutputStream(),
                finished,
                """{"type":"MEDIA_STATUS","status":[]}""",
                finished,
            )

            assertEquals(CastIdleReason.FINISHED, session.readStatus().idleReason)
            assertEquals(CastIdleReason.FINISHED, session.readStatus().idleReason)
        }
    }

    @Test
    fun emptyStatusDuringPlaybackReleasesSenderWithoutStoppingReceiver() {
        val output = ByteArrayOutputStream()
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                output,
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":1,"playerState":"PLAYING"}]}""",
                """{"type":"MEDIA_STATUS","status":[]}""",
            )

            assertEquals(CastPlaybackState.PLAYING, session.readStatus().state)
            val error = assertThrows(IOException::class.java) { session.readStatus() }
            assertEquals("Cast media was replaced or cleared", error.message)
            session.disconnect()
            assertEquals(0, output.size())
        }
    }

    @Test
    fun failedReplayDoesNotStopAnotherSendersReplacement() {
        val output = ByteArrayOutputStream()
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                output,
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":2,"playerState":"PLAYING"}]}""",
                """{"type":"LOAD_FAILED","requestId":1}""",
            )
            session.setField("loadedMedia", CastMedia("http://localhost/video.mp4", "video/mp4"))
            session.replay()

            val error = assertThrows(IOException::class.java) { session.readStatus() }
            assertEquals("The receiver could not replay this media", error.message)
            output.reset()
            session.disconnect()
            assertEquals(0, output.size())
        }
    }

    @Test
    fun receiverClosingAfterCompletionIsNotAPlaybackFailure() {
        val output = ByteArrayOutputStream()
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                output,
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":1,"playerState":"IDLE","idleReason":"FINISHED"}]}""",
                """{"type":"RECEIVER_STATUS","status":{"applications":[]}}""",
            )
            assertEquals(CastIdleReason.FINISHED, session.readStatus().idleReason)
            assertThrows(CastReceiverFinishedException::class.java) { session.readStatus() }
            session.disconnect()
            assertEquals(0, output.size())
        }
    }

    @Test
    fun replayLoadsAtRequestedPositionAndAcceptsTheNewMediaSession() {
        val output = ByteArrayOutputStream()
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                output,
                """{"type":"MEDIA_STATUS","requestId":1,"status":[{"mediaSessionId":2,"playerState":"PLAYING"}]}""",
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":2,"playerState":"PAUSED"}]}""",
            )
            session.setField("loadedMedia", CastMedia("http://localhost/video.mp4", "video/mp4"))
            session.replay(9_000)
            assertTrue(output.toString(Charsets.UTF_8).contains("\"currentTime\":9.0"))
            assertEquals(CastPlaybackState.PLAYING, session.readStatus().state)
            assertEquals(CastPlaybackState.PAUSED, session.readStatus().state)
        }
    }

    @Test
    fun disconnectDuringUnacknowledgedReplayStopsOnlyItsMediaSession() {
        val output = ByteArrayOutputStream()
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(output)
            session.setField("loadedMedia", CastMedia("http://localhost/video.mp4", "video/mp4"))
            session.replay()
            output.reset()
            session.disconnect()
            val message = output.toString(Charsets.UTF_8)
            assertTrue(message.contains("urn:x-cast:com.google.cast.media"))
            assertTrue(message.contains("\"type\":\"STOP\""))
            assertTrue(message.contains("\"mediaSessionId\":1"))
        }
    }

    @Test
    fun closingUnblocksAnInProgressHandshake() {
        val loopback = InetAddress.getLoopbackAddress()
        ServerSocket(
            0,
            1,
            loopback,
        ).use { server ->
            server.soTimeout = 5_000
            val worker = Executors.newSingleThreadExecutor()
            try {
                CastSession(
                    loopback,
                    server.localPort,
                ).use { session ->
                    val opening = worker.submit<InetAddress> { session.open() }
                    server.accept().use {
                        session.close()
                        val error = assertThrows(ExecutionException::class.java) {
                            opening.get(
                                5,
                                TimeUnit.SECONDS,
                            )
                        }
                        assertTrue(error.cause is IOException)
                    }
                }
            } finally {
                worker.shutdownNow()
            }
        }
    }

    // Feed receiver frames at the existing stream boundary without a TLS handshake.
    private fun CastSession.installMediaStatusFrames(
        output: ByteArrayOutputStream,
        vararg frames: String,
    ) {
        val input = ByteArrayOutputStream()
        DataOutputStream(input).use { stream ->
            for (json in frames) {
                val frame = ByteArrayOutputStream()
                CodedOutputStream.newInstance(frame).apply {
                    writeString(2, "receiver-0")
                    val namespace = if (json.contains("RECEIVER_STATUS")) "receiver" else "media"
                    writeString(4, "urn:x-cast:com.google.cast.$namespace")
                    writeString(6, json)
                    flush()
                }
                stream.writeInt(frame.size())
                frame.writeTo(stream)
            }
        }
        setField("input", DataInputStream(ByteArrayInputStream(input.toByteArray())))
        setField("output", DataOutputStream(output))
        setField("receiverSessionId", "receiver-session")
        setField("mediaSessionId", 1)
    }

    private fun CastSession.setField(name: String, value: Any) {
        CastSession::class.java.getDeclaredField(name).apply {
            isAccessible = true
        }.set(this, value)
    }
}
