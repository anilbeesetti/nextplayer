package dev.anilbeesetti.nextplayer.feature.player.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.nextplayer.core.model.PlayerControlsLayout
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.MediaPlayerContent
import dev.anilbeesetti.nextplayer.feature.player.PlayerUiState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h915dp-port")
class PlayerEditorPlaybackTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun cancelRestoresThePlayRequestFromBeforeEditing() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            composeRule.setContent {
                NextPlayerTheme {
                    CompositionLocalProvider(LocalInspectionMode provides true) {
                        MediaPlayerContent(
                            player = player,
                            state = PlayerUiState(
                                playerPreferences = PlayerPreferences(
                                    controlsLayout = PlayerControlsLayout.BOTTOM,
                                    controllerAutoHideTimeout = 0,
                                ),
                            ),
                            onAction = {},
                        )
                    }
                }
            }

            val more = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.more),
            )
            val customize = composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.customize_layout),
            )
            val cancel = composeRule.onNodeWithText(composeRule.activity.getString(R.string.cancel))
            composeRule.runOnIdle { assertTrue(player.playWhenReady) }
            more.performClick()
            customize.performClick()
            composeRule.runOnIdle { assertFalse(player.playWhenReady) }
            cancel.performClick()
            composeRule.runOnIdle {
                assertTrue(player.playWhenReady)
                player.pause()
            }

            more.performClick()
            customize.performClick()
            cancel.performClick()
            composeRule.runOnIdle { assertFalse(player.playWhenReady) }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    private class TestPlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        private var state = State.Builder()
            .setAvailableCommands(
                Player.Commands.Builder().addAll(
                    Player.COMMAND_GET_TIMELINE,
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_PLAY_PAUSE,
                ).build(),
            )
            .setPlaylist(
                listOf(
                    MediaItemData.Builder("video")
                        .setMediaItem(MediaItem.Builder().setMediaId("video").build())
                        .setDurationUs(60_000_000)
                        .build(),
                ),
            )
            .setPlaybackState(Player.STATE_READY)
            .setPlaybackSuppressionReason(
                Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS,
            )
            .setPlayWhenReady(
                true,
                Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
            )
            .build()

        override fun getState(): State = state

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            state = state.buildUpon()
                .setPlayWhenReady(
                    playWhenReady,
                    Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST,
                )
                .build()
            return Futures.immediateVoidFuture()
        }
    }
}
