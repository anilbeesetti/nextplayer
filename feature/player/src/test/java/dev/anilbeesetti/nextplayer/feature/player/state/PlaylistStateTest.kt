package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder
import dev.anilbeesetti.nextplayer.feature.player.service.applyQueueShuffle
import dev.anilbeesetti.nextplayer.feature.player.service.shuffledIndices
import dev.anilbeesetti.nextplayer.feature.player.utils.withQueueEntryId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PlaylistStateTest {
    @Test
    fun shuffleStartsWithThePlayingEntryAndPreservesTheOriginalOrderAndPosition() = withPlaylist(
        "repeat",
        "middle",
        "repeat",
        "last",
    ) { _, player ->
        for (current in 0 until player.mediaItemCount) {
            player.seekTo(
                current,
                5_000L,
            )
            val original = PlaylistState(player)
            val originalKeys = (0 until original.mediaItemCount).map(original::getRowKey)

            player.applyQueueShuffle(true)
            val first = player.currentTimeline.shuffledIndices()
            val shuffled = PlaylistState(player)
            assertEquals(
                current,
                first.first(),
            )
            assertEquals(
                listOf(
                    0,
                    1,
                    2,
                    3,
                ),
                first.sorted(),
            )
            assertEquals(
                first.map(originalKeys::get),
                first.indices.map(shuffled::getRowKey),
            )
            assertEquals(
                first[1],
                player.nextMediaItemIndex,
            )

            player.applyQueueShuffle(false)
            assertEquals(
                originalKeys,
                first.indices.map(PlaylistState(player)::getRowKey),
            )

            player.applyQueueShuffle(true)
            val second = player.currentTimeline.shuffledIndices()
            assertNotEquals(
                first,
                second,
            )
            assertEquals(
                current,
                second.first(),
            )
            assertEquals(
                current,
                player.currentMediaItemIndex,
            )
            assertEquals(
                5_000L,
                player.currentPosition,
            )
            player.applyQueueShuffle(false)
        }
    }

    @Test
    fun removesRequestedItemAndPreservesRemainingOrder() = withPlaylist(
        "first",
        "middle",
        "last",
    ) {
            state,
            player,
        ->
        state.removeItem(index = 1)

        assertEquals(
            listOf(
                "first",
                "last",
            ),
            player.mediaIds(),
        )
    }

    @Test
    fun ignoresOutOfBoundsRemoval() = withPlaylist(
        "first",
        "last",
    ) { state, player ->
        for (index in listOf(
            -1,
            2,
            3,
        )) {
            state.removeItem(index = index)
            assertEquals(
                listOf(
                    "first",
                    "last",
                ),
                player.mediaIds(),
            )
        }
    }

    @Test
    fun preservesLastItem() = withPlaylist("only") { state, player ->
        state.removeItem(index = 0)

        assertEquals(
            listOf(element = "only"),
            player.mediaIds(),
        )
    }

    @Test
    fun droppingThePlayingRowDoesNotJumpBackBeforeThePlayerPublishesTheMove() = withPlaylist(
        "first",
        "playing",
        "last",
    ) { _, player ->
        player.seekTo(
            1,
            5_000L,
        )
        val delayedPlayer = object : ForwardingPlayer(player) {
            override fun moveMediaItem(currentIndex: Int, newIndex: Int) = Unit
        }
        val state = PlaylistState(delayedPlayer)
        val playingKey = state.currentRowKey
        assertTrue(
            state.previewMove(
                fromIndex = 1,
                toIndex = 2,
            ),
        )
        state.commitMove()

        assertEquals(
            "playing",
            player.getMediaItemAt(1).mediaId,
        )
        assertEquals(
            playingKey,
            state.getRowKey(2),
        )
        assertEquals(
            5_000L,
            player.currentPosition,
        )
    }

    @Test
    fun shuffledReorderUpdatesPlaybackOrderAndKeepsTheOriginalPlaylist() = withPlaylist(
        "first",
        "second",
        "third",
    ) { _, player ->
        player.seekToDefaultPosition(1)
        player.setShuffleOrder(
            ShuffleOrder.DefaultShuffleOrder(
                intArrayOf(
                    1,
                    2,
                    0,
                ),
                0L,
            ),
        )
        player.shuffleModeEnabled = true
        val state = PlaylistState(player)

        assertTrue(
            state.previewMove(
                fromIndex = 2,
                toIndex = 1,
            ),
        )
        state.commitMove()

        assertEquals(
            listOf(
                1,
                0,
                2,
            ),
            player.currentTimeline.shuffledIndices(),
        )
        assertEquals(
            listOf(
                "first",
                "second",
                "third",
            ),
            player.mediaIds(),
        )
        assertEquals(
            "second",
            player.currentMediaItem?.mediaId,
        )
    }

    @Test
    fun repeatedMediaHasDistinctRowsBeforeAndAfterSessionQueueIdsAreAssigned() = withPlaylist(
        "repeat",
        "middle",
        "repeat",
    ) { initial, player ->
        assertNotEquals(
            initial.getRowKey(0),
            initial.getRowKey(2),
        )
        player.setMediaItems(
            List(player.mediaItemCount) { player.getMediaItemAt(it).withQueueEntryId() },
        )
        val assigned = PlaylistState(player)

        assertNotEquals(
            assigned.getRowKey(0),
            assigned.getRowKey(2),
        )
        assigned.removeItem(2)
        assertEquals(
            listOf(
                "repeat",
                "middle",
            ),
            player.mediaIds(),
        )
    }

    private fun withPlaylist(vararg ids: String, assertion: (PlaylistState, ExoPlayer) -> Unit) {
        val player = ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build()
        try {
            player.setMediaItems(
                ids.map {
                    MediaItem.Builder().setMediaId(it).setUri("file:///$it.mp4").build()
                },
            )
            assertion(
                PlaylistState(player = player),
                player,
            )
        } finally {
            player.release()
        }
    }

    private fun Player.mediaIds(): List<String> = (0 until mediaItemCount).map {
        getMediaItemAt(it).mediaId
    }
}
