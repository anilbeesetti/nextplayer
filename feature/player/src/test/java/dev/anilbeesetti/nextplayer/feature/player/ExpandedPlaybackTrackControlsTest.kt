package dev.anilbeesetti.nextplayer.feature.player

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.service.CustomCommands
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackConnection
import dev.anilbeesetti.nextplayer.feature.player.service.PlaybackPresentation
import dev.anilbeesetti.nextplayer.feature.player.state.PlaybackSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
class ExpandedPlaybackTrackControlsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun modeRowShowsAudioLocallyAndAddsSubtitleWhenCasting() {
        val audio = trackGroup(
            "Main audio",
            MimeTypes.AUDIO_AAC,
        )
        val subtitle = trackGroup(
            "Captions",
            MimeTypes.TEXT_VTT,
        )
        val unsupported = trackGroup(
            "Unsupported captions",
            MimeTypes.TEXT_VTT,
        )
        val player = composeRule.runOnIdle {
            MiniPlayerTestPlayer().apply {
                val item = item(0).buildUpon().setTracks(
                    Tracks(
                        listOf(
                            track(audio),
                            track(
                                unsupported,
                                supported = false,
                            ),
                            track(subtitle),
                        ),
                    ),
                ).build()
                val commands = availableCommands.buildUpon().addAll(
                    Player.COMMAND_GET_TRACKS,
                    Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS,
                ).build()
                update {
                    setAvailableCommands(commands)
                    setPlaylist(listOf(item))
                }
            }
        }

