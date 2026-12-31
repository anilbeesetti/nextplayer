package dev.anilbeesetti.nextplayer

import android.content.ComponentName
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import dev.anilbeesetti.nextplayer.feature.player.ui.PlaylistView
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test

class NowPlayingShuffleTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun enablingShuffleAgainChangesOrderWithoutMovingPlayback() {
        val activity = composeRule.activity
        val service = Intent(
            activity,
            PlayerService::class.java,
        )
        val player = composeRule.runOnIdle {
            MediaController.Builder(
                activity,
                SessionToken(
                    activity,
                    ComponentName(
                        activity,
                        PlayerService::class.java,
                    ),
                ),
            ).buildAsync()
        }.get(
            10,
            TimeUnit.SECONDS,
        )
        try {
            val items = List(3) { index ->
                val uri = "file:///shuffle-test-$index.mp4"
                MediaItem.Builder().setMediaId(uri).setUri(uri)
                    .setMediaMetadata(MediaMetadata.Builder().setTitle("Video $index").build())
                    .build()
            }
            composeRule.runOnIdle {
                player.setMediaItems(
                    items,
                    1,
                    5_000L,
                )
            }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.runOnIdle { player.currentTimeline.windowCount == items.size }
            }
            composeRule.setContent {
                NextPlayerTheme {
                    Box(Modifier.fillMaxSize()) {
                        PlaylistView(
                            show = true,
                            player = player,
                            renamedVideoTitles = emptyMap(),
                        )
                    }
                }
            }

            fun order(): List<Int> = composeRule.runOnIdle {
                val timeline = player.currentTimeline
                val shuffled = player.shuffleModeEnabled
                generateSequence(timeline.getFirstWindowIndex(shuffled)) { index ->
                    timeline.getNextWindowIndex(
                        index,
                        Player.REPEAT_MODE_OFF,
                        shuffled,
                    )
                }.takeWhile { it != C.INDEX_UNSET }.toList()
            }

            fun toggleShuffle(currentStateDescription: Int, enabled: Boolean) {
                composeRule.onNodeWithContentDescription(
                    activity.getString(currentStateDescription),
                )
                    .performClick()
                composeRule.waitUntil(timeoutMillis = 5_000) {
                    composeRule.runOnIdle { player.shuffleModeEnabled == enabled }
                }
            }

            toggleShuffle(
                R.string.shuffle_off,
                true,
            )
            val first = order()
            assertEquals(
                1,
                first.first(),
            )
            toggleShuffle(
                R.string.shuffle_on,
                false,
            )
            assertEquals(
                listOf(
                    0,
                    1,
                    2,
                ),
                order(),
            )
            toggleShuffle(
                R.string.shuffle_off,
                true,
            )
            val second = order()
            assertNotEquals(
                first,
                second,
            )
            assertEquals(
                1,
                second.first(),
            )
            assertEquals(
                listOf(
                    0,
                    1,
                    2,
                ),
                second.sorted(),
            )
            composeRule.runOnIdle {
                assertEquals(
                    1,
                    player.currentMediaItemIndex,
                )
                assertEquals(
                    5_000L,
                    player.currentPosition,
                )
            }
        } finally {
            composeRule.runOnIdle {
                player.release()
                activity.stopService(service)
            }
        }
    }
}
