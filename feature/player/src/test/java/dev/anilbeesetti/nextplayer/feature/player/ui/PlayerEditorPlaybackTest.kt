package dev.anilbeesetti.nextplayer.feature.player.ui

import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Looper
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutControls
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutPresets
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.applyPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.resolvePlayerLayout
import dev.anilbeesetti.nextplayer.core.model.savePlayerLayout
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.MediaPlayerContent
import dev.anilbeesetti.nextplayer.feature.player.PlayerAction
import dev.anilbeesetti.nextplayer.feature.player.PlayerUiState
import dev.anilbeesetti.nextplayer.feature.player.buttons.LoopButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.NextButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlaybackSpeedButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.PreviousButton
import dev.anilbeesetti.nextplayer.feature.player.buttons.ShuffleButton
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.CustomizeControlsScreen
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h915dp-port")
class PlayerEditorPlaybackTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun repeatedPlayPauseShortcutsBothControlPlayback() {
        val player = composeRule.runOnIdle { TestPlayer().apply { pause() } }
        try {
            val layout = BottomControlsLayout.Default.copy(
                shortcuts = List(2) { BottomControlAction.PLAY_PAUSE },
            )
            val controls = PlayerLayoutControls(portraitBottomControls = layout)
            val savedLayout = testPreferences.savedPlayerLayouts.single().copy(controls = controls)
            showPlayer(
                player = player,
                preferences = { testPreferences.savePlayerLayout(savedLayout) },
            )

            val buttons = composeRule.onAllNodesWithContentDescription(
                composeRule.activity.getString(R.string.play_pause),
            ).assertCountEquals(3)
            repeat(2) { index ->
                buttons[index].assertIsDisplayed().assertIsEnabled().performClick()
                composeRule.runOnIdle {
                    assertTrue(player.playWhenReady)
                    player.pause()
                }
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun playbackPageShowsTheTitleAndPlayPauseWhenTheFirstRequestIsReady() {
        val player = composeRule.runOnIdle { TestPlayer() }
        var requestPending by mutableStateOf(true)
        val title = "First video.mp4"
        val playPause = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.play_pause),
        )
        try {
            showPlayer(
                player = player,
                preferences = { PlayerPreferences() },
                isPlaybackRequestPending = { requestPending },
            )
            playPause.assertDoesNotExist()
            composeRule.onNodeWithText(title).assertDoesNotExist()

            composeRule.runOnIdle {
                player.publishTitle(title)
                requestPending = false
            }

            composeRule.onNodeWithText(title).assertIsDisplayed()
            playPause.assertIsDisplayed().assertIsEnabled()
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun previewPlayerEnablesPlaybackControls() {
        composeRule.setContent {
            NextPlayerTheme {
                val player = rememberPreviewPlayer()
                Column {
                    PreviousButton(player = player)
                    NextButton(player = player)
                    PlaybackSpeedButton(
                        player = player,
                        onClick = {},
                    )
                    LoopButton(player = player)
                    ShuffleButton(player = player)
                }
            }
        }

        val context = composeRule.activity
        listOf(
            R.string.player_controls_previous,
            R.string.player_controls_next,
            R.string.select_playback_speed,
            R.string.loop_mode_off,
            R.string.shuffle_off,
        ).forEach { label ->
            composeRule.onNodeWithContentDescription(context.getString(label)).assertIsEnabled()
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun portraitGridShowsControlsBeforeResumingAndRestoresTheEditorWithoutApplyingIt() {
        val restorationTester = StateRestorationTester(composeRule)
        val preferences = PlayerPreferences()
        val page = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this).apply {
                currentState = Lifecycle.State.STARTED
            }
        }
        var applied = false
        restorationTester.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(LocalLifecycleOwner provides page) {
                    CustomizeControlsScreen(
                        preferences = preferences,
                        onSave = {},
                        onApply = { applied = true },
                        onDelete = {},
                        onNavigateUp = {},
                        layoutOrientation = BottomControlsOrientation.PORTRAIT,
                        gridScaffold = { _, content ->
                            content(
                                Modifier.fillMaxSize(),
                                PaddingValues(
                                    top = 64.dp,
                                    bottom = 48.dp,
                                ),
                            )
                        },
                    )
                }
            }
        }
        val activity = composeRule.activity
        val mxCard = composeRule.onNodeWithContentDescription(
            activity.getString(R.string.player_layout_mx),
        )
        val youtubeCard = composeRule.onNodeWithContentDescription(
            activity.getString(R.string.player_layout_youtube),
        )
        val cancel = composeRule.onNodeWithText(activity.getString(R.string.cancel))
        val grid = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex),
        )
        assertEquals(
            composeRule.onRoot().getUnclippedBoundsInRoot(),
            grid.getUnclippedBoundsInRoot(),
        )
        val cardBounds = mxCard.getUnclippedBoundsInRoot()
        assertEquals(
            64.dp,
            cardBounds.top,
        )
        val initialPreview = youtubeCard.captureToImage().toPixelMap()
        // The YouTube preview has a centered transport row. A blank frame would be all black here.
        assertTrue(
            (initialPreview.height / 3 until initialPreview.height * 2 / 3).any { y ->
                (initialPreview.width / 3 until initialPreview.width * 2 / 3).any { x ->
                    initialPreview[x, y].red > 0.5f
                }
            },
        )
        composeRule.runOnIdle { page.lifecycle.currentState = Lifecycle.State.RESUMED }
        assertEquals(
            cardBounds,
            mxCard.getUnclippedBoundsInRoot(),
        )
        assertTrue(
            initialPreview.buffer.contentEquals(youtubeCard.captureToImage().toPixelMap().buffer),
        )
        assertSharedPreviewOpens(
            mxCard,
            previewTag = "portrait-controls-preview",
        )
        cancel.assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()
        cancel.assertIsDisplayed().performClick()
        mxCard.assertIsDisplayed()
        composeRule.runOnIdle { assertFalse(applied) }
    }

    @Test
    @Config(qualifiers = "w915dp-h411dp-land")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun landscapeGridExpandsThePresetPreviewAndSupportsPredictiveBack() {
        composeRule.setContent {
            NextPlayerTheme {
                CustomizeControlsScreen(
                    preferences = PlayerPreferences(),
                    onSave = {},
                    onApply = { error("Backing out should not apply the preset") },
                    onDelete = {},
                    onNavigateUp = {},
                    layoutOrientation = BottomControlsOrientation.LANDSCAPE,
                    gridScaffold = { _, content ->
                        content(
                            Modifier.fillMaxSize(),
                            PaddingValues(),
                        )
                    },
                )
            }
        }
        val activity = composeRule.activity
        val mxCard = composeRule.onNodeWithContentDescription(
            activity.getString(R.string.player_layout_mx),
        )
        assertSharedPreviewOpens(
            mxCard,
            previewTag = "landscape-controls-preview",
        )
        val actionPositions = listOf(
            composeRule.onNodeWithContentDescription(activity.getString(R.string.settings)),
            composeRule.onNodeWithContentDescription(activity.getString(R.string.undo)),
            composeRule.onNodeWithContentDescription(activity.getString(R.string.redo)),
            composeRule.onNodeWithText(activity.getString(R.string.apply)),
            composeRule.onNodeWithText(activity.getString(R.string.cancel)),
        ).map { it.getUnclippedBoundsInRoot().top }
        assertTrue(actionPositions.zipWithNext().all { (above, below) -> above < below })

        val dispatcher = activity.onBackPressedDispatcher
        val preview = composeRule.onNodeWithTag(
            "landscape-controls-preview",
            useUnmergedTree = true,
        )
        val expandedWidth = preview.fetchSemanticsNode().boundsInRoot.width
        startBackGesture()
        val returningBounds = preview.fetchSemanticsNode().boundsInRoot
        assertTrue(returningBounds.width < expandedWidth)
        assertOpaquePreview(returningBounds)
        composeRule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        assertEquals(
            expandedWidth,
            preview.fetchSemanticsNode().boundsInRoot.width,
            1f,
        )
        startBackGesture()
        composeRule.runOnIdle { dispatcher.onBackPressed() }
        mxCard.assertIsDisplayed()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun portraitPreviewReturnsBeneathTheTopBarOfAScrolledGrid() {
        assertPreviewReturnsBeneathTopBar(
            BottomControlsOrientation.PORTRAIT,
            previewTag = "portrait-controls-preview",
        )
    }

    @Test
    @Config(qualifiers = "w915dp-h411dp-land")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun landscapePreviewReturnsBeneathTheTopBarOfAScrolledGrid() {
        assertPreviewReturnsBeneathTopBar(
            BottomControlsOrientation.LANDSCAPE,
            previewTag = "landscape-controls-preview",
        )
    }

    private fun assertPreviewReturnsBeneathTopBar(
        orientation: BottomControlsOrientation,
        previewTag: String,
    ) {
        composeRule.setContent {
            NextPlayerTheme {
                CustomizeControlsScreen(
                    preferences = PlayerPreferences(),
                    onSave = {},
                    onDelete = {},
                    onNavigateUp = {},
                    layoutOrientation = orientation,
                    gridScaffold = { topBarModifier, content ->
                        Box {
                            content(
                                Modifier.fillMaxSize(),
                                PaddingValues(
                                    top = 80.dp,
                                    bottom = 800.dp,
                                ),
                            )
                            Box(
                                topBarModifier.testTag("top-bar")
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .background(Color.Magenta),
                            )
                        }
                    },
                )
            }
        }
        val activity = composeRule.activity
        val dispatcher = activity.onBackPressedDispatcher
        val mxCard = composeRule.onNodeWithContentDescription(
            activity.getString(R.string.player_layout_mx),
        )
        val preview = composeRule.onNodeWithTag(
            previewTag,
            useUnmergedTree = true,
        )
        val topBar = composeRule.onNodeWithTag("top-bar").fetchSemanticsNode().boundsInRoot
        fun assertTopBarCovers(previewBounds: Rect) {
            val y = topBar.bottom - 4f
            assertTrue(
                "Expected $previewBounds to pass beneath $topBar",
                previewBounds.top < y && previewBounds.bottom > topBar.bottom,
            )
            val pixels = composeRule.onRoot().captureToImage().toPixelMap()
            assertEquals(
                Color.Magenta,
                pixels[previewBounds.center.x.toInt(), y.toInt()],
            )
        }
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy))
            .performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy ->
                scrollBy(
                    0f,
                    60f,
                )
            }

        mxCard.performClick()
        val expandedBounds = preview.fetchSemanticsNode().boundsInRoot
        startBackGesture(progress = 0.97f)
        val returningBounds = preview.fetchSemanticsNode().boundsInRoot
        assertTopBarCovers(returningBounds)
        assertOpaquePreview(returningBounds)

        composeRule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
        assertEquals(
            expandedBounds,
            preview.fetchSemanticsNode().boundsInRoot,
        )
        composeRule.onNodeWithTag("top-bar").assertDoesNotExist()

        startBackGesture(progress = 0.97f)
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { dispatcher.onBackPressed() }
        // Cover the whole handoff from the overlay back to the grid.
        repeat(20) {
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
            assertTopBarCovers(returningBounds)
        }
        composeRule.mainClock.autoAdvance = true

        listOf(
            R.string.cancel,
            R.string.apply,
        ).forEach { action ->
            mxCard.performClick()
            composeRule.waitForIdle()
            composeRule.mainClock.autoAdvance = false
            composeRule.onNodeWithText(activity.getString(action))
                .performSemanticsAction(SemanticsActions.OnClick)
            composeRule.mainClock.advanceTimeUntil {
                preview.fetchSemanticsNode().boundsInRoot.width < returningBounds.width + 2f
            }
            assertTopBarCovers(preview.fetchSemanticsNode().boundsInRoot)
            composeRule.mainClock.autoAdvance = true
            mxCard.assertIsDisplayed()
        }
    }

    @Test
    fun landscapeGridEditsInPortraitWithActionsAboveAndBelowThePreview() {
        composeRule.setContent {
            NextPlayerTheme {
                CustomizeControlsScreen(
                    preferences = PlayerPreferences(),
                    onSave = {},
                    onDelete = {},
                    onNavigateUp = {},
                    layoutOrientation = BottomControlsOrientation.LANDSCAPE,
                    gridScaffold = { _, content ->
                        content(
                            Modifier.fillMaxSize(),
                            PaddingValues(),
                        )
                    },
                )
            }
        }
        val activity = composeRule.activity
        val mxCard = composeRule.onNodeWithContentDescription(
            activity.getString(R.string.player_layout_mx),
        )
        mxCard.performClick()
        val preview = composeRule.onNodeWithTag("landscape-controls-preview")
            .fetchSemanticsNode().boundsInRoot
        val window = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val cancel = composeRule.onNodeWithText(activity.getString(R.string.cancel))
        val settings = composeRule.onNodeWithContentDescription(
            activity.getString(R.string.settings),
        )
        assertEquals(
            Configuration.ORIENTATION_PORTRAIT,
            activity.resources.configuration.orientation,
        )
        assertEquals(
            preview.height * (window.height / window.width),
            preview.width,
            2f,
        )
        assertTrue(cancel.fetchSemanticsNode().boundsInRoot.bottom < preview.top)
        assertTrue(settings.fetchSemanticsNode().boundsInRoot.top > preview.bottom)
        cancel.performClick()
        mxCard.assertIsDisplayed()
    }

    @Test
    fun rotatingDuringPlaybackLayoutEditingStillAppliesTheLandscapeDraft() {
        val player = composeRule.runOnIdle { TestPlayer() }
        val activity = composeRule.activity
        val landscape = BottomControlsOrientation.LANDSCAPE
        val portrait = BottomControlsOrientation.PORTRAIT
        val initial = PlayerPreferences(
            activePlayerLayoutIds = mapOf(landscape to PlayerLayoutPresets.Mx),
            controllerAutoHideTimeout = 0,
        )
        var preferences by mutableStateOf(initial)
        var deviceOrientation by mutableStateOf(Configuration.ORIENTATION_LANDSCAPE)
        val restoration = StateRestorationTester(composeRule)
        composeRule.runOnIdle {
            val packageManager = shadowOf(activity.packageManager)
            packageManager.setSystemFeature(
                PackageManager.FEATURE_SCREEN_PORTRAIT,
                true,
            )
            packageManager.setSystemFeature(
                PackageManager.FEATURE_SCREEN_LANDSCAPE,
                true,
            )
        }
        try {
            restoration.setContent {
                NextPlayerTheme {
                    val configuration = Configuration(LocalConfiguration.current).apply {
                        orientation = deviceOrientation
                    }
                    CompositionLocalProvider(
                        LocalConfiguration provides configuration,
                        LocalInspectionMode provides true,
                    ) {
                        MediaPlayerContent(
                            player = player,
                            state = PlayerUiState(playerPreferences = preferences),
                            onAction = { action ->
                                if (action is PlayerAction.ApplyPlayerLayout) {
                                    preferences = preferences.applyPlayerLayout(
                                        action.layout,
                                        action.orientation,
                                    )
                                }
                            },
                        )
                    }
                }
            }
            openMore()
            openLayoutEditor()
            val addShortcut = composeRule.onNodeWithContentDescription(
                activity.getString(R.string.add_shortcut_slot),
            )
            addShortcut.performClick()
            composeRule.runOnIdle { deviceOrientation = Configuration.ORIENTATION_PORTRAIT }
            restoration.emulateSavedInstanceStateRestore()
            composeRule.onNodeWithTag("landscape-controls-preview").assertIsDisplayed()
            composeRule.onNodeWithText(activity.getString(R.string.apply)).performClick()
            composeRule.onNodeWithText(activity.getString(R.string.save)).performClick()
            composeRule.runOnIdle {
                val copy = preferences.resolvePlayerLayout(landscape)
                val original = initial.resolvePlayerLayout(landscape)
                assertEquals(
                    original.id,
                    copy.basePresetId,
                )
                assertEquals(
                    original.controls.landscapeBottomControls.shortcutSlotCount + 1,
                    copy.controls.landscapeBottomControls.shortcutSlotCount,
                )
                assertEquals(
                    original.controls.portraitBottomControls,
                    copy.controls.portraitBottomControls,
                )
                assertEquals(
                    initial.resolvePlayerLayout(portrait),
                    preferences.resolvePlayerLayout(portrait),
                )
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    private fun assertSharedPreviewOpens(card: SemanticsNodeInteraction, previewTag: String) {
        val preview = composeRule.onNodeWithTag(
            previewTag,
            useUnmergedTree = true,
        )
        val cardWidth = card.fetchSemanticsNode().boundsInRoot.width
        composeRule.mainClock.autoAdvance = false
        try {
            card.performSemanticsAction(SemanticsActions.OnClick)
            repeat(9) {
                composeRule.mainClock.advanceTimeByFrame()
                composeRule.waitForIdle()
            }
            val expandingBounds = preview.fetchSemanticsNode().boundsInRoot
            assertOpaquePreview(expandingBounds)
            val expandingWidth = expandingBounds.width
            composeRule.mainClock.advanceTimeBy(400)
            val expandedWidth = preview.fetchSemanticsNode().boundsInRoot.width
            assertTrue(
                "Expected a shared frame between $cardWidth and $expandedWidth, got $expandingWidth",
                expandingWidth > cardWidth && expandingWidth < expandedWidth,
            )
        } finally {
            composeRule.mainClock.autoAdvance = true
        }
    }

    private fun assertOpaquePreview(bounds: Rect) {
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        assertEquals(
            Color.Black,
            pixels[bounds.center.x.toInt(), bounds.center.y.toInt()],
        )
    }

    @Test
    @Config(qualifiers = "w915dp-h411dp-land")
    fun landscapeCarouselShowsLayoutActionsOnlyInTheCardDialog() {
        composeRule.setContent {
            NextPlayerTheme {
                CustomizeControlsScreen(
                    preferences = testPreferences,
                    onSave = {},
                    onApply = {},
                    onDelete = {},
                    onNavigateUp = {},
                )
            }
        }
        val context = composeRule.activity
        val title = composeRule.onNodeWithText("Test layout").fetchSemanticsNode().boundsInRoot
        val exit = composeRule.onNodeWithText(context.getString(R.string.exit))
            .fetchSemanticsNode().boundsInRoot
        val inUse = composeRule.onNodeWithText(context.getString(R.string.player_layout_in_use))
            .fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithContentDescription(context.getString(R.string.layout_settings))
            .assertDoesNotExist()
        assertTrue(title.left >= exit.right && title.right <= inUse.left)
        assertEquals(
            exit.center.y,
            title.center.y,
            2f,
        )
        assertEquals(
            inUse.center.y,
            title.center.y,
            2f,
        )

        val card = composeRule.onNodeWithContentDescription("Test layout")
        val customize = composeRule.onNodeWithText(context.getString(R.string.customize_layout))
        val windowHeight = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.height
        assertTrue(card.fetchSemanticsNode().boundsInRoot.height >= windowHeight * 0.7f)
        customize.assertDoesNotExist()
        card.performClick()
        composeRule.onNodeWithText(context.getString(R.string.settings)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.cancel)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.copy_player_layout_action))
            .assertIsDisplayed()
        customize.performClick()
        composeRule.onNodeWithText(context.getString(R.string.media_name)).assertExists()
    }

    @Test
    fun activeLayoutEditorStartsAfterTheMoreOverlayFinishesClosing() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showPlayer(player)
            val context = composeRule.activity
            val moreTitle = composeRule.onNodeWithText(context.getString(R.string.more))
            val editorTitle = composeRule.onNodeWithText(context.getString(R.string.media_name))
            openMore()
            moreTitle.assertExists()
            composeRule.mainClock.autoAdvance = false
            openLayoutEditor()
            composeRule.mainClock.advanceTimeByFrame()
            moreTitle.assertExists()
            editorTitle.assertDoesNotExist()

            composeRule.mainClock.advanceTimeUntil(timeoutMillis = 1_500) {
                composeRule.onAllNodesWithText(context.getString(R.string.media_name))
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.mainClock.advanceTimeBy(1_500)
            moreTitle.assertDoesNotExist()
            editorTitle.assertExists()
            composeRule.onNodeWithText(context.getString(R.string.exit)).assertDoesNotExist()
        } finally {
            composeRule.mainClock.autoAdvance = true
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun backingOutRestoresThePlayRequestFromBeforeEditing() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showPlayer(player)

            val cancel = composeRule.onNodeWithText(
                composeRule.activity.getString(R.string.cancel),
            )
            composeRule.runOnIdle { assertTrue(player.playWhenReady) }
            openMore()
            openLayoutEditor()
            composeRule.runOnIdle { assertFalse(player.playWhenReady) }
            cancel.performClick()
            composeRule.runOnIdle {
                assertTrue(player.playWhenReady)
                player.pause()
            }

            openMore()
            openLayoutEditor()
            val editorButtonWidth = cancel.fetchSemanticsNode().boundsInRoot.width
            val dispatcher = composeRule.activity.onBackPressedDispatcher
            startBackGesture()
            assertTrue(cancel.fetchSemanticsNode().boundsInRoot.width < editorButtonWidth)
            composeRule.runOnIdle { dispatcher.dispatchOnBackCancelled() }
            cancel.assertIsDisplayed()
            startBackGesture()
            composeRule.runOnIdle { dispatcher.onBackPressed() }
            cancel.assertDoesNotExist()
            composeRule.runOnIdle { assertFalse(player.playWhenReady) }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun systemBackKeepsPlaybackPausedUntilDiscardIsConfirmed() {
        val player = composeRule.runOnIdle { TestPlayer() }
        try {
            showPlayer(player)
            openMore()
            openLayoutEditor()
            val context = composeRule.activity
            val slot = context.getString(
                R.string.bottom_controls_slot,
                context.getString(R.string.bottom_controls_title_actions),
                1,
                context.getString(R.string.select_decoders),
            )
            composeRule.onNodeWithContentDescription(slot).performClick()
            composeRule.onNodeWithText(context.getString(R.string.none)).performClick()
            val confirmation = composeRule.onNodeWithText(
                context.getString(R.string.discard_control_layout_title),
            )

            composeRule.runOnIdle { context.onBackPressedDispatcher.onBackPressed() }
            confirmation.assertExists()
            composeRule.runOnIdle { assertFalse(player.playWhenReady) }
            composeRule.onNodeWithText(
                context.getString(R.string.keep_editing_control_layout),
            ).performClick()
            confirmation.assertDoesNotExist()
            composeRule.onNodeWithText(
                context.getString(R.string.apply),
            ).assertIsEnabled()

            composeRule.runOnIdle { context.onBackPressedDispatcher.onBackPressed() }
            composeRule.onNodeWithText(
                context.getString(R.string.discard_control_layout),
            ).performClick()
            confirmation.assertDoesNotExist()
            composeRule.runOnIdle { assertTrue(player.playWhenReady) }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun applyingEditsUpdatesTheActiveCustomLayoutInPlace() {
        val player = composeRule.runOnIdle { TestPlayer() }
        var preferences by mutableStateOf(testPreferences)
        try {
            showPlayer(
                player,
                preferences = { preferences },
            ) { action ->
                if (action is PlayerAction.SavePlayerLayout) {
                    preferences = preferences.savePlayerLayout(action.layout)
                }
            }
            openMore()
            openLayoutEditor()
            composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(R.string.add_shortcut_slot),
            ).performClick()
            composeRule.onNodeWithText(
                composeRule.activity.getString(R.string.apply),
            ).performClick()

            composeRule.runOnIdle {
                val activeLayout = preferences.activePlayerLayout
                assertEquals(
                    "test",
                    activeLayout.id,
                )
                assertEquals(
                    1,
                    preferences.savedPlayerLayouts.size,
                )
                assertEquals(
                    6,
                    activeLayout.controls.portraitBottomControls.shortcutSlotCount,
                )
                assertTrue(player.playWhenReady)
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    @Test
    fun editingAPresetKeepsTheDraftUntilItsNamedCopyIsSavedAndApplied() {
        val player = composeRule.runOnIdle { TestPlayer() }
        val startingPreferences = PlayerPreferences(controllerAutoHideTimeout = 0)
        var preferences by mutableStateOf(startingPreferences)
        val restoration = StateRestorationTester(composeRule)
        try {
            restoration.setContent {
                NextPlayerTheme {
                    CompositionLocalProvider(LocalInspectionMode provides true) {
                        MediaPlayerContent(
                            player = player,
                            state = PlayerUiState(playerPreferences = preferences),
                            onAction = { action ->
                                if (action is PlayerAction.ApplyPlayerLayout) {
                                    preferences = preferences.applyPlayerLayout(action.layout)
                                }
                            },
                        )
                    }
                }
            }

            openMore()
            openLayoutEditor()
            val context = composeRule.activity
            composeRule.onNodeWithContentDescription(context.getString(R.string.add_shortcut_slot))
                .performClick()
            val apply = composeRule.onNodeWithText(context.getString(R.string.apply))
            val suggestedName = context.getString(
                R.string.player_layout_copy_name,
                1,
                context.getString(R.string.player_layout_youtube),
            )
            apply.performClick()
            composeRule.onNodeWithText(suggestedName).assertIsDisplayed()
            val cancelLabel = context.getString(R.string.cancel)
            composeRule.onNode(hasText(cancelLabel) and hasAnyAncestor(isDialog())).performClick()
            apply.assertIsEnabled()
            composeRule.runOnIdle {
                assertEquals(
                    startingPreferences,
                    preferences,
                )
                assertFalse(player.playWhenReady)
            }

            apply.performClick()
            composeRule.onNode(hasSetTextAction()).performTextReplacement("My layout")
            restoration.emulateSavedInstanceStateRestore()
            composeRule.onNodeWithText("My layout").assertIsDisplayed()
            composeRule.onNodeWithText(context.getString(R.string.save)).performClick()

            composeRule.runOnIdle {
                val copied = preferences.savedPlayerLayouts.single()
                val original = startingPreferences.activePlayerLayout
                assertEquals(
                    copied.id,
                    preferences.activePlayerLayout.id,
                )
                assertEquals(
                    "My layout",
                    copied.name,
                )
                assertEquals(
                    PlayerLayoutPresets.YouTube,
                    copied.basePresetId,
                )
                assertEquals(
                    6,
                    copied.controls.portraitBottomControls.shortcutSlotCount,
                )
                assertEquals(
                    original.controls.landscapeBottomControls,
                    copied.controls.landscapeBottomControls,
                )
                assertEquals(
                    original,
                    preferences.playerLayouts.single { it.id == original.id },
                )
                assertTrue(player.playWhenReady)
            }
        } finally {
            composeRule.runOnIdle { player.release() }
        }
    }

    private fun startBackGesture(progress: Float = 0.65f) {
        val dispatcher = composeRule.activity.onBackPressedDispatcher
        composeRule.runOnIdle {
            dispatcher.dispatchOnBackStarted(
                BackEventCompat(
                    0f,
                    200f,
                    0f,
                    BackEventCompat.EDGE_LEFT,
                ),
            )
            dispatcher.dispatchOnBackProgressed(
                BackEventCompat(
                    300f,
                    200f,
                    progress,
                    BackEventCompat.EDGE_LEFT,
                ),
            )
        }
    }

    private fun openMore() {
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.more))
            .performClick()
    }

    private fun openLayoutEditor() {
        composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.customize_layout),
        ).performClick()
    }

    private val testPreferences = PlayerPreferences(
        activePlayerLayoutId = "test",
        savedPlayerLayouts = listOf(
            SavedPlayerLayout(
                "test",
                "Test layout",
                PlayerLayoutControls(),
            ),
        ),
        controllerAutoHideTimeout = 0,
    )

    private fun showPlayer(
        player: Player,
        preferences: () -> PlayerPreferences = { testPreferences },
        isPlaybackRequestPending: () -> Boolean = { false },
        onAction: (PlayerAction) -> Unit = {},
    ) {
        composeRule.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    MediaPlayerContent(
                        player = player,
                        state = PlayerUiState(playerPreferences = preferences()),
                        onAction = onAction,
                        isPlaybackRequestPending = isPlaybackRequestPending(),
                    )
                }
            }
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

        fun publishTitle(title: String) {
            val item = MediaItem.Builder().setMediaId("video")
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
                .build()
            state = state.buildUpon().setPlaylist(
                listOf(
                    MediaItemData.Builder("video")
                        .setMediaItem(item)
                        .setDurationUs(60_000_000)
                        .build(),
                ),
            ).build()
            invalidateState()
        }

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
