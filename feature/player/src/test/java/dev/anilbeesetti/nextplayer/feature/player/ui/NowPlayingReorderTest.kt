package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [36],
    qualifiers = "w411dp-h915dp-port",
)
class NowPlayingReorderTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun previewsQueueOrderDuringDragAndCommitsOnceOnRelease() {
        val titles = listOf(
            "First",
            "Second",
            "Third",
        )
        val player = composeRule.runOnIdle {
            ExoPlayer.Builder(composeRule.activity).build().apply {
                setMediaItems(
                    titles.map { title ->
                        MediaItem.Builder()
                            .setUri("file:///$title.mp4")
                            .setMediaId(title)
                            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
                            .build()
                    },
                )
            }
        }
        val moves = mutableListOf<Pair<Int, Int>>()
        val playerWithMoves = object : ForwardingPlayer(player) {
            override fun moveMediaItem(currentIndex: Int, newIndex: Int) {
                moves.add(currentIndex to newIndex)
                super.moveMediaItem(
                    currentIndex,
                    newIndex,
                )
            }
        }

        try {
            composeRule.setContent {
                NextPlayerTheme {
                    Box(modifier = Modifier.fillMaxSize()) {
                        PlaylistView(
                            show = true,
                            player = playerWithMoves,
                            renamedVideoTitles = emptyMap(),
                            onDismiss = {},
                        )
                    }
                }
            }
            fun center(title: String) =
                composeRule.onNodeWithText(title).fetchSemanticsNode().boundsInRoot.center

            val first = center("First")
            val second = center("Second")
            val third = center("Third")
            val root = composeRule.onRoot()
            root.performTouchInput { down(first) }
            composeRule.mainClock.advanceTimeBy(700)
            root.performTouchInput { moveTo(second) }
            root.performTouchInput { moveTo(third) }

            assertEquals(
                first.y,
                center("Second").y,
                1f,
            )
            assertEquals(
                second.y,
                center("Third").y,
                1f,
            )
            composeRule.runOnIdle {
                assertEquals(
                    "Player calls during drag",
                    emptyList<Pair<Int, Int>>(),
                    moves,
                )
            }
            root.performTouchInput { up() }
            composeRule.runOnIdle {
                assertEquals(
                    listOf(0 to 2),
                    moves,
                )
                assertEquals(
                    listOf(
                        "Second",
                        "Third",
                        "First",
                    ),
                    (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId },
                )
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }
}
