package dev.anilbeesetti.nextplayer

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Constraints
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.nextplayer.core.common.extensions.getLocalSubtitles
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.VideoContentScale
import dev.anilbeesetti.nextplayer.feature.player.extensions.audioDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudio
import dev.anilbeesetti.nextplayer.feature.player.extensions.externalAudioIndex
import dev.anilbeesetti.nextplayer.feature.player.extensions.ffmpegExtraction
import dev.anilbeesetti.nextplayer.feature.player.extensions.switchTrack
import dev.anilbeesetti.nextplayer.feature.player.extensions.videoDecoderMode
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import dev.anilbeesetti.nextplayer.feature.player.state.SubtitleOptionsState
import dev.anilbeesetti.nextplayer.feature.player.state.VideoZoomAndContentScaleState
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class LocalSubtitleTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Test
    fun autoDiscoverySkipsUnreadableSubtitlesAndKeepsReadableOnes() {
        val context = instrumentation.targetContext
        val directory = File(
            context.cacheDir,
            "unreadable-subtitle-${System.nanoTime()}",
        )
        assertTrue(directory.mkdir())
        try {
            val video = File(
                directory,
                "video.mp4",
            )
            val unreadable = File(
                directory,
                "video.ass",
            ).apply {
                writeText("[Script Info]\n")
                assertTrue(
                    setReadable(
                        false,
                        false,
                    ),
                )
            }
            val readable = File(
                directory,
                "video.srt",
            ).apply {
                writeText("1\n00:00:00,000 --> 00:00:03,500\nTest subtitle\n")
            }
            assertTrue(unreadable.isFile)
            assertFalse(unreadable.canRead())

            assertEquals(
                listOf(Uri.fromFile(readable)),
                runBlocking { video.getLocalSubtitles(context) },
            )
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun reconnectRestoresZoomWithoutReloadingHwPlusVideoWithSavedSubtitle() {
        val context = instrumentation.targetContext
        val directory = File(
            context.cacheDir,
            "zoom-subtitle-${System.nanoTime()}",
        ).apply {
            mkdirs()
        }
        val video = File(
            directory,
            "compatibility-opus.mkv",
        )
        instrumentation.context.assets.open(video.name).use { input ->
            video.outputStream().use { input.copyTo(it) }
        }
        val subtitle = File(
            directory,
            "saved.srt",
        ).apply {
            writeText("1\n00:00:00,000 --> 00:00:03,500\nTest subtitle\n\n")
        }
        val uri = Uri.fromFile(video)
        runBlocking {
            GlobalContext.get().get<MediaRepository>()
                .addExternalSubtitleToMedium(
                    uri.toString(),
                    Uri.fromFile(subtitle),
                )
        }
        val service = ComponentName(
            context,
            PlayerService::class.java,
        )
        val token = SessionToken(
            context,
            service,
        )
        lateinit var playerFuture: ListenableFuture<MediaController>
        lateinit var observerFuture: ListenableFuture<MediaController>
        onMain {
            playerFuture = MediaController.Builder(
                context,
                token,
            ).buildAsync()
            observerFuture = MediaController.Builder(
                context,
                token,
            ).buildAsync()
        }
        val player = playerFuture.get(
            10,
            TimeUnit.SECONDS,
        )
        val observer = observerFuture.get(
            10,
            TimeUnit.SECONDS,
        )
        val scope = CoroutineScope(Dispatchers.Main)
        var reconnected: MediaController? = null
        try {
            onMain {
                player.setMediaItem(
                    MediaItem.Builder().setMediaId(uri.toString()).setUri(uri).build()
                        .copy(
                            videoDecoderMode = DecoderMode.HW_PLUS,
                            videoZoom = 1.25f,
                        ),
                )
                player.prepare()
            }
            await("HW+ ready with one saved subtitle") {
                observer.playbackState == Player.STATE_READY &&
                    observer.currentMediaItem?.mediaMetadata?.ffmpegExtraction == true &&
                    observer.currentMediaItem?.localConfiguration?.subtitleConfigurations?.size == 1
            }
            onMain { player.seekTo(1_000) }
            await("video paused at 1 second") {
                observer.playbackState == Player.STATE_READY && observer.currentPosition == 1_000L
            }
            var reloaded = false
            lateinit var subtitles: SubtitleOptionsState
            onMain {
                observer.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_BUFFERING) reloaded = true
                    }
                })
                val zoom = VideoZoomAndContentScaleState(
                    player = player,
                    initialContentScale = VideoContentScale.BEST_FIT,
                    onContentScaleChanged = {},
                    coroutineScope = scope,
                )
                zoom.switchToNextVideoContentScale()
                zoom.onZoomPanGesture(
                    constraints = Constraints(),
                    panChange = Offset.Zero,
                    zoomChange = 2f,
                )
                zoom.onZoomPanGestureEnd()
                zoom.onZoomPanGesture(
                    constraints = Constraints(),
                    panChange = Offset.Zero,
                    zoomChange = 0.75f,
                )
                zoom.onZoomPanGestureEnd()
                subtitles = SubtitleOptionsState(
                    player = player,
                )
                scope.launch { subtitles.observe() }
            }
            await("subtitle timing loads") { subtitles.isTimingReady }
            onMain {
                subtitles.setDelay(200)
                subtitles.setSpeed(1.1f)
            }
            await("subtitle changes finish without replacing zoom") {
                subtitles.delayMilliseconds == 200L && subtitles.speedMultiplier == 1.1f
            }
            onMain { player.release() }
            lateinit var reconnectFuture: ListenableFuture<MediaController>
            onMain {
                reconnectFuture = MediaController.Builder(
                    context,
                    token,
                ).buildAsync()
            }
            val resumed = reconnectFuture.get(
                10,
                TimeUnit.SECONDS,
            )
            reconnected = resumed
            lateinit var resumedZoom: VideoZoomAndContentScaleState
            onMain {
                resumedZoom = VideoZoomAndContentScaleState(
                    player = resumed,
                    initialContentScale = VideoContentScale.BEST_FIT,
                    onContentScaleChanged = {},
                    coroutineScope = scope,
                )
                scope.launch { resumedZoom.observe() }
            }
            await("reconnected zoom state loads") { resumedZoom.isZoomReady }
            onMain {
                assertEquals(
                    1.5f,
                    resumedZoom.zoom,
                    0f,
                )
                assertFalse(
                    "Zoom changes must keep playback ready",
                    reloaded,
                )
                assertEquals(
                    1_000L,
                    observer.currentPosition,
                )
                assertEquals(
                    1,
                    observer.currentMediaItem?.localConfiguration?.subtitleConfigurations?.size,
                )
            }
        } finally {
            scope.cancel()
            onMain {
                player.release()
                reconnected?.release()
                observer.stop()
                observer.clearMediaItems()
                observer.release()
            }
            context.stopService(
                Intent(
                    context,
                    PlayerService::class.java,
                ),
            )
            directory.deleteRecursively()
        }
    }

    @Test
    fun localTracksAndDecoderChoicesSurviveReloadsAndPlaylistNavigation() {
        val context = instrumentation.targetContext
        val directory = File(
            context.cacheDir,
            "local-subtitle-test-${System.nanoTime()}",
        ).apply {
            mkdirs()
        }

        val pcm = ByteArray(size = 16_000 * 2 * 60)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray()).putInt(36 + pcm.size).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(16_000).putInt(32_000)
            .putShort(2).putShort(16).put("data".toByteArray()).putInt(pcm.size)
        val items = listOf(
            "before",
            "current",
            "after",
        ).map { name ->
            val audio = File(
                directory,
                "$name.wav",
            )
            audio.outputStream().use {
                it.write(header.array())
                it.write(pcm)
            }
            val uri = Uri.fromFile(audio)
            MediaItem.Builder().setMediaId(uri.toString()).setUri(uri).build()
        }
        lateinit var future: ListenableFuture<MediaController>
        onMain {
            future = MediaController.Builder(
                context,
                SessionToken(
                    context,
                    ComponentName(
                        context,
                        PlayerService::class.java,
                    ),
                ),
            ).buildAsync()
        }
        val player = future.get(
            10,
            TimeUnit.SECONDS,
        )
        val preferences = GlobalContext.get().get<PreferencesRepository>()
        val originalAudioFocus = preferences.playerPreferences.value.requireAudioFocus
        try {
            // The test controls a background service without a foreground activity.
            runBlocking {
                preferences.updatePlayerPreferences { it.copy(requireAudioFocus = false) }
                withTimeout(5_000) { preferences.playerPreferences.first { !it.requireAudioFocus } }
            }
            onMain {
                player.setMediaItems(
                    items,
                    1,
                    5_000,
                )
                player.prepare()
            }
            await(description = "initial playback ready") {
                player.playbackState == Player.STATE_READY
            }
            selectDecoder(
                player = player,
                CustomCommands.SET_VIDEO_DECODER_MODE,
                CustomCommands.VIDEO_DECODER_MODE_KEY,
                DecoderMode.HARDWARE,
            )
            selectDecoder(
                player = player,
                CustomCommands.SET_AUDIO_DECODER_MODE,
                CustomCommands.AUDIO_DECODER_MODE_KEY,
                DecoderMode.HARDWARE,
            )
            val audioUri = items.first().localConfiguration!!.uri
            command(
                player = player,
                CustomCommands.ADD_AUDIO_TRACK,
                Bundle().apply {
                    putString(
                        CustomCommands.AUDIO_TRACK_URI_KEY,
                        audioUri.toString(),
                    )
                },
            )
            await(description = "external audio selected") {
                player.currentTracks.groups.any {
                    it.mediaTrackGroup.externalAudioIndex == 0 &&
                        it.isSelected
                }
            }
            onMain {
                assertEquals(
                    listOf(element = audioUri),
                    player.currentMediaItem?.mediaMetadata?.externalAudio,
                )
            }
            for ((index, playing) in listOf(
                false,
                true,
            ).withIndex()) {
                val text = "Local subtitle $index"
                val subtitleFile = File(
                    directory,
                    "$index.srt",
                ).apply {
                    writeText(text = "1\n00:00:00,000 --> 00:01:00,000\n$text\n")
                }
                onMain { player.playWhenReady = playing }
                command(
                    player = player,
                    CustomCommands.ADD_SUBTITLE_TRACK,
                    Bundle().apply {
                        putString(
                            CustomCommands.SUBTITLE_TRACK_URI_KEY,
                            Uri.fromFile(subtitleFile).toString(),
                        )
                    },
                )
                await(description = "subtitle $index available immediately") {
                    assertNull(player.playerError)
                    player.currentTracks.groups.count { it.type == C.TRACK_TYPE_TEXT } == index + 1
                }
                onMain {
                    player.switchTrack(
                        C.TRACK_TYPE_TEXT,
                        trackIndex = index,
                    )
                }
                await(description = "subtitle $index rendered") {
                    player.currentCues.cues.any { it.text?.toString() == text }
                }
                onMain {
                    assertEquals(
                        1,
                        player.currentMediaItemIndex,
                    )
                    assertEquals(
                        items.map { it.mediaId },
                        (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId },
                    )
                    assertEquals(
                        DecoderMode.HARDWARE,
                        player.currentMediaItem?.mediaMetadata?.videoDecoderMode,
                    )
                    assertEquals(
                        DecoderMode.HARDWARE,
                        player.currentMediaItem?.mediaMetadata?.audioDecoderMode,
                    )
                    assertEquals(
                        listOf(element = audioUri),
                        player.currentMediaItem?.mediaMetadata?.externalAudio,
                    )
                    assertEquals(
                        playing,
                        player.playWhenReady,
                    )
                    if (playing) {
                        assertTrue(player.currentPosition >= 5_000)
                    } else {
                        assertEquals(
                            5_000L,
                            player.currentPosition,
                        )
                    }
                }
            }
            onMain {
                player.pause()
                player.seekTo(
                    2,
                    1_000,
                )
            }
            await(description = "new item defaults to HW video and Auto audio") {
                val metadata = player.currentMediaItem?.mediaMetadata
                player.currentMediaItem?.mediaId == items[2].mediaId &&
                    metadata?.videoDecoderMode == DecoderMode.HARDWARE &&
                    (metadata?.audioDecoderMode ?: DecoderMode.AUTO) == DecoderMode.AUTO &&
                    player.playbackState == Player.STATE_READY
            }
            onMain {
                player.seekTo(
                    1,
                    5_000,
                )
            }
            await(description = "returning to item restores both choices") {
                val metadata = player.currentMediaItem?.mediaMetadata
                player.currentMediaItem?.mediaId == items[1].mediaId &&
                    metadata?.videoDecoderMode == DecoderMode.HARDWARE &&
                    metadata?.audioDecoderMode == DecoderMode.HARDWARE &&
                    player.playbackState == Player.STATE_READY
            }
        } finally {
            onMain {
                player.stop()
                player.clearMediaItems()
                player.release()
            }
            context.stopService(
                Intent(
                    context,
                    PlayerService::class.java,
                ),
            )
            runBlocking {
                preferences.updatePlayerPreferences {
                    it.copy(requireAudioFocus = originalAudioFocus)
                }
                withTimeout(5_000) {
                    preferences.playerPreferences.first {
                        it.requireAudioFocus == originalAudioFocus
                    }
                }
            }
            directory.deleteRecursively()
        }
    }

    private fun selectDecoder(
        player: MediaController,
        customCommand: CustomCommands,
        key: String,
        mode: DecoderMode,
    ) {
        command(
            player = player,
            command = customCommand,
            Bundle().apply {
                putString(
                    key,
                    mode.name,
                )
            },
        )
    }

    private fun command(player: MediaController, command: CustomCommands, args: Bundle): Bundle {
        lateinit var result: ListenableFuture<SessionResult>
        onMain {
            result = player.sendCustomCommand(
                command.sessionCommand,
                args,
            )
        }
        val response = result.get(
            10,
            TimeUnit.SECONDS,
        )
        assertEquals(
            SessionResult.RESULT_SUCCESS,
            response.resultCode,
        )
        return response.extras
    }

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync(block)

    private fun await(description: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10_000
        while (SystemClock.elapsedRealtime() < deadline) {
            var satisfied = false
            onMain { satisfied = condition() }
            if (satisfied) return
            SystemClock.sleep(50)
        }
        throw AssertionError("Timed out waiting for $description")
    }
}
