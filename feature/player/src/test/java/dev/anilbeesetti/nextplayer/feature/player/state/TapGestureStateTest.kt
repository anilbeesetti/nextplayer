package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.model.DoubleTapGesture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class TapGestureStateTest {

    @Test
    fun playPauseDoubleTapPausesNonSeekablePlayback() = runTest {
        val player = player(playing = true)
        val state = state(
            player,
            DoubleTapGesture.PLAY_PAUSE,
            backgroundScope,
        )

        state.handleDoubleTap(
            Offset(
                50f,
                50f,
            ),
            IntSize(
                100,
                100,
            ),
        )

        verify(player).pause()
    }

    @Test
    fun combinedCenterDoubleTapStartsNonSeekablePlayback() = runTest {
        val player = player(playing = false)
        val state = state(
            player,
            DoubleTapGesture.BOTH,
            backgroundScope,
        )

        state.handleDoubleTap(
            Offset(
                50f,
                50f,
            ),
            IntSize(
                100,
                100,
            ),
        )

        verify(player).play()
    }

    @Test
    fun combinedEdgeDoubleTapsDoNotSeekNonSeekableMedia() = runTest {
        val player = player(playing = true)
        val state = state(
            player,
            DoubleTapGesture.BOTH,
            backgroundScope,
        )

        state.handleDoubleTap(
            Offset(
                5f,
                50f,
            ),
            IntSize(
                100,
                100,
            ),
        )
        state.handleDoubleTap(
            Offset(
                95f,
                50f,
            ),
            IntSize(
                100,
                100,
            ),
        )

        verify(
            player,
            never(),
        ).seekTo(anyLong())
        assertEquals(
            0L,
            state.seekMillis,
        )
    }

    private fun player(playing: Boolean) = mock(Player::class.java).also {
        `when`(it.playbackParameters).thenReturn(PlaybackParameters.DEFAULT)
        `when`(it.isPlaying).thenReturn(playing)
    }

    private fun state(player: Player, gesture: DoubleTapGesture, scope: CoroutineScope) =
        TapGestureState(
            player = player,
            seekIncrementMillis = 10_000,
            coroutineScope = scope,
            doubleTapGesture = gesture,
        )
}
