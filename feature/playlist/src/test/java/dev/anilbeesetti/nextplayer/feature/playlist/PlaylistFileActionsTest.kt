package dev.anilbeesetti.nextplayer.feature.playlist

import android.net.Uri
import dev.anilbeesetti.nextplayer.core.data.playlist.M3UParser
import dev.anilbeesetti.nextplayer.core.model.PlaylistItemRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistRecord
import dev.anilbeesetti.nextplayer.core.model.PlaylistType
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PlaylistFileActionsTest {
    @Test
    fun exportedM3uPreservesEntryOrderAndMetadataWhenImported() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val items = listOf(
            PlaylistItemRecord(
                id = 1,
                position = 0,
                uri = "https://example.com/channel",
                title = "Channel, Live",
                tvgLogo = "https://example.com/logo.png",
                duration = 42,
                groupTitle = "News, \"Live\"",
            ),
            PlaylistItemRecord(
                id = 2,
                position = 1,
                uri = "file:///storage/emulated/0/Movies/Test.mp4",
                title = "Local video",
            ),
        )
        val playlist = PlaylistRecord(
            id = 1,
            name = "Mixed playlist",
            type = PlaylistType.M3U_FILE,
            source = null,
            items = items,
            lastRefreshedAt = null,
        )
        val document = File.createTempFile(
            "playlist",
            ".m3u",
            context.cacheDir,
        )
        try {
            document.bufferedWriter().use {
                writePlaylist(
                    playlist,
                    emptyMap(),
                    it,
                )
            }
            val parsed = M3UParser(
                context,
                Dispatchers.Unconfined,
            )
                .parseUri(Uri.fromFile(document)).getOrThrow()
            assertEquals(
                playlist.name,
                parsed.playlistName,
            )
            assertEquals(
                items.map { it.uri },
                parsed.items.map { it.uri },
            )
            assertEquals(
                items.first().title,
                parsed.items.first().title,
            )
            assertEquals(
                items.first().tvgLogo,
                parsed.items.first().tvgLogo,
            )
            assertEquals(
                items.first().groupTitle,
                parsed.items.first().groupTitle,
            )
            assertEquals(
                items.first().duration,
                parsed.items.first().duration,
            )
        } finally {
            document.delete()
        }
    }
}
