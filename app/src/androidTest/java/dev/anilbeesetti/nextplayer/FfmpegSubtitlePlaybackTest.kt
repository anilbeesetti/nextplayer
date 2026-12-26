package dev.anilbeesetti.nextplayer

import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.switchTrack
import dev.anilbeesetti.nextplayer.feature.player.extensions.uriToSubtitleConfiguration
import dev.anilbeesetti.nextplayer.feature.player.model.DecoderMode
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import dev.anilbeesetti.nextplayer.feature.player.state.CuesState
import java.io.File
import java.nio.charset.Charset
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

/** Exercises the application's real source factories and renderer selection, without a custom load control. */
@RunWith(AndroidJUnit4::class)
class FfmpegSubtitlePlaybackTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private var activePlayer: MediaController? = null

    @Test
    fun nativeAndTextTracksRenderSeekAndReselectThroughPlayerService() =
        verifyPlayback(applyEmbeddedStyles = true)

    @Test
    fun embeddedAndSidecarAssRenderAsTextWhenEmbeddedStylesAreOff() =
        verifyPlayback(applyEmbeddedStyles = false)

    @Test
    fun hwPlusUsesMedia3ForEmbeddedAndSidecarAssWhenEmbeddedStylesAreOff() = verifyPlayback(
        applyEmbeddedStyles = false,
        decoderMode = DecoderMode.HW_PLUS,
    )

    @Test
    fun hwPlusUsesNativeRenderingForEmbeddedAndSidecarAssWhenEmbeddedStylesAreOn() = verifyPlayback(
        applyEmbeddedStyles = true,
        decoderMode = DecoderMode.HW_PLUS,
    )

    @Test
    fun embeddedSubtitlesSurviveSoftwareVideo() = verifyPlayback(
        applyEmbeddedStyles = true,
        decoderMode = DecoderMode.FFMPEG,
    )

    @Test
    fun explicitCharsetAppliesToSidecarsAndKeepsEmbeddedUtf8() = verifyPlayback(
        applyEmbeddedStyles = true,
        subtitleEncoding = "Cp1251",
    )

    @Test
    fun hwPlusExplicitCharsetAppliesToSidecarsAndKeepsEmbeddedUtf8() = verifyPlayback(
        applyEmbeddedStyles = true,
        decoderMode = DecoderMode.HW_PLUS,
        subtitleEncoding = "Cp1251",
    )

    @Test
    fun explicitCharsetAppliesToMedia3TextSidecars() = verifyPlayback(
        applyEmbeddedStyles = false,
        subtitleEncoding = "Cp1251",
    )

    private fun verifyPlayback(
        applyEmbeddedStyles: Boolean,
        decoderMode: DecoderMode? = null,
        subtitleEncoding: String = "",
    ) {
        val hwPlus = decoderMode == DecoderMode.HW_PLUS
        val preferences = GlobalContext.get().get<PreferencesRepository>()
        val original = preferences.playerPreferences.value
        val directory = File(
            context.cacheDir,
            "ffmpeg-subtitle-test-${System.nanoTime()}",
        ).apply { mkdirs() }
        instrumentation.context.assets.list("subtitles")!!.forEach { name ->
            instrumentation.context.assets.open("subtitles/$name").use { input ->
                File(
                    directory,
                    name,
                ).outputStream().use { input.copyTo(it) }
            }
        }
        val server = MockWebServer()
        val bulgarianText = if (subtitleEncoding.isEmpty()) {
            "Проверка на българските субтитри. Всички букви трябва да се виждат правилно."
        } else {
            // Auto detection misidentifies this short Cp1251 sample as Big5.
            "Да"
        }
        val windows1251SubRip = """
            1
            00:00:01,000 --> 00:00:07,000
            $bulgarianText

            2
            00:00:08,000 --> 00:00:14,000
            $bulgarianText
        """.trimIndent().toByteArray(Charset.forName("windows-1251"))
        val assScript = File(
            directory,
            "styled.ass",
        ).readText().substringBefore("[Events]") + """
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:07.00,Default,,0,0,0,,$bulgarianText
            Dialogue: 0,0:00:08.00,0:00:14.00,Default,,0,0,0,,$bulgarianText
        """.trimIndent()
        val legacySidecars = mapOf(
            "bulgarian.srt" to windows1251SubRip,
            "legacy.ass" to assScript.toByteArray(Charset.forName("windows-1251")),
            "reference.ass" to "\uFEFF$assScript".encodeToByteArray(),
            "legacy.vtt" to """
                WEBVTT

                00:01.000 --> 00:07.000
                $bulgarianText

                00:08.000 --> 00:14.000
                $bulgarianText
            """.trimIndent().toByteArray(Charset.forName("windows-1251")),
            "legacy.ttml" to """
                <?xml version="1.0" encoding="windows-1251"?>
                <tt xmlns="http://www.w3.org/ns/ttml"><body><div>
                <p begin="1s" end="7s">$bulgarianText</p>
                <p begin="8s" end="14s">$bulgarianText</p>
                </div></body></tt>
            """.trimIndent().toByteArray(Charset.forName("windows-1251")),
        )
        legacySidecars.forEach { (file, bytes) ->
            File(
                directory,
                file,
            ).writeBytes(bytes)
        }
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (request.getHeader("X-Subtitle-Test") !=
                    "authorized"
                ) {
                    return MockResponse().setResponseCode(403)
                }
                val bytes = legacySidecars[request.path?.removePrefix("/")] ?: when (request.path) {
                    "/styled.ass" -> File(
                        directory,
                        "styled.ass",
                    ).readBytes()

                    else -> return MockResponse().setResponseCode(404)
                }
                return MockResponse().setBody(Buffer().write(bytes))
            }
        }
        server.start()
        val future = main {
            MediaController.Builder(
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
        activePlayer = player
        val scope = CoroutineScope(Dispatchers.Main)
        val cues = main { CuesState(player).also { scope.launch { it.observe() } } }
        var referenceAssBitmap: Bitmap? = null
        try {
            runBlocking {
                preferences.updatePlayerPreferences {
                    it.copy(
                        applyEmbeddedStyles = applyEmbeddedStyles,
                        subtitleTextEncoding = subtitleEncoding,
                        enableFastSeeking = false,
                    )
                }
                withTimeout(5_000) {
                    preferences.playerPreferences.first {
                        it.applyEmbeddedStyles == applyEmbeddedStyles &&
                            it.subtitleTextEncoding == subtitleEncoding && !it.enableFastSeeking
                    }
                }
            }
            val cases = listOf(
                Triple(
                    "styled.ass.mkv",
                    null,
                    true,
                ),
                Triple(
                    "legacy.ssa.mkv",
                    null,
                    true,
                ),
                Triple(
                    "font.ass.mkv",
                    null,
                    true,
                ),
                Triple(
                    "bitmap.sup.mkv",
                    null,
                    true,
                ),
                Triple(
                    "vobsub.mkv",
                    null,
                    true,
                ),
                Triple(
                    "dvb.ts",
                    null,
                    true,
                ),
                Triple(
                    "styled.ass",
                    MimeTypes.TEXT_SSA,
                    true,
                ),
                Triple(
                    "legacy.ssa",
                    MimeTypes.TEXT_SSA,
                    true,
                ),
                Triple(
                    "font-embedded.ass",
                    MimeTypes.TEXT_SSA,
                    true,
                ),
                Triple(
                    "basic.srt.mkv",
                    null,
                    false,
                ),
                Triple(
                    "styled.vtt.webm",
                    null,
                    false,
                ),
                Triple(
                    "captions.vtt.webm",
                    null,
                    false,
                ),
                Triple(
                    "tx3g.mp4",
                    null,
                    false,
                ),
                Triple(
                    "basic.srt",
                    MimeTypes.APPLICATION_SUBRIP,
                    false,
                ),
                Triple(
                    "styled.vtt",
                    MimeTypes.TEXT_VTT,
                    false,
                ),
                Triple(
                    "basic.ttml",
                    MimeTypes.APPLICATION_TTML,
                    false,
                ),
            )
            val playbackCases = if (applyEmbeddedStyles && !hwPlus) {
                cases
            } else {
                listOf(
                    Triple(
                        "styled.ass.mkv",
                        null,
                        applyEmbeddedStyles,
                    ),
                    Triple(
                        "styled.ass",
                        MimeTypes.TEXT_SSA,
                        applyEmbeddedStyles,
                    ),
                )
            }
            val legacySubRipCases = listOf(
                Triple(
                    "bulgarian.srt",
                    MimeTypes.APPLICATION_SUBRIP,
                    false,
                ),
                Triple(
                    "http-bulgarian.srt",
                    MimeTypes.APPLICATION_SUBRIP,
                    false,
                ),
            )
            val nativeAssReference = if (applyEmbeddedStyles) {
                listOf(
                    Triple(
                        "reference.ass",
                        MimeTypes.TEXT_SSA,
                        true,
                    ),
                )
            } else {
                emptyList()
            }
            val selectedCases = when {
                subtitleEncoding.isNotEmpty() ->
                    legacySubRipCases + nativeAssReference +
                        listOf(
                            Triple(
                                "http-legacy.ass",
                                MimeTypes.TEXT_SSA,
                                applyEmbeddedStyles,
                            ),
                            Triple(
                                "legacy.vtt",
                                MimeTypes.TEXT_VTT,
                                false,
                            ),
                            Triple(
                                "http-legacy.ttml",
                                MimeTypes.APPLICATION_TTML,
                                false,
                            ),
                        ) +
                        Triple(
                            "basic.srt.mkv",
                            null,
                            false,
                        )

                decoderMode == DecoderMode.FFMPEG ->
                    cases.filter { (file) -> file.endsWith(".webm") || file == "tx3g.mp4" } +
                        legacySubRipCases

                else ->
                    playbackCases +
                        Triple(
                            "http-styled.ass",
                            MimeTypes.TEXT_SSA,
                            applyEmbeddedStyles,
                        ) + legacySubRipCases
            }
            for ((file, mime, bitmap) in selectedCases) {
                val video = if (mime ==
                    null
                ) {
                    File(
                        directory,
                        file,
                    )
                } else {
                    val videoAsset = if (hwPlus) "compatibility-opus.mkv" else "subtitles/video.mp4"
                    File(
                        directory,
                        "$file-${videoAsset.substringAfterLast('/')}",
                    ).apply {
                        instrumentation.context.assets.open(videoAsset).use { input ->
                            outputStream().use { input.copyTo(it) }
                        }
                    }
                }
                val mediaUri = Uri.fromFile(video)
                val item = MediaItem.Builder().setUri(mediaUri).setMediaId(mediaUri.toString())
                val sidecarFilename = file.removePrefix("http-")
                if (sidecarFilename in legacySidecars) {
                    val uri = if (file.startsWith("http-")) {
                        Uri.parse(server.url("/$sidecarFilename").toString())
                    } else if (sidecarFilename == "bulgarian.srt") {
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            File(
                                directory,
                                file,
                            ),
                        )
                    } else {
                        Uri.fromFile(
                            File(
                                directory,
                                file,
                            ),
                        )
                    }
                    val configuration = context.uriToSubtitleConfiguration(
                        uri = uri,
                        isSelected = true,
                    )
                    assertEquals(
                        uri,
                        configuration.uri,
                    )
                    item.setSubtitleConfigurations(listOf(configuration))
                } else if (mime != null) {
                    item.setSubtitleConfigurations(
                        listOf(
                            MediaItem.SubtitleConfiguration.Builder(
                                if (file.startsWith(
                                        "http-",
                                    )
                                ) {
                                    Uri.parse(
                                        server.url("/${file.removePrefix("http-")}").toString(),
                                    )
                                } else {
                                    Uri.fromFile(
                                        File(
                                            directory,
                                            file,
                                        ),
                                    )
                                },
                            )
                                .setMimeType(
                                    mime,
                                ).setLanguage(
                                    "en",
                                ).setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build(),
                        ),
                    )
                }
                if (file.startsWith("http-")) {
                    item.setRequestMetadata(
                        MediaItem.RequestMetadata.Builder().setExtras(
                            Bundle().apply {
                                putBundle(
                                    "dev.anilbeesetti.nextplayer.api.HEADERS",
                                    Bundle().apply {
                                        putString(
                                            "X-Subtitle-Test",
                                            "authorized",
                                        )
                                    },
                                )
                            },
                        ).build(),
                    )
                }
                main {
                    player.setMediaItem(
                        item.build().copy(videoDecoderMode = decoderMode),
                        2_000,
                    )
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(
                            C.TRACK_TYPE_TEXT,
                            false,
                        ).setPreferredTextLanguage("en").build()
                    player.setPlaybackSpeed(1f)
                    player.prepare()
                    player.play()
                }
                await("$file renders") {
                    assertNull(
                        "$file: ${player.playerError}",
                        player.playerError,
                    )
                    val activeDecoder = player.sessionExtras.getString(
                        CustomCommands.VIDEO_DECODER_MODE_KEY,
                    )
                    player.playbackState == Player.STATE_READY &&
                        (decoderMode == null || activeDecoder == decoderMode.name) &&
                        player.currentCues.cues.any {
                            when {
                                bitmap -> it.bitmap != null

                                sidecarFilename in legacySidecars -> it.text?.toString() ==
                                    bulgarianText

                                file == "basic.srt.mkv" && subtitleEncoding.isNotEmpty() ->
                                    it.text?.contains("English — हिन्दी — العربية — 日本語") == true

                                else -> !it.text.isNullOrEmpty()
                            }
                        }
                }
                if (file == "reference.ass") {
                    referenceAssBitmap = main {
                        player.currentCues.cues.firstNotNullOf {
                            it.bitmap
                        }.copy(
                            Bitmap.Config.ARGB_8888,
                            false,
                        )
                    }
                }
                if (file == "http-legacy.ass" && bitmap) {
                    main {
                        val rendered = player.currentCues.cues.firstNotNullOf { it.bitmap }
                        assertTrue(
                            "Legacy ASS must match the UTF-8 reference",
                            rendered.sameAs(referenceAssBitmap),
                        )
                    }
                }
                main {
                    player.pause()
                    if (applyEmbeddedStyles) {
                        assertEquals(
                            "$file movement",
                            !bitmap,
                            cues.canReposition,
                        )
                    }
                    player.seekTo(player.currentPosition + 100)
                }
                await("$file seek") {
                    player.playbackState == Player.STATE_READY &&
                        player.currentCues.cues.isNotEmpty()
                }
                val isAss = main {
                    player.currentTracks.groups.any {
                        it.type == C.TRACK_TYPE_TEXT && it.isSelected &&
                            it.getTrackFormat(0).sampleMimeType == MimeTypes.TEXT_SSA
                    }
                }
                if (isAss && main { player.duration > 7_500 }) {
                    main { player.seekTo(7_500) }
                    await("$file cue gap") { player.currentCues.cues.isEmpty() }
                    main {
                        assertFalse(
                            "ASS stays locked during cue gaps",
                            cues.canReposition,
                        )
                    }
                }
                main {
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(
                            C.TRACK_TYPE_TEXT,
                            true,
                        ).build()
                }
                await("$file disabled") { player.currentCues.cues.isEmpty() }
                main {
                    player.switchTrack(
                        C.TRACK_TYPE_TEXT,
                        0,
                    )
                    player.seekTo(0)
                    player.play()
                }
                await("$file reselected after backwards seek") {
                    player.currentCues.cues.isNotEmpty()
                }
                main { player.pause() }
                println("PASS $file: render, seek, disable, reselect, movement eligibility")
            }
        } finally {
            referenceAssBitmap?.recycle()
            main {
                scope.cancel()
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
            server.shutdown()
            directory.deleteRecursively()
            runBlocking {
                preferences.updatePlayerPreferences {
                    it.copy(
                        applyEmbeddedStyles = original.applyEmbeddedStyles,
                        subtitleTextEncoding = original.subtitleTextEncoding,
                        enableFastSeeking = original.enableFastSeeking,
                    )
                }
            }
        }
    }

    private fun await(description: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 15_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (main(condition)) return
            SystemClock.sleep(50)
        }
        val status = main {
            val player = activePlayer
            val tracks = player?.currentTracks?.groups?.map { group ->
                val format = group.mediaTrackGroup.getFormat(0)
                "${group.type}/${group.isSelected}/${format.sampleMimeType}"
            }
            "state=${player?.playbackState}, position=${player?.currentPosition}, tracks=$tracks"
        }
        throw AssertionError("Timed out: $description ($status)")
    }

    private fun <T> main(block: () -> T): T {
        val task = FutureTask(block)
        instrumentation.runOnMainSync(task)
        return task.get()
    }
}
