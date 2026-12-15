package dev.anilbeesetti.nextplayer.feature.player.state

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.ProgressStateWithTickInterval
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackProgressTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun progressStopsWhileHiddenAndRefreshesWhenShown() {
        val player = Mockito.mock(Player::class.java)
        Mockito.`when`(player.applicationLooper).thenReturn(Looper.getMainLooper())
        Mockito.`when`(
            player.isCommandAvailable(Player.COMMAND_GET_CURRENT_MEDIA_ITEM),
        ).thenReturn(true)
        Mockito.`when`(player.isPlaying).thenReturn(true)
        Mockito.`when`(player.playbackState).thenReturn(Player.STATE_READY)
        Mockito.`when`(player.playbackParameters).thenReturn(PlaybackParameters.DEFAULT)
        val visible = mutableStateOf(true)
        lateinit var progress: ProgressStateWithTickInterval
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            progress = rememberVisiblePlaybackProgress(
                player,
                visible.value,
            )
        }

        Mockito.`when`(player.currentPosition).thenReturn(1_250L)
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.runOnIdle {
            assertEquals(
                1_250L,
                progress.currentPositionMs,
            )
            visible.value = false
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(100)

        Mockito.`when`(player.currentPosition).thenReturn(2_750L)
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.runOnIdle {
            assertEquals(
                1_250L,
                progress.currentPositionMs,
            )
            visible.value = true
            Snapshot.sendApplyNotifications()
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.runOnIdle {
            assertEquals(
                2_750L,
                progress.currentPositionMs,
            )
        }
    }
}
