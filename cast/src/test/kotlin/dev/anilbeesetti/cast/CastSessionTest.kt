package dev.anilbeesetti.cast

import com.google.protobuf.CodedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CastSessionTest {
    @Test
    fun recoveryAllowsIdleReceiverOrPreviouslyServedMedia() {
        val previousUrl = "http://localhost/video.mp4"
        fun canRecover(status: String) =
            Json.parseToJsonElement(status).jsonObject.canRecoverMedia(previousUrl)

        assertTrue(canRecover("""{"type":"MEDIA_STATUS","status":[]}"""))
        assertTrue(
            canRecover(
                """{"type":"MEDIA_STATUS","status":[{"media":{"contentId":"$previousUrl"}}]}""",
            ),
        )
        assertTrue(
            canRecover(
                """{"type":"MEDIA_STATUS","status":[{"extendedStatus":{"media":{"contentId":"$previousUrl"}}}]}""",
            ),
        )
        assertFalse(
            canRecover(
                """{"type":"MEDIA_STATUS","status":[{"media":{"contentId":"http://tv/other.mp4"}}]}""",
            ),
        )
        assertFalse(canRecover("""{"type":"MEDIA_STATUS","status":[{"mediaSessionId":2}]}"""))
        assertFalse(canRecover("""{"type":"INVALID_REQUEST"}"""))
    }

    @Test
    fun distinguishesIdleReceiverFromReplacementApp() {
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                ByteArrayOutputStream(),
                """{"type":"RECEIVER_STATUS","status":{"volume":{"level":0.3}}}""",
            )
            assertThrows(CastReceiverIdleException::class.java) { session.readStatus() }
        }
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                ByteArrayOutputStream(),
                """{"type":"RECEIVER_STATUS","status":{"applications":[{"sessionId":"other-session"}]}}""",
            )
            val failure = assertThrows(IOException::class.java) { session.readStatus() }
            assertFalse(failure is CastReceiverIdleException)
        }
    }

    @Test
    fun receiverVolumeChangesAccumulateAndReconcileWithReceiverStatus() {
        val output = ByteArrayOutputStream()
        val updates = mutableListOf<CastReceiverVolume?>()
        val apps = """[{"sessionId":"receiver-session"}]"""
        val media =
            """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":1,"playerState":"PLAYING"}]}"""
        fun volume(level: Double, muted: Boolean = false, id: Int = 0, control: String = "master") =
            """{"type":"RECEIVER_STATUS","requestId":$id,"status":{"applications":$apps,"volume":{"level":$level,"muted":$muted,"controlType":"$control"}}}"""

        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                output,
                volume(0.4),
                media,
                volume(0.45, id = 1),
                media,
                volume(0.49, muted = true, id = 2),
                media,
                volume(0.54, control = "fixed"),
                media,
            )
            session.readStatus(updates::add)
            session.adjustReceiverVolume(5)
            session.readStatus(updates::add)
            session.adjustReceiverVolume(5)
            session.adjustReceiverVolume(5)
            session.readStatus(updates::add)
            session.adjustReceiverVolume(5)
            session.setReceiverVolume(110)
            session.setReceiverMuted(false)
            session.readStatus(updates::add)
            session.adjustReceiverVolume(-5)
        }

        assertEquals(
            listOf(
                CastReceiverVolume(40, false),
                CastReceiverVolume(45, false),
                CastReceiverVolume(49, true),
                null,
            ),
            updates,
        )
        val commands = output.toString(Charsets.UTF_8.name())
        assertEquals(6, Regex("SET_VOLUME").findAll(commands).count())
        for (level in listOf(0.45, 0.5, 0.55, 0.6, 1.0)) {
            assertTrue(commands.contains("""{"level":$level}"""))
        }
        assertTrue(commands.contains("""{"muted":false}"""))
        assertTrue(commands.contains("urn:x-cast:com.google.cast.receiver"))
    }

    @Test
    fun disconnectReadsPendingReplayAcknowledgement() {
        val m =
            replayTeardown(
                """{"type":"MEDIA_STATUS","requestId":1,"status":[{"mediaSessionId":2,"playerState":"PLAYING"}]}""",
            )
        assertTrue(m, m.contains("\"type\":\"STOP\"") && m.contains("\"mediaSessionId\":2"))
    }

    @Test
    fun disconnectHandlesExtendedLoadingStatus() {
        val m = replayTeardown(
            """{"type":"MEDIA_STATUS","requestId":0,"status":[{"mediaSessionId":2,"playerState":"IDLE","extendedStatus":{"playerState":"LOADING","mediaSessionId":2,"media":{"contentId":"http://localhost/video.mp4"}}}]}""",
            """{"type":"MEDIA_STATUS","requestId":1,"status":[{"mediaSessionId":2,"playerState":"PLAYING"}]}""",
        )
        assertTrue(
            "STOP sent: [" + m + "]",
            m.contains("\"type\":\"STOP\"") && m.contains("\"mediaSessionId\":2"),
        )
    }

    @Test
    fun takeoverAfterCompletionIsNotAFailure() {
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                ByteArrayOutputStream(),
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":1,"playerState":"IDLE","idleReason":"FINISHED"}]}""",
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":2,"playerState":"PLAYING"}]}""",
            )
            session.readStatus()
            assertThrows(CastReceiverFinishedException::class.java) { session.readStatus() }
        }
    }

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
    fun rejectedTrackEditLeavesPlaybackActiveAndReportsOnlyTheMatchingRequest() {
        val output = ByteArrayOutputStream()
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                output,
                """{"type":"INVALID_REQUEST","requestId":1,"reason":"INVALID_PARAMS"}""",
                """{"type":"INVALID_REQUEST","requestId":2,"reason":"INVALID_PARAMS"}""",
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":1,"playerState":"PLAYING","activeTrackIds":[7]}]}""",
            )
            var obsoleteEditRejected = false
            var latestEditRejected = false
            session.setActiveTracks(setOf(8)) { obsoleteEditRejected = true }
            session.setActiveTracks(setOf(9)) { latestEditRejected = true }

            val status = session.readStatus()
            assertEquals(CastPlaybackState.PLAYING, status.state)
            assertEquals(setOf(7L), status.activeTrackIds)
            assertFalse(obsoleteEditRejected)
            assertTrue(latestEditRejected)
        }
    }

    @Test
    fun rejectedAudioReplacementKeepsThePreviousMediaSession() {
        val output = ByteArrayOutputStream()
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                output,
                """{"type":"LOAD_FAILED","requestId":1}""",
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":1,"playerState":"PAUSED","currentTime":12.5}]}""",
            )
            var rejected = false
            session.replaceMedia(
                CastMedia("http://localhost/audio/2", "video/x-matroska"),
                positionMs = 12_000,
                autoplay = false,
                onRejected = { rejected = true },
            )
            val status = session.readStatus()
            assertTrue(rejected)
            assertEquals(CastPlaybackState.PAUSED, status.state)
            assertEquals(12_500L, status.positionMs)
            output.reset()
            session.play()
            assertTrue(output.toString(Charsets.UTF_8).contains(""""mediaSessionId":1"""))
        }
    }

    @Test
    fun disconnectStopsThePreviousSessionWhenReplacementIsRejected() {
        val output = ByteArrayOutputStream()
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                output,
                """{"type":"LOAD_FAILED","requestId":1}""",
                """{"type":"MEDIA_STATUS","status":[{"mediaSessionId":1,"playerState":"PAUSED"}]}""",
            )
            session.replaceMedia(
                CastMedia("http://localhost/audio/2", "video/x-matroska"),
                positionMs = 0,
                autoplay = false,
                onRejected = {},
            )

            session.disconnect()
            val messages = output.toString(Charsets.UTF_8)
            assertTrue(messages.contains(""""type":"STOP","mediaSessionId":1"""))
        }
    }

    @Test
    fun audioReplacementKeepsPositionPauseStateAndSubtitleTracks() {
        val output = ByteArrayOutputStream()
        CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(
                output,
                """{"type":"MEDIA_STATUS","requestId":1,"status":[{"mediaSessionId":2,"playerState":"PAUSED"}]}""",
            )
            val url = "http://localhost/audio/2"
            val media = CastMedia(
                url = url,
                mimeType = "video/x-matroska",
                subtitles = listOf(
                    CastSubtitle(100, "http://localhost/english.vtt", "English", "en"),
                ),
                activeSubtitleIds = setOf(100),
            )
            session.replaceMedia(media, positionMs = 12_000, autoplay = false)
            val load = output.toString(Charsets.UTF_8)
            assertTrue(load.contains(""""contentId":"$url""""))
            assertTrue(load.contains(""""currentTime":12.0"""))
            assertTrue(load.contains(""""autoplay":false"""))
            assertTrue(load.contains(""""trackContentType":"text/vtt""""))
            assertTrue(load.contains(""""activeTrackIds":[100]"""))
            val status = session.readStatus()
            assertEquals(url, status.loadedMediaUrl)
            assertEquals(setOf(100L), status.activeTrackIds)
            assertEquals(url, session.recoveryTarget()?.mediaUrl)
            output.reset()
            session.setActiveTracks(emptySet())
            val edit = output.toString(Charsets.UTF_8)
            assertTrue(edit.contains(""""type":"EDIT_TRACKS_INFO""""))
            assertTrue(edit.contains(""""mediaSessionId":2"""))
            assertTrue(edit.contains(""""activeTrackIds":[]"""))
        }
    }

    @Test
    fun disconnectWaitsForReplayAcknowledgedAfterTheOldTimeout() {
        val loopback = InetAddress.getLoopbackAddress()
        val output = ByteArrayOutputStream()
        val workers = Executors.newFixedThreadPool(2)
        try {
            ServerSocket(0, 1, loopback).use { server ->
                CastSession(loopback, server.localPort).use { session ->
                    val socket = CastSession::class.java.getDeclaredField(
                        "rawSocket",
                    ).let { field ->
                        field.isAccessible = true
                        field.get(session) as Socket
                    }
                    socket.connect(InetSocketAddress(loopback, server.localPort))
                    server.accept().use { receiver ->
                        session.installMediaStatusFrames(
                            output,
                            """{"type":"MEDIA_STATUS","requestId":1,"status":[{"mediaSessionId":1,"playerState":"PAUSED"}]}""",
                        )
                        session.setField("mediaSessionId", null)
                        session.load(CastMedia("http://localhost/video.mp4", "video/mp4"))
                        val reading = CountDownLatch(2)
                        val input = object : FilterInputStream(socket.getInputStream()) {
                            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                                reading.countDown()
                                return super.read(bytes, offset, length)
                            }
                        }
                        session.setField("input", DataInputStream(input))
                        val ack = statusFrames(
                            """{"type":"MEDIA_STATUS","requestId":2,"status":[{"mediaSessionId":2,"playerState":"PLAYING"}]}""",
                        )
                        val receiverOutput = receiver.getOutputStream()
                        receiverOutput.write(ack, 0, 2)
                        val status = workers.submit<CastMediaStatus> { session.readStatus() }
                        assertTrue(reading.await(2, TimeUnit.SECONDS))
                        session.replay()
                        val stop = workers.submit { session.disconnect() }
                        assertThrows(TimeoutException::class.java) {
                            stop.get(16, TimeUnit.SECONDS)
                        }

                        receiverOutput.write(ack, 2, ack.size - 2)
                        assertEquals(
                            CastPlaybackState.PLAYING,
                            status.get(3, TimeUnit.SECONDS).state,
                        )
                        stop.get(3, TimeUnit.SECONDS)
                        val sent = output.toString(Charsets.UTF_8)
                        assertTrue(sent.contains("\"type\":\"STOP\""))
                        assertTrue(sent.contains("\"mediaSessionId\":2"))
                    }
                }
            }
        } finally {
            workers.shutdownNow()
        }
    }

    @Test
    fun disconnectWithoutReplayAcknowledgementDoesNotStopTheOldMediaId() {
        assertEquals("", replayTeardown())
    }

    private fun replayTeardown(vararg frames: String): String {
        val output = ByteArrayOutputStream()
        return CastSession(InetAddress.getLoopbackAddress()).use { session ->
            session.installMediaStatusFrames(output, *frames)
            session.setField("loadedMedia", CastMedia("http://localhost/video.mp4", "video/mp4"))
            session.replay()
            output.reset()
            session.disconnect()
            output.toString(Charsets.UTF_8)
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
        setField("input", DataInputStream(ByteArrayInputStream(statusFrames(*frames))))
        setField("output", DataOutputStream(output))
        setField("receiverSessionId", "receiver-session")
        setField("mediaSessionId", 1)
    }

    private fun statusFrames(vararg frames: String): ByteArray {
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
        return input.toByteArray()
    }

    private fun CastSession.setField(name: String, value: Any?) {
        CastSession::class.java.getDeclaredField(name).apply {
            isAccessible = true
        }.set(this, value)
    }
}
