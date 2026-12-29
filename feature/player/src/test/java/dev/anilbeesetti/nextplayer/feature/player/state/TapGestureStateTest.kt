package dev.anilbeesetti.nextplayer.feature.player.state

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.model.DoubleTapGesture
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

class TapGestureStateTest {
    @Test
    fun swipeAdjustsTheConfiguredSpeedAndReleaseRestoresPreviousPlaybackSpeed() = runTest {
        val player = mock(Player::class.java)
        `when`(player.isPlaying).thenReturn(true)
        `when`(player.playbackParameters).thenReturn(PlaybackParameters(1.25f))
        val gestures = TapGestureState(
            player = player,
            seekIncrementMillis = 10_000L,
            coroutineScope = this,
            longPressSpeed = 2.5f,
            doubleTapGesture = DoubleTapGesture.NONE,
        )

        assertTrue(gestures.canStartLongPress())
        gestures.handleLongPress()
        assertFalse(gestures.updateLongPressSpeed(0.001f))
        assertTrue(gestures.updateLongPressSpeed(0.1f))
        assertTrue(gestures.updateLongPressSpeed(0.5f))
        assertFalse(gestures.updateLongPressSpeed(0.6f))
        assertTrue(gestures.updateLongPressSpeed(-0.5f))
        gestures.handleOnLongPressRelease()
        assertFalse(gestures.isLongPressGestureInAction)

        gestures.handleLongPress()
        gestures.handleOnLongPressRelease()
        gestures.handleOnLongPressRelease()
        assertFalse(gestures.updateLongPressSpeed(0.2f))

        val calls = inOrder(player)
        calls.verify(player).setPlaybackSpeed(2.5f)
        calls.verify(player).setPlaybackSpeed(3.3f)
        calls.verify(player).setPlaybackSpeed(4f)
        calls.verify(player).setPlaybackSpeed(0.5f)
        calls.verify(player).setPlaybackSpeed(1.25f)
        calls.verify(player).setPlaybackSpeed(2.5f)
        calls.verify(player).setPlaybackSpeed(1.25f)
        verify(
            player,
            times(2),
        ).setPlaybackSpeed(1.25f)
    }

    @Test
    fun disabledLongPressDoesNotStartWhilePlaying() = runTest {
        val player = mock(Player::class.java)
        `when`(player.isPlaying).thenReturn(true)
        val gestures = TapGestureState(
            player = player,
            seekIncrementMillis = 10_000L,
            useLongPressGesture = false,
            coroutineScope = this,
            doubleTapGesture = DoubleTapGesture.NONE,
        )

        assertFalse(gestures.canStartLongPress())
    }
}
