package dev.anilbeesetti.nextplayer.feature.player.service

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.source.ForwardingTimeline
import androidx.media3.exoplayer.source.SinglePeriodTimeline
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProgressivePlaybackStartTest {
    @Test
    fun correctsTheInitialOffsetOncePerResolvedUnseekableSource() {
        val start = ProgressivePlaybackStart()
        val player = mock(Player::class.java)
        `when`(player.currentMediaItem).thenReturn(item)
        `when`(player.currentPosition).thenReturn(12_000L)
        `when`(player.currentTimeline).thenReturn(timeline(placeholder = true))
        start.resolve(player)
        verify(
            player,
            never(),
        ).seekToDefaultPosition()

        `when`(player.currentTimeline).thenReturn(timeline())
        start.resolve(player)
        start.resolve(player)
        verify(player).seekToDefaultPosition()

        `when`(player.currentTimeline).thenReturn(timeline(uid = "reload"))
        start.resolve(player)
        verify(
            player,
            times(2),
        ).seekToDefaultPosition()
    }

    @Test
    fun preservesInitialOffsetsOnSeekableStreams() {
        val player = mock(Player::class.java)
        `when`(player.currentMediaItem).thenReturn(item)
        `when`(player.currentPosition).thenReturn(12_000L)
        `when`(player.currentTimeline).thenReturn(timeline(seekable = true))

        ProgressivePlaybackStart().resolve(player)

        verify(
            player,
            never(),
        ).seekToDefaultPosition()
    }

    @Test
    fun restartingAnAlreadyResolvedUnseekableSourceStartsAtDefaultPosition() {
        val player = mock(Player::class.java)
        `when`(player.currentMediaItem).thenReturn(item)
        `when`(player.currentTimeline).thenReturn(timeline())
        ProgressivePlaybackStart().resolve(player)

        `when`(player.currentPosition).thenReturn(12_000L)
        player.resetUnseekableProgressivePosition()

        verify(player).seekToDefaultPosition()
    }

    private fun timeline(
        uid: Any = "source",
        seekable: Boolean = false,
        placeholder: Boolean = false,
    ) = object : ForwardingTimeline(
        SinglePeriodTimeline(
            20_000_000,
            seekable,
            false,
            false,
            null,
            item,
        ),
    ) {
        override fun getWindow(
            windowIndex: Int,
            window: Timeline.Window,
            projectionUs: Long,
        ): Timeline.Window = super.getWindow(
            windowIndex,
            window,
            projectionUs,
        ).apply {
            this.uid = uid
            isPlaceholder = placeholder
        }
    }

    private val item = MediaItem.fromUri("https://host/download")
}