        val connection = mutableStateOf(PlaybackConnection.LOCAL)
        val liked = mutableStateOf(false)
        val castName = "Living room television with a long device name"
        var watchVideoClicks = 0
        val commands = mutableListOf<CustomCommands>()
        try {
            composeRule.setContent {
                NextPlayerTheme {
                    PlaybackOverlayContent(
                        player = player,
                        snapshot = PlaybackSnapshot.from(player),
                        presentation = PlaybackPresentation(
                            connection = connection.value,
                            deviceName = castName,
                        ),
                        expanded = true,
                        onExpandedChanged = {},
                        compactBottom = 0.dp,
                        compactStart = 0.dp,
                        hidden = false,
                        focusRequester = remember { FocusRequester() },
                        onCompactHeightChanged = {},
                        onDismissPlayback = {},
                        onCommand = { commands.add(it) },
                        onStop = {},
                        onWatchVideo = { watchVideoClicks++ },
                        liked = liked.value,
                        onLikedChange = { liked.value = it },
                    )
                }
            }

            composeRule.onNodeWithText(composeRule.activity.getString(R.string.this_phone))
                .assertIsDisplayed()
            val videoAction = composeRule.onNodeWithTag("playback_video_action")
            val videoBounds = videoAction.getUnclippedBoundsInRoot()
            val watchVideoLabel = composeRule.activity.getString(R.string.watch_video)
            videoAction.assertContentDescriptionEquals(watchVideoLabel).performClick()
            composeRule.onNodeWithText(watchVideoLabel).assertDoesNotExist()
            composeRule.runOnIdle {
                assertEquals(
                    1,
                    watchVideoClicks,
                )
            }
            val output = composeRule.onNodeWithTag("playback_output_action")
                .getUnclippedBoundsInRoot()
            val outputChip = composeRule.onNodeWithTag(
                "playback_output_chip",
                useUnmergedTree = true,
            ).getUnclippedBoundsInRoot()
            assertEquals(
                38.dp,
                outputChip.bottom - outputChip.top,
            )
            assertEquals(
                videoBounds.bottom - videoBounds.top,
                videoBounds.right - videoBounds.left,
            )
            assertEquals(
                6.dp,
                videoBounds.left - output.right,
            )

            val transportButtons = listOf(
                R.string.player_controls_previous,
                R.string.play,
                R.string.player_controls_next,
            ).map {
                composeRule.onNodeWithContentDescription(composeRule.activity.getString(it))
                    .getUnclippedBoundsInRoot()
            }
            val previous = transportButtons[0]
            val play = transportButtons[1]
            val next = transportButtons[2]
            transportButtons.forEach {
                assertEquals(
                    80.dp,
                    it.bottom - it.top,
                )
            }
            val previousWidth = previous.right - previous.left
            val playWidth = play.right - play.left
            val nextWidth = next.right - next.left
            assertEquals(
                previousWidth.value,
                nextWidth.value,
                1f,
            )
            assertEquals(
                1.25f,
                playWidth / previousWidth,
                .02f,
            )

            val inModeRow = hasAnyAncestor(hasTestTag("playback_modes"))
            val buttons = listOf(
                R.string.player_controls_repeat,
                R.string.audio,
                R.string.subtitle,
                R.string.stop_player_session,
            )
                .map {
                    composeRule.onNode(
                        hasContentDescription(composeRule.activity.getString(it)) and inModeRow,
                    )
                }
            buttons[2].assertDoesNotExist()
            buttons[1].assertIsDisplayed()
            val metadata = composeRule.onNodeWithTag("playback_metadata").getUnclippedBoundsInRoot()
            val modes = composeRule.onNodeWithTag("playback_modes").getUnclippedBoundsInRoot()
            assertEquals(
                metadata.left,
                modes.left,
            )
            assertEquals(
                metadata.right,
                modes.right,
            )
            val shuffleLabel = composeRule.activity.getString(R.string.player_controls_shuffle)
            val shuffle = hasContentDescription(shuffleLabel) and inModeRow
            val shuffleButton = composeRule.onNode(shuffle).getUnclippedBoundsInRoot()
            val stopButton = buttons[3].getUnclippedBoundsInRoot()
            val nextUp = composeRule.onNode(hasTestTag("playback_queue_action") and inModeRow)
            val nextUpBounds = nextUp.getUnclippedBoundsInRoot()
            assertEquals(
                2.dp,
                stopButton.left - nextUpBounds.right,
            )
            assertEquals(
                modes.left,
                shuffleButton.left,
            )
            assertEquals(
                modes.right,
                stopButton.right,
            )

            val audioButton = buttons[1].getUnclippedBoundsInRoot()
            val likeLabel = composeRule.activity.getString(R.string.like_video)
            val like = composeRule.onNode(hasContentDescription(likeLabel) and inModeRow)
            val likeBounds = like.getUnclippedBoundsInRoot()
            assertTrue(buttons[0].getUnclippedBoundsInRoot().right <= likeBounds.left)
            assertTrue(likeBounds.right <= audioButton.left)
            like.performClick()
            val unlikeLabel = composeRule.activity.getString(R.string.unlike_video)
            composeRule.onNode(hasContentDescription(unlikeLabel) and inModeRow).assertIsOn()

            assertEquals(
                48.dp,
                audioButton.bottom - audioButton.top,
            )
            buttons[1].performClick()
            composeRule.onNodeWithText("Main audio").performClick()
            composeRule.runOnIdle {
                assertTrue(player.selectedTracks!!.overrides.containsKey(audio))
            }

            composeRule.runOnIdle {
                player.remote(true)
                connection.value = PlaybackConnection.CAST
            }
            videoAction.assertContentDescriptionEquals(
                composeRule.activity.getString(R.string.play_on_phone),
            ).performClick()
            composeRule.runOnIdle {
                assertEquals(
                    listOf(CustomCommands.PLAY_ON_PHONE),
                    commands,
                )
            }
            val outputLabelLayouts = mutableListOf<TextLayoutResult>()
            val castLabel = composeRule.onNodeWithText(
                castName,
                useUnmergedTree = true,
            )
            castLabel.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
                it(outputLabelLayouts)
            }
            val labelLayout = outputLabelLayouts.single().layoutInput
            assertEquals(
                1,
                labelLayout.maxLines,
            )
            assertEquals(
                TextOverflow.Ellipsis,
                labelLayout.overflow,
            )
            assertEquals(
                16.sp,
                labelLayout.style.fontSize,
            )
            assertEquals(
                FontWeight.SemiBold,
                labelLayout.style.fontWeight,
            )
            buttons.forEach { it.assertIsDisplayed() }
            val positions = buttons.map { it.getUnclippedBoundsInRoot().left }
            assertEquals(
                positions.sorted(),
                positions,
            )

            buttons[2].performClick()
            composeRule.onNodeWithText("Unsupported captions").assertDoesNotExist()
            composeRule.onNodeWithText("Captions").performClick()
            composeRule.runOnIdle {
                assertTrue(player.selectedTracks!!.overrides.containsKey(subtitle))
            }

            buttons[2].performClick()
            composeRule.onNodeWithText(
                composeRule.activity.getString(R.string.disable),
            ).performClick()
            composeRule.runOnIdle {
                assertTrue(C.TRACK_TYPE_TEXT in player.selectedTracks!!.disabledTrackTypes)
            }
            composeRule.runOnIdle {
                player.remote(false)
                connection.value = PlaybackConnection.LOCAL
            }
            buttons[2].assertDoesNotExist()
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    private fun trackGroup(label: String, mimeType: String) = TrackGroup(
        label,
        Format.Builder().setLabel(label).setSampleMimeType(mimeType).build(),
    )

    private fun track(group: TrackGroup, supported: Boolean = true) = Tracks.Group(
        group,
        false,
        intArrayOf(if (supported) C.FORMAT_HANDLED else C.FORMAT_UNSUPPORTED_SUBTYPE),
        booleanArrayOf(false),
    )
}
