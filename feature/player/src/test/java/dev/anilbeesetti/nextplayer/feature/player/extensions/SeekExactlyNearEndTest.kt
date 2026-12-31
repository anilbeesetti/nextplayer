package dev.anilbeesetti.nextplayer.feature.player.extensions

import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import org.junit.Test
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class SeekExactlyNearEndTest {
    private val player = mock(ExoPlayer::class.java).also {
        `when`(it.duration).thenReturn(60_000L)
        `when`(it.seekParameters).thenReturn(SeekParameters.CLOSEST_SYNC)
    }

    @Test
    fun seekIntoTheEndIsRepeatedExactly() {
        player.seekExactlyNearEnd(
            59_000L,
            SeekParameters.CLOSEST_SYNC,
        )

        inOrder(player).run {
            verify(player).setSeekParameters(SeekParameters.EXACT)
            verify(player).seekTo(59_000L)
        }
    }

    @Test
    fun seekElsewhereKeepsFastSeeking() {
        player.seekExactlyNearEnd(
            20_000L,
            SeekParameters.CLOSEST_SYNC,
        )

        verify(
            player,
            never(),
        ).seekTo(20_000L)
    }

    @Test
    fun leavingTheEndRestoresFastSeeking() {
        `when`(player.seekParameters).thenReturn(SeekParameters.EXACT)

        player.seekExactlyNearEnd(
            20_000L,
            SeekParameters.CLOSEST_SYNC,
        )

        verify(player).setSeekParameters(SeekParameters.CLOSEST_SYNC)
    }
}
