package dev.anilbeesetti.nextplayer.feature.player.buttons

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SkipButtonTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun holdingStopsSkippingWhenTheNextVideoStarts() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            composeRule.setContent {
                SkipForwardButton(
                    player = player,
                    seconds = 10,
                    modifier = Modifier.testTag("skip"),
                )
            }
            val button = composeRule.onNodeWithTag("skip")

            button.performTouchInput { down(center) }
            composeRule.mainClock.advanceTimeBy(1_000)
            composeRule.runOnIdle {
                assertTrue(player.currentPosition > 0)
                player.seekTo(
                    1,
                    0,
                )
            }
            composeRule.mainClock.advanceTimeBy(1_000)
            button.performTouchInput { up() }

            composeRule.runOnIdle {
                assertEquals(
                    0,
                    player.currentPosition,
                )
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    private class TestPlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        private var state = State.Builder()
            .setAvailableCommands(
                Player.Commands.Builder()
                    .addAll(
                        Player.COMMAND_GET_TIMELINE,
                        Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                        Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                        Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                        Player.COMMAND_SEEK_FORWARD,
                    )
                    .build(),
            )
            .setPlaylist(
                List(size = 2) { MediaItemData.Builder(it).setDurationUs(600_000_000).build() },
            )
            .setPlaybackState(Player.STATE_READY)
            .build()

        override fun getState(): State = state

        override fun handleSeek(
            mediaItemIndex: Int,
            positionMs: Long,
            seekCommand: Int,
        ): ListenableFuture<*> {
            state = state.buildUpon()
                .setCurrentMediaItemIndex(mediaItemIndex)
                .setContentPositionMs(positionMs)
                .build()
            return Futures.immediateVoidFuture()
        }
    }
}
