package dev.anilbeesetti.nextplayer.feature.player.service

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.feature.player.extensions.copy
import dev.anilbeesetti.nextplayer.feature.player.extensions.withExternalAudio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    manifest = Config.NONE,
    sdk = [28],
)
@UnstableApi
class AudioTrackRestoreTest {
    private val externalAudio = Uri.parse("file:///audio.mp3")
    private val item = MediaItem.Builder().setMediaId("current").build()
        .withExternalAudio(uris = listOf(externalAudio))
        .copy(audioTrackIndex = 0)
    private val embedded = track(
        "0",
        C.FORMAT_HANDLED,
    )

    @Test
    fun precedingVideoPendingSelectionDoesNotSuppressSavedTrack() {
        assertEquals(
            0,
            item.audioTrackToRestore(
                tracks = Tracks(
                    listOf(
                        embedded,
                        track(
                            "1:0",
                            C.FORMAT_HANDLED,
                        ),
                    ),
                ),
                pendingSelection = "previous" to externalAudio,
                rememberSelections = true,
            ),
        )
    }

    @Test
    fun absentOrUnsupportedExternalTrackFallsBackToSavedTrack() {
        val candidates = listOf(
            Tracks(listOf(embedded)),
            Tracks(
                listOf(
                    embedded,
                    track(
                        "1:0",
                        C.FORMAT_UNSUPPORTED_SUBTYPE,
                    ),
                ),
            ),
        )
        candidates.forEach { tracks ->
            assertEquals(
                0,
                item.audioTrackToRestore(
                    tracks = tracks,
                    pendingSelection = "current" to externalAudio,
                    rememberSelections = true,
                ),
            )
        }
    }

    @Test
    fun explicitExternalSelectionOverridesSavedTrackAndDoesNotRequireRemembering() {
        val tracks = Tracks(
            listOf(
                embedded,
                track(
                    "1:0",
                    C.FORMAT_HANDLED,
                ),
            ),
        )
        listOf(
            false,
            true,
        ).forEach { rememberSelections ->
            assertEquals(
                1,
                item.audioTrackToRestore(
                    tracks = tracks,
                    pendingSelection = "current" to externalAudio,
                    rememberSelections = rememberSelections,
                ),
            )
        }
        assertNull(
            item.audioTrackToRestore(
                tracks = tracks,
                pendingSelection = "previous" to externalAudio,
                rememberSelections = false,
            ),
        )
    }

    private fun track(id: String, formatSupport: Int): Tracks.Group = Tracks.Group(
        TrackGroup(
            id,
            Format.Builder().setId(id).setSampleMimeType("audio/mpeg").build(),
        ),
        false,
        intArrayOf(formatSupport),
        booleanArrayOf(false),
    )
}
