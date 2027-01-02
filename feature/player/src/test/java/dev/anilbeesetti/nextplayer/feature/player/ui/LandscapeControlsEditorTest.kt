package dev.anilbeesetti.nextplayer.feature.player.ui

import android.graphics.Rect
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.DisplayCutoutCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import dev.anilbeesetti.nextplayer.core.model.BottomControlAction
import dev.anilbeesetti.nextplayer.core.model.BottomControlsLayout
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.PlaybackControlsPosition
import dev.anilbeesetti.nextplayer.core.model.PlayerControlBackground
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutControls
import dev.anilbeesetti.nextplayer.core.model.PlayerLayoutOptions
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SavedPlayerLayout
import dev.anilbeesetti.nextplayer.core.model.SeekbarLayout
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.QuickSettingsSheet
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerColorTheme
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.LocalPlayerControlBackground
import dev.anilbeesetti.nextplayer.feature.player.buttons.PlayerButtonBlackAlpha
import dev.anilbeesetti.nextplayer.feature.player.state.rememberChaptersState
import dev.anilbeesetti.nextplayer.feature.player.state.rememberVisiblePlaybackProgress
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomPlayPauseSize
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.BottomTransportSpacing
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsBottomView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.ControlsMiddleView
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.CustomizeControlsScreen
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.LocalAvoidControlsDisplayCutout
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.LocalPlayerControlsInsetsOverride
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.PlayerControlsEditor
import dev.anilbeesetti.nextplayer.feature.player.ui.controls.playerControlsInsets
import dev.anilbeesetti.nextplayer.feature.player.ui.preview.rememberPreviewPlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w850dp-h390dp-land")
class LandscapeControlsEditorTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(qualifiers = "w600dp-h390dp-land")
    fun editorSettingsSheetKeepsItsPositionWhenSystemBarsHide() {
        lateinit var sheetView: View
        composeRule.setContent {
            NextPlayerTheme {
                QuickSettingsSheet(
                    onDismiss = {},
                    reserveSystemBarSpace = true,
                ) {
                    val view = LocalView.current
                    SideEffect { sheetView = view }
                    Text("Layout setting")
                }
            }
        }

        val statusBars = WindowInsetsCompat.Type.statusBars()
        val navigationBars = WindowInsetsCompat.Type.navigationBars()
        val statusBarInsets = Insets.of(
            0,
            48,
            0,
            0,
        )
        val navigationBarInsets = Insets.of(
            32,
            0,
            0,
            36,
        )
        fun dispatchBars(visible: Boolean) {
            val insets = WindowInsetsCompat.Builder()
                .setInsetsIgnoringVisibility(
                    statusBars,
                    statusBarInsets,
                )
                .setInsetsIgnoringVisibility(
                    navigationBars,
                    navigationBarInsets,
                )
                .setInsets(
                    statusBars,
                    if (visible) statusBarInsets else Insets.NONE,
                )
                .setInsets(
                    navigationBars,
                    if (visible) navigationBarInsets else Insets.NONE,
                )
                .setVisible(
                    statusBars or navigationBars,
                    visible,
                )
                .build()
            composeRule.runOnIdle {
                val content = sheetView.rootView.findViewById<View>(android.R.id.content)
                ViewCompat.dispatchApplyWindowInsets(
                    content,
                    insets,
                )
            }
        }

        val setting = composeRule.onNodeWithText("Layout setting")
        setting.assertIsDisplayed()
        dispatchBars(visible = true)
        val visibleBounds = setting.getUnclippedBoundsInRoot()
        dispatchBars(visible = false)
        assertEquals(
            visibleBounds,
            setting.getUnclippedBoundsInRoot(),
        )
    }

    @Test
    fun controlsEditorRestoresItsDraftAndHistoryAfterRemovalAndSavedStateRestore() {
        val layout = SavedPlayerLayout(
            "test-layout",
            "Test layout",
            PlayerLayoutControls(),
        )
        val preferences = PlayerPreferences(
            savedPlayerLayouts = listOf(layout),
            activePlayerLayoutId = layout.id,
        )
        var showStudio by mutableStateOf(true)
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            NextPlayerTheme {
                val stateHolder = rememberSaveableStateHolder()
                if (showStudio) {
                    stateHolder.SaveableStateProvider("studio") {
                        CustomizeControlsScreen(
                            preferences = preferences,
                            onSave = { error("The draft has not been applied") },
                            onApply = {},
                            onDelete = {},
                            onNavigateUp = {},
                        )
                    }
                }
            }
        }
        fun action(id: Int) =
            composeRule.onNodeWithContentDescription(composeRule.activity.getString(id))
        fun row(id: Int) = composeRule.onNodeWithText(composeRule.activity.getString(id))
        composeRule.onNodeWithContentDescription(layout.name).performClick()
        row(R.string.customize_layout).performClick()
        action(R.string.settings).performClick()
        row(R.string.player_control_backgrounds).performClick()
        row(R.string.player_control_background_material).performClick()
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)
        action(R.string.undo).performClick()

        composeRule.runOnIdle { showStudio = false }
        composeRule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.runOnIdle { showStudio = true }

        action(R.string.settings).assertIsDisplayed()
        action(R.string.redo).assertIsEnabled().performClick()
        action(R.string.undo).assertIsEnabled()
        action(R.string.redo).assertIsNotEnabled()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.apply)).assertIsEnabled()
    }

    @Test
    @Config(sdk = [36])
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun layoutSettingsAreUndoableAndSaveOnlyOnApply() {
        val original = PlayerLayoutControls(
            landscapeBottomControls = BottomControlsLayout.Default.copy(
                shortcuts = listOf(BottomControlAction.SPEED),
            ),
        )
        var saved = original
        lateinit var colorScheme: ColorScheme
        var editorBackground = Color.Unspecified
        var darkTheme by mutableStateOf(false)
        composeRule.setContent {
            NextPlayerTheme(
                darkTheme = darkTheme,
                dynamicColor = false,
            ) {
                val background = MaterialTheme.colorScheme.surfaceContainer
                SideEffect { editorBackground = background }
                NextPlayerColorTheme(darkTheme = true) {
                    val colors = MaterialTheme.colorScheme
                    SideEffect { colorScheme = colors }
                }
                val player = rememberPreviewPlayer()
                val progress = rememberVisiblePlaybackProgress(
                    player,
                    visible = false,
                )
                PlayerControlsEditor(
                    layout = original.landscapeBottomControls,
                    progressState = progress,
                    chaptersState = rememberChaptersState(
                        player,
                        progress,
                    ),
                    showRemainingTime = false,
                    showRemainingTimeAtEnd = false,
                    onEdit = { saved = it.applyTo(original) },
                    onDismiss = {},
                )
            }
        }
        fun action(id: Int) =
            composeRule.onNodeWithContentDescription(composeRule.activity.getString(id))
        fun row(id: Int) = composeRule.onNodeWithText(composeRule.activity.getString(id))
        fun SemanticsNodeInteraction.previewFill(): Color {
            val pixels = captureToImage().toPixelMap()
            return pixels[
                pixels.width / 2,
                pixels.height / 12,
            ]
        }
        val speed = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(
                R.string.bottom_controls_slot,
                composeRule.activity.getString(R.string.bottom_controls_shortcuts),
                1,
                composeRule.activity.getString(R.string.playback_speed),
            ),
        )
        val playback = action(R.string.playback_controls_group)
        val seekbar = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            useUnmergedTree = true,
        )
        assertEquals(
            16f,
            seekbar.getUnclippedBoundsInRoot().heightDp,
            1f,
        )
        val previewNavigationBar = composeRule.onNodeWithTag("preview-navigation-bar")
        previewNavigationBar.assertIsDisplayed()
        assertEquals(
            PlayerButtonBlackAlpha.compositeOver(colorScheme.surfaceContainerHigh),
            speed.previewFill(),
        )
        fun editorBackgroundPixel(): Color {
            val pixels = composeRule.onRoot().captureToImage().toPixelMap()
            return pixels[4, pixels.height / 2]
        }
        val lightEditor = editorBackground
        val previewFill = speed.previewFill()
        assertEquals(
            lightEditor,
            editorBackgroundPixel(),
        )
        composeRule.runOnIdle { darkTheme = true }
        val darkEditor = editorBackgroundPixel()
        assertTrue(darkEditor != lightEditor)
        assertEquals(
            editorBackground,
            darkEditor,
        )
        assertEquals(
            previewFill,
            speed.previewFill(),
        )
        composeRule.runOnIdle { darkTheme = false }
        action(R.string.settings).performClick()
        row(R.string.player_control_backgrounds).performClick()
        row(R.string.player_control_background_transparent).performClick()
        row(R.string.player_control_backgrounds).assertIsDisplayed()
        row(R.string.player_control_backgrounds).performClick()
        row(R.string.player_control_background_material).performClick()
        row(R.string.avoid_controls_display_cutout).performClick()
        row(R.string.show_system_bars_with_controls).performClick()
        row(R.string.done).assertDoesNotExist()
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss))
            .performSemanticsAction(SemanticsActions.Dismiss)
        previewNavigationBar.assertDoesNotExist()
        assertEquals(
            20f,
            seekbar.getUnclippedBoundsInRoot().heightDp,
            1f,
        )
        assertEquals(
            colorScheme.tertiaryContainer,
            speed.previewFill(),
        )
        assertEquals(
            colorScheme.tertiaryFixedDim,
            playback.previewFill(),
        )
        repeat(3) { action(R.string.undo).performClick() }
        assertEquals(
            Color.Black,
            speed.previewFill(),
        )
        action(R.string.undo).performClick()
        previewNavigationBar.assertIsDisplayed()
        assertEquals(
            16f,
            seekbar.getUnclippedBoundsInRoot().heightDp,
            1f,
        )
        assertEquals(
            PlayerButtonBlackAlpha.compositeOver(colorScheme.surfaceContainerHigh),
            speed.previewFill(),
        )
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.apply),
        ).assertIsNotEnabled()
        repeat(4) { action(R.string.redo).performClick() }
        previewNavigationBar.assertDoesNotExist()
        assertEquals(
            original,
            saved,
        )
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.apply)).performClick()
        assertEquals(
            PlayerLayoutOptions(
                controlBackground = PlayerControlBackground.MATERIAL_YOU,
                avoidControlsDisplayCutout = false,
                showSystemBarsWithControls = false,
            ),
            saved.options,
        )
    }

    @Test
    fun seekbarStyleCanBeSelectedUndoneAndSaved() {
        val original = PlayerLayoutControls()
        var saved = original
        composeRule.setContent {
            NextPlayerTheme {
                val player = rememberPreviewPlayer()
                val progress = rememberVisiblePlaybackProgress(
                    player,
                    visible = false,
                )
                PlayerControlsEditor(
                    layout = original.landscapeBottomControls,
                    progressState = progress,
                    chaptersState = rememberChaptersState(
                        player,
                        progress,
                    ),
                    showRemainingTime = false,
                    showRemainingTimeAtEnd = false,
                    onEdit = { saved = it.applyTo(original) },
                    onDismiss = {},
                )
            }
        }

        fun action(id: Int) =
            composeRule.onNodeWithContentDescription(composeRule.activity.getString(id))
        fun option(id: Int) = composeRule.onNodeWithText(composeRule.activity.getString(id))
        fun style(id: Int) = SemanticsMatcher.expectValue(
            SemanticsProperties.StateDescription,
            composeRule.activity.getString(id),
        )

        val seekbar = action(R.string.now_playing_seekbar_style)
        seekbar.assert(style(R.string.now_playing_seekbar_classic)).performTouchInput { click() }
        option(R.string.now_playing_seekbar_wavy).assertIsDisplayed()
        option(R.string.now_playing_seekbar_flat).assertIsDisplayed()
        option(R.string.now_playing_seekbar_classic).assertIsDisplayed()
        option(R.string.seekbar_style_thick).performClick()
        seekbar.assert(style(R.string.seekbar_style_thick))
        action(R.string.undo).performClick()
        seekbar.assert(style(R.string.now_playing_seekbar_classic))
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.apply),
        ).assertIsNotEnabled()
        action(R.string.redo).performClick()
        seekbar.assert(style(R.string.seekbar_style_thick))
        composeRule.runOnIdle {
            assertEquals(
                original,
                saved,
            )
        }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.apply)).performClick()
        composeRule.runOnIdle {
            assertEquals(
                original.copy(seekbarStyle = SeekbarStyle.THICK),
                saved,
            )
        }
    }

    @Test
    fun timeSlotsOfferTheOtherPlacementAndSaveOnlyOnApply() {
        val original = PlayerLayoutControls(seekbarLayout = SeekbarLayout.TIME_ON_SIDES)
        var preferences = original
        var showEditor by mutableStateOf(true)
        composeRule.setContent {
            NextPlayerTheme {
                if (showEditor) {
                    val player = rememberPreviewPlayer()
                    val progress = rememberVisiblePlaybackProgress(
                        player,
                        visible = false,
                    )
                    PlayerControlsEditor(
                        layout = preferences.landscapeBottomControls,
                        progressState = progress,
                        chaptersState = rememberChaptersState(
                            player,
                            progress,
                        ),
                        showRemainingTime = false,
                        showRemainingTimeAtEnd = false,
                        seekbarLayout = preferences.effectiveSeekbarLayout,
                        onEdit = {
                            preferences = it.applyTo(preferences)
                            showEditor = false
                        },
                        onDismiss = { showEditor = false },
                    )
                }
            }
        }

        fun action(id: Int) =
            composeRule.onNodeWithContentDescription(composeRule.activity.getString(id))
        fun option(id: Int) = composeRule.onNodeWithText(composeRule.activity.getString(id))
        val position = composeRule.onNodeWithText("00:30")
        val duration = composeRule.onNodeWithText("02:00")
        val combined = composeRule.onNodeWithText("00:30 / 02:00")
        fun seekbarSlot(index: Int, label: Int) = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(
                R.string.bottom_controls_slot,
                composeRule.activity.getString(R.string.bottom_controls_above_seekbar),
                index,
                composeRule.activity.getString(label),
            ),
        )

        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.apply),
        ).assertIsNotEnabled()
        seekbarSlot(
            1,
            R.string.bottom_controls_empty_slot,
        ).assertDoesNotExist()
        position.performClick()
        option(R.string.player_seekbar_time_above).assertIsDisplayed()
        option(R.string.player_seekbar_time_on_sides).assertDoesNotExist()
        option(R.string.player_seekbar_time_above).performClick()
        combined.assertIsDisplayed().performClick()
        option(R.string.player_seekbar_time_on_sides).assertIsDisplayed().performClick()
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.apply),
        ).assertIsNotEnabled()
        duration.performClick()
        option(R.string.player_seekbar_time_above).performClick()

        action(R.string.undo).performClick()
        duration.assertIsDisplayed()
        action(R.string.redo).performClick()
        combined.assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(
                original,
                preferences,
            )
        }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.apply)).performClick()
        composeRule.runOnIdle {
            assertEquals(
                original.copy(seekbarLayout = SeekbarLayout.TIME_ABOVE),
                preferences,
            )
            showEditor = true
        }
        combined.assertIsDisplayed()
        (1..4).forEach { index ->
            seekbarSlot(
                index,
                R.string.bottom_controls_empty_slot,
            )
                .assertIsDisplayed()
                .assertWidthIsEqualTo(36.dp)
                .assertHeightIsEqualTo(36.dp)
        }
        seekbarSlot(
            4,
            R.string.bottom_controls_empty_slot,
        ).performClick()
        option(R.string.chapters).assertDoesNotExist()
        option(R.string.playback_speed).performClick()
        seekbarSlot(
            4,
            R.string.playback_speed,
        ).assertIsDisplayed().assertWidthIsEqualTo(36.dp).assertHeightIsEqualTo(36.dp)
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.apply)).performClick()
        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    null,
                    null,
                    null,
                    BottomControlAction.SPEED,
                ),
                preferences.landscapeBottomControls.aboveSeekbar,
            )
            assertEquals(
                original.portraitBottomControls,
                preferences.portraitBottomControls,
            )
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-port")
    fun portraitEditorHidesOverflowSlotsAndSavesOnlyPortrait() {
        val original = PlayerLayoutControls()
        var preferences by mutableStateOf(original)
        var showEditor by mutableStateOf(true)
        composeRule.setContent {
            NextPlayerTheme {
                if (showEditor) {
                    val player = rememberPreviewPlayer()
                    val progress = rememberVisiblePlaybackProgress(
                        player,
                        visible = false,
                    )
                    PlayerControlsEditor(
                        orientation = BottomControlsOrientation.PORTRAIT,
                        layout = preferences.portraitBottomControls,
                        progressState = progress,
                        chaptersState = rememberChaptersState(
                            player,
                            progress,
                        ),
                        showRemainingTime = false,
                        showRemainingTimeAtEnd = false,
                        onEdit = {
                            preferences = it.applyTo(preferences)
                            showEditor = false
                        },
                        onDismiss = { showEditor = false },
                    )
                }
            }
        }

        fun slot(area: Int, index: Int, action: Int) = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(
                R.string.bottom_controls_slot,
                composeRule.activity.getString(area),
                index,
                composeRule.activity.getString(action),
            ),
        )
        val decoderSlot = slot(
            R.string.bottom_controls_title_actions,
            1,
            R.string.select_decoders,
        )
        slot(
            R.string.bottom_controls_shortcuts,
            1,
            R.string.chapters,
        ).assertDoesNotExist()
        val backgroundSlot = slot(
            R.string.bottom_controls_before_playback,
            2,
            R.string.background_play,
        )
        slot(
            R.string.bottom_controls_after_playback,
            1,
            R.string.video_zoom,
        ).assertDoesNotExist()
        slot(
            R.string.bottom_controls_title_actions,
            4,
            R.string.now_playing,
        ).assertDoesNotExist()
        val zoomShortcut = slot(
            R.string.bottom_controls_shortcuts,
            2,
            R.string.video_zoom,
        )
        zoomShortcut.assertIsDisplayed().assertIsEnabled()
        val playbackGroup = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.playback_controls_group),
        )
        playbackGroup.performClick()
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.move_playback_controls_center),
        ).performClick()
        zoomShortcut.assertDoesNotExist()
        slot(
            R.string.bottom_controls_after_playback,
            1,
            R.string.video_zoom,
        ).assertIsDisplayed()
        playbackGroup.performClick()
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.move_playback_controls_bottom),
        ).performClick()
        zoomShortcut.assertIsDisplayed().assertIsEnabled()

        val pipSlot = slot(
            R.string.bottom_controls_after_playback,
            2,
            R.string.player_pip,
        )
        val chapters = composeRule.onNodeWithText(composeRule.activity.getString(R.string.chapters))
        val emptyTitleSlot = slot(
            R.string.bottom_controls_title_actions,
            1,
            R.string.bottom_controls_empty_slot,
        )
        val none = composeRule.onNodeWithText(composeRule.activity.getString(R.string.none))
        val decoder = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.select_decoders),
        )
        val options = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.bottom_controls_choose_action),
        )
        zoomShortcut.performClick()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.video_zoom))
            .assertIsSelected()
        none.performClick()
        zoomShortcut.assertDoesNotExist()
        composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.undo))
            .performClick()
        zoomShortcut.assertIsDisplayed()

        backgroundSlot.assertDoesNotExist()
        decoderSlot.performClick()
        options.assertIsDisplayed()
        decoder.assertIsSelected()
        val noneBounds = none.fetchSemanticsNode().boundsInRoot
        val decoderBounds = decoder.fetchSemanticsNode().boundsInRoot
        assertTrue(noneBounds.left < decoderBounds.left)
        assertEquals(
            noneBounds.top,
            decoderBounds.top,
            1f,
        )
        none.performClick()
        options.assertDoesNotExist()
        emptyTitleSlot.assertIsDisplayed()
        backgroundSlot.assertDoesNotExist()

        emptyTitleSlot.performClick()
        none.assertIsSelected().performClick()
        options.assertDoesNotExist()
        emptyTitleSlot.assertIsDisplayed()
        emptyTitleSlot.performClick()
        chapters.performScrollTo().performClick()
        slot(
            R.string.bottom_controls_title_actions,
            1,
            R.string.chapters,
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.cancel),
        ).performClick()
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.discard_control_layout),
        ).performClick()
        composeRule.runOnIdle {
            assertEquals(
                original,
                preferences,
            )
            showEditor = true
        }

        decoderSlot.performClick()
        none.performClick()
        pipSlot.performClick()
        chapters.performScrollTo().performClick()
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.apply),
        ).performClick()
        composeRule.runOnIdle {
            assertEquals(
                BottomControlAction.CHAPTERS,
                preferences.portraitBottomControls.afterPlayback[1],
            )
            assertEquals(
                BottomControlAction.CHAPTERS,
                preferences.portraitBottomControls.shortcuts[0],
            )
            assertEquals(
                original.landscapeBottomControls,
                preferences.landscapeBottomControls,
            )
            showEditor = true
        }
        emptyTitleSlot.assertIsDisplayed()
        backgroundSlot.assertDoesNotExist()
    }

    @Test
    fun shortcutSlotsCanGrowAndSaveInLandscape() {
        val original = PlayerLayoutControls()
        var preferences by mutableStateOf(original)
        var showEditor by mutableStateOf(true)
        composeRule.setContent {
            NextPlayerTheme {
                if (showEditor) {
                    val player = rememberPreviewPlayer()
                    val progress = rememberVisiblePlaybackProgress(
                        player,
                        visible = false,
                    )
                    PlayerControlsEditor(
                        layout = preferences.landscapeBottomControls,
                        progressState = progress,
                        chaptersState = rememberChaptersState(
                            player,
                            progress,
                        ),
                        showRemainingTime = false,
                        showRemainingTimeAtEnd = false,
                        onEdit = {
                            preferences = it.applyTo(preferences)
                            showEditor = false
                        },
                        onDismiss = { showEditor = false },
                    )
                }
            }
        }
        fun label(id: Int) = composeRule.activity.getString(id)
        fun shortcut(index: Int, action: Int) = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(
                R.string.bottom_controls_slot,
                label(R.string.bottom_controls_shortcuts),
                index,
                label(action),
            ),
        )
        val add = composeRule.onNodeWithContentDescription(label(R.string.add_shortcut_slot))
        val empty = R.string.bottom_controls_empty_slot
        shortcut(
            5,
            empty,
        ).assertIsDisplayed()
        shortcut(
            6,
            empty,
        ).assertDoesNotExist()
        add.performClick()
        add.performClick()
        val undo = composeRule.onNodeWithContentDescription(label(R.string.undo))
        val redo = composeRule.onNodeWithContentDescription(label(R.string.redo))
        undo.performClick()
        shortcut(
            7,
            empty,
        ).assertDoesNotExist()
        redo.performClick()
        shortcut(
            7,
            empty,
        ).assertIsDisplayed()
        shortcut(
            7,
            empty,
        ).assertIsDisplayed().performClick()
        composeRule.onNodeWithText(label(R.string.now_playing)).performScrollTo().performClick()
        shortcut(
            7,
            R.string.now_playing,
        ).assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(
                original,
                preferences,
            )
        }
        redo.assertIsNotEnabled()
        repeat(8) { add.performClick() }
        shortcut(
            15,
            empty,
        ).assertIsDisplayed()
        shortcut(
            16,
            empty,
        ).assertDoesNotExist()
        add.assertDoesNotExist()
        composeRule.onNodeWithText(label(R.string.apply)).performClick()
        composeRule.runOnIdle {
            assertEquals(
                15,
                preferences.landscapeBottomControls.shortcutSlotCount,
            )
            assertEquals(
                original.portraitBottomControls,
                preferences.portraitBottomControls,
            )
            showEditor = true
        }
        shortcut(
            7,
            R.string.now_playing,
        ).assertIsDisplayed()
        shortcut(
            15,
            empty,
        ).assertIsDisplayed()
        add.assertDoesNotExist()
    }

    @Test
    fun centeredBottomSlotsGrowFromSixToFifteenAndSaveOnApply() {
        val template = PlayerLayoutControls()
        val original = template.copy(
            landscapeBottomControls = template.landscapeBottomControls.copy(
                playbackControlsPosition = PlaybackControlsPosition.CENTER,
            ),
        )
        var preferences = original
        composeRule.setContent {
            NextPlayerTheme {
                val player = rememberPreviewPlayer()
                val progress = rememberVisiblePlaybackProgress(
                    player,
                    visible = false,
                )
                PlayerControlsEditor(
                    layout = original.landscapeBottomControls,
                    progressState = progress,
                    chaptersState = rememberChaptersState(
                        player,
                        progress,
                    ),
                    showRemainingTime = false,
                    showRemainingTimeAtEnd = false,
                    onEdit = { preferences = it.applyTo(original) },
                    onDismiss = {},
                )
            }
        }
        fun label(id: Int) = composeRule.activity.getString(id)
        fun emptySlot(index: Int) = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(
                R.string.bottom_controls_slot,
                label(R.string.bottom_controls_bottom_center),
                index,
                label(R.string.bottom_controls_empty_slot),
            ),
        )
        val add = composeRule.onNodeWithContentDescription(label(R.string.add_bottom_control_slot))
        emptySlot(2).assertIsDisplayed()
        emptySlot(3).assertDoesNotExist()
        add.performClick()
        emptySlot(3).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(label(R.string.undo)).performClick()
        emptySlot(3).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(label(R.string.redo)).performClick()
        emptySlot(3).assertIsDisplayed()
        repeat(8) { add.performScrollTo().performClick() }
        add.assertDoesNotExist()
        emptySlot(11).assertIsDisplayed()
        assertEquals(
            original,
            preferences,
        )
        composeRule.onNodeWithText(label(R.string.apply)).performClick()
        assertEquals(
            15,
            preferences.landscapeBottomControls.centeredBottomSlotCount,
        )
        assertEquals(
            original.portraitBottomControls,
            preferences.portraitBottomControls,
        )
    }

    @Test
    fun longPressDragPreviewsAllPlaybackPositionsAndOnlyApplySaves() {
        val original = PlayerLayoutControls()
        var preferences = original
        composeRule.setContent {
            NextPlayerTheme {
                val player = rememberPreviewPlayer()
                val progress = rememberVisiblePlaybackProgress(
                    player,
                    visible = false,
                )
                PlayerControlsEditor(
                    layout = original.landscapeBottomControls,
                    progressState = progress,
                    chaptersState = rememberChaptersState(
                        player,
                        progress,
                    ),
                    showRemainingTime = false,
                    showRemainingTimeAtEnd = false,
                    onEdit = { preferences = it.applyTo(preferences) },
                    onDismiss = {},
                )
            }
        }

        fun label(id: Int) = composeRule.activity.getString(id)
        val group = composeRule.onNodeWithContentDescription(
            label(R.string.playback_controls_group),
        )
        val root = composeRule.onRoot()
        val originalCenter = group.fetchSemanticsNode().boundsInRoot.center
        val settings = composeRule.onNodeWithContentDescription(label(R.string.settings))
        val settingsBounds = settings.fetchSemanticsNode().boundsInRoot
        val positions = listOf(
            R.string.playback_drop_center,
            R.string.playback_drop_bottom_start,
            R.string.playback_drop_bottom,
            R.string.playback_drop_bottom_end,
        )
        fun startDrag() {
            val start = group.fetchSemanticsNode().boundsInRoot.center
            root.performTouchInput {
                down(start)
                advanceEventTime(650)
                moveTo(
                    start + Offset(
                        0f,
                        -2f,
                    ),
                )
            }
        }

        startDrag()
        settings.assertIsDisplayed().assertIsNotEnabled()
        for (position in positions) {
            composeRule.onNodeWithText(label(position)).assertIsDisplayed()
        }
        root.performTouchInput {
            moveTo(
                Offset(
                    center.x,
                    2f,
                ),
            )
            up()
        }
        assertEquals(
            originalCenter,
            group.fetchSemanticsNode().boundsInRoot.center,
        )

        for (position in positions) {
            startDrag()
            val target = composeRule.onNodeWithText(
                label(position),
            ).fetchSemanticsNode().boundsInRoot.center
            root.performTouchInput {
                moveTo(target)
                up()
            }
            composeRule.onNodeWithText(label(position)).assertDoesNotExist()
            settings.assertIsEnabled()
            assertEquals(
                settingsBounds,
                settings.fetchSemanticsNode().boundsInRoot,
            )
            val movedCenter = group.fetchSemanticsNode().boundsInRoot.center
            when (position) {
                R.string.playback_drop_center -> assertTrue(movedCenter.y < originalCenter.y)

                R.string.playback_drop_bottom_start -> assertTrue(movedCenter.x < originalCenter.x)

                R.string.playback_drop_bottom -> assertEquals(
                    originalCenter,
                    movedCenter,
                )

                R.string.playback_drop_bottom_end -> assertTrue(movedCenter.x > originalCenter.x)
            }
            composeRule.runOnIdle {
                assertEquals(
                    original,
                    preferences,
                )
            }
        }
        composeRule.onNodeWithText(label(R.string.apply)).performClick()
        composeRule.runOnIdle {
            assertEquals(
                PlaybackControlsPosition.END,
                preferences.landscapeBottomControls.playbackControlsPosition,
            )
            assertEquals(
                original.portraitBottomControls,
                preferences.portraitBottomControls,
            )
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-port")
    fun portraitEditorFitsPhoneShapedPreviewBetweenActions() {
        composeRule.setContent {
            NextPlayerTheme {
                val player = rememberPreviewPlayer()
                val progress = rememberVisiblePlaybackProgress(
                    player,
                    visible = false,
                )
                PlayerControlsEditor(
                    layout = PlayerLayoutControls().portraitBottomControls.copy(
                        playbackControlsPosition = PlaybackControlsPosition.CENTER,
                    ),
                    orientation = BottomControlsOrientation.PORTRAIT,
                    progressState = progress,
                    chaptersState = rememberChaptersState(
                        player,
                        progress,
                    ),
                    showRemainingTime = false,
                    showRemainingTimeAtEnd = false,
                    onEdit = {},
                    onDismiss = {},
                )
            }
        }
        val activity = composeRule.activity
        val cancel = composeRule.onNodeWithText(activity.getString(R.string.cancel))
        val apply = composeRule.onNodeWithText(activity.getString(R.string.apply))
        val settings = composeRule.onNodeWithContentDescription(
            activity.getString(R.string.settings),
        )
        val undo = composeRule.onNodeWithContentDescription(activity.getString(R.string.undo))
        val redo = composeRule.onNodeWithContentDescription(activity.getString(R.string.redo))
        val previewTitle = composeRule.onNodeWithText(activity.getString(R.string.media_name))
        val addBottomSlot = composeRule.onNodeWithContentDescription(
            activity.getString(R.string.add_bottom_control_slot),
        )
        val addShortcut = composeRule.onNodeWithContentDescription(
            activity.getString(R.string.add_shortcut_slot),
        )
        val root = composeRule.onRoot()
        val window = root.fetchSemanticsNode().boundsInRoot
        val preview = composeRule.onNodeWithTag("portrait-controls-preview")
            .fetchSemanticsNode().boundsInRoot
        assertEquals(
            preview.height * (window.width / window.height),
            preview.width,
            1f,
        )
        assertEquals(
            window.center.x,
            preview.center.x,
            1f,
        )
        assertTrue(cancel.fetchSemanticsNode().boundsInRoot.bottom < preview.top)
        assertTrue(settings.fetchSemanticsNode().boundsInRoot.top > preview.bottom)
        val previewTitleBounds = previewTitle.fetchSemanticsNode().boundsInRoot
        assertTrue(apply.fetchSemanticsNode().boundsInRoot.bottom < previewTitleBounds.top)
        val bottomControls = addBottomSlot.fetchSemanticsNode().boundsInRoot
        listOf(
            settings,
            undo,
            redo,
        ).forEach { action ->
            assertTrue(action.fetchSemanticsNode().boundsInRoot.top > bottomControls.bottom)
        }

        apply.assertIsNotEnabled()
        undo.assertIsNotEnabled()
        redo.assertIsNotEnabled()
        addShortcut.performClick()
        apply.assertIsEnabled()
        undo.performClick()
        apply.assertIsNotEnabled()
        redo.performClick()
        apply.assertIsEnabled()

        val group = composeRule.onNodeWithContentDescription(
            activity.getString(R.string.playback_controls_group),
        )
        val start = group.fetchSemanticsNode().boundsInRoot.center
        root.performTouchInput {
            down(start)
            advanceEventTime(650)
            moveTo(
                start + Offset(
                    0f,
                    2f,
                ),
            )
        }
        val bottomTarget = composeRule.onNodeWithText(
            activity.getString(R.string.playback_drop_bottom),
        ).fetchSemanticsNode().boundsInRoot.center
        root.performTouchInput {
            moveTo(bottomTarget)
            up()
        }
        assertTrue(group.fetchSemanticsNode().boundsInRoot.center.y > start.y)
    }

    @Test
    fun tappingControlsPreviewsChangesAndOnlyApplySavesThem() {
        val original = PlayerLayoutControls()
        var preferences by mutableStateOf(original)
        var showEditor by mutableStateOf(true)
        composeRule.setContent {
            NextPlayerTheme {
                if (showEditor) {
                    val player = rememberPreviewPlayer()
                    val progress = rememberVisiblePlaybackProgress(
                        player,
                        visible = false,
                    )
                    PlayerControlsEditor(
                        layout = preferences.landscapeBottomControls,
                        progressState = progress,
                        chaptersState = rememberChaptersState(
                            player,
                            progress,
                        ),
                        showRemainingTime = false,
                        showRemainingTimeAtEnd = false,
                        onEdit = {
                            preferences = it.applyTo(preferences)
                            showEditor = false
                        },
                        onDismiss = { showEditor = false },
                    )
                }
            }
        }

        val emptyUtilitySlot = secondBottomLeftSlot(R.string.bottom_controls_empty_slot)
        val utilitySlot = secondBottomLeftSlot(R.string.background_play)
        utilitySlot.assertIsDisplayed()
        assertEquals(
            40f,
            utilitySlot.getUnclippedBoundsInRoot().let { (it.right - it.left).value },
            1f,
        )
        val defaultSlot = titleSlot(R.string.now_playing)
        val assignedSlot = titleSlot(R.string.chapters)
        val chapters = composeRule.onNodeWithText(composeRule.activity.getString(R.string.chapters))
        val apply = composeRule.onNodeWithText(composeRule.activity.getString(R.string.apply))
        val discard = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.discard_control_layout),
        )
        val keepEditing = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.keep_editing_control_layout),
        )
        val settings = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.settings),
        )
        val cancel = composeRule.onNodeWithText(composeRule.activity.getString(R.string.cancel))
        val previewBack = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.navigate_up),
        )

        composeRule.onNodeWithText("HW").assertIsDisplayed()
        composeRule.onNodeWithText("1X").assertIsDisplayed()
        composeRule.onAllNodes(isDialog()).assertCountEquals(0)
        for (control in listOf(
            R.string.more,
            R.string.controls_lock,
        )) {
            composeRule.onNodeWithContentDescription(composeRule.activity.getString(control))
                .assertIsDisplayed()
                .assertIsNotEnabled()
        }
        previewBack.assertIsDisplayed().assertIsNotEnabled()
        val title = composeRule.onNodeWithText(composeRule.activity.getString(R.string.media_name))
        title.assertIsDisplayed()
        settings.assertIsEnabled()
        apply.assertIsNotEnabled()
        val preview = composeRule.onNodeWithTag("landscape-controls-preview")
            .fetchSemanticsNode().boundsInRoot
        val window = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        assertEquals(
            preview.height * (window.width / window.height),
            preview.width,
            2f,
        )
        assertTrue(preview.width > window.width * 0.65f)
        val historyActions = listOf(
            R.string.settings,
            R.string.undo,
            R.string.redo,
        ).map { action ->
            composeRule.onNodeWithContentDescription(
                composeRule.activity.getString(action),
            )
        }
        val actions = (
            listOf(
                cancel,
                apply,
            ) + historyActions
            ).map {
            it.fetchSemanticsNode().boundsInRoot
        }
        actions.forEach { bounds ->
            assertTrue(bounds.left > preview.right)
            assertEquals(
                actions.first().center.x,
                bounds.center.x,
                1f,
            )
        }
        actions.zipWithNext().forEach { (above, below) ->
            assertTrue(above.bottom <= below.top)
        }

        val group = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.playback_controls_group),
        )
        fun moveOption(label: Int) =
            composeRule.onNodeWithText(composeRule.activity.getString(label))
        val dockedGroup = group.getUnclippedBoundsInRoot()
        assertEquals(
            BottomPlayPauseSize.value,
            dockedGroup.heightDp,
            1f,
        )
        group.assertIsNotSelected().performClick().assertIsSelected()
        moveOption(R.string.move_playback_controls_bottom).assertDoesNotExist()
        moveOption(R.string.move_playback_controls_center).performClick()
        val centeredGroup = group.assertIsNotSelected().getUnclippedBoundsInRoot()
        assertTrue(centeredGroup.top < dockedGroup.top)
        val emptyCenterSlot = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(
                R.string.bottom_controls_slot,
                composeRule.activity.getString(R.string.bottom_controls_bottom_center),
                1,
                composeRule.activity.getString(R.string.bottom_controls_empty_slot),
            ),
        )
        emptyCenterSlot.assertIsDisplayed()

        apply.assertIsDisplayed()
        cancel.performClick()
        keepEditing.performClick()
        group.performClick()
        moveOption(R.string.move_playback_controls_center).assertDoesNotExist()
        moveOption(R.string.move_playback_controls_start).performClick()
        val bottomStart = group.getUnclippedBoundsInRoot()
        emptyCenterSlot.assertDoesNotExist()
        assertEquals(
            dockedGroup.top,
            bottomStart.top,
        )
        assertTrue(bottomStart.left < dockedGroup.left)
        group.performClick()
        moveOption(R.string.move_playback_controls_start).assertDoesNotExist()
        moveOption(R.string.move_playback_controls_end).performClick()
        val bottomEnd = group.getUnclippedBoundsInRoot()
        assertEquals(
            dockedGroup.top,
            bottomEnd.top,
        )
        assertTrue(bottomEnd.left > dockedGroup.left)
        group.performClick()
        moveOption(R.string.move_playback_controls_end).assertDoesNotExist()
        moveOption(R.string.move_playback_controls_bottom).performClick()
        assertEquals(
            dockedGroup,
            group.getUnclippedBoundsInRoot(),
        )
        apply.assertIsNotEnabled()

        val options = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.bottom_controls_choose_action),
        )
        val none = composeRule.onNodeWithText(composeRule.activity.getString(R.string.none))
        val queue = composeRule.onNodeWithText(composeRule.activity.getString(R.string.now_playing))
        defaultSlot.assertIsDisplayed().assertIsNotSelected()
        defaultSlot.performClick().assertIsSelected()
        options.assertIsDisplayed()
        queue.assertIsSelected().performScrollTo().performClick()
        options.assertDoesNotExist()
        apply.assertIsNotEnabled()
        defaultSlot.performClick()
        chapters.performScrollTo().performClick()
        assignedSlot.assertIsDisplayed().assertIsNotSelected()

        utilitySlot.performClick()
        chapters.performScrollTo().performClick()
        assignedSlot.assertIsDisplayed()
        val chaptersInUtilitySlot = secondBottomLeftSlot(R.string.chapters)
        chaptersInUtilitySlot.assertIsDisplayed()

        chaptersInUtilitySlot.performClick()
        none.performClick()
        assignedSlot.assertIsDisplayed()
        emptyUtilitySlot.assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(
                original,
                preferences,
            )
        }

        cancel.performClick()
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.discard_control_layout_title),
        ).assertIsDisplayed()
        keepEditing.performClick()
        assignedSlot.assertIsDisplayed()
        emptyUtilitySlot.assertIsDisplayed()
        cancel.performClick()
        discard.performClick()
        composeRule.runOnIdle {
            assertEquals(
                original,
                preferences,
            )
            assertTrue(!showEditor)
            showEditor = true
        }
        defaultSlot.assertIsDisplayed()

        defaultSlot.performClick()
        chapters.performScrollTo().performClick()
        cancel.performClick()
        discard.performClick()
        composeRule.runOnIdle {
            assertEquals(
                original,
                preferences,
            )
            assertEquals(
                false,
                showEditor,
            )
            showEditor = true
        }
        defaultSlot.assertIsDisplayed()

        defaultSlot.performClick()
        chapters.performScrollTo().performClick()
        utilitySlot.performClick()
        none.performClick()
        emptyUtilitySlot.assertIsDisplayed()
        group.performClick()
        moveOption(R.string.move_playback_controls_end).performClick()
        apply.performClick()
        composeRule.runOnIdle {
            assertEquals(
                BottomControlAction.CHAPTERS,
                preferences.landscapeBottomControls.title[3],
            )
            assertEquals(
                PlaybackControlsPosition.END,
                preferences.landscapeBottomControls.playbackControlsPosition,
            )
            assertEquals(
                original.portraitBottomControls,
                preferences.portraitBottomControls,
            )
            showEditor = true
        }
        assignedSlot.assertIsDisplayed()
        emptyUtilitySlot.assertIsDisplayed()
    }

    @Test
    fun previewInsetsReplaceTheHostDisplayCutout() {
        var previewInsets by mutableStateOf<WindowInsets?>(null)
        var topPadding = 0.dp
        composeRule.setContent {
            CompositionLocalProvider(
                LocalAvoidControlsDisplayCutout provides true,
                LocalPlayerControlsInsetsOverride provides previewInsets,
            ) {
                val top = playerControlsInsets.asPaddingValues().calculateTopPadding()
                SideEffect { topPadding = top }
            }
        }
        val insets = WindowInsetsCompat.Builder()
            .setDisplayCutout(
                DisplayCutoutCompat(
                    Rect(
                        0,
                        60,
                        0,
                        0,
                    ),
                    emptyList(),
                ),
            )
            .setInsets(
                WindowInsetsCompat.Type.displayCutout(),
                Insets.of(
                    0,
                    60,
                    0,
                    0,
                ),
            )
            .build()
        composeRule.runOnIdle {
            val rootView = composeRule.activity.findViewById<View>(android.R.id.content)
            ViewCompat.dispatchApplyWindowInsets(
                rootView,
                insets,
            )
        }
        composeRule.runOnIdle {
            assertTrue(topPadding > 0.dp)
            previewInsets = WindowInsets(
                0,
                0,
                0,
                0,
            )
        }
        composeRule.runOnIdle {
            assertEquals(
                0.dp,
                topPadding,
            )
            previewInsets = WindowInsets(top = 24.dp)
        }
        composeRule.runOnIdle {
            assertEquals(
                24.dp,
                topPadding,
            )
        }
    }

    @Test
    fun editorAppliesSystemBarAndCutoutInsetsIndependently() {
        var includeSystemBarInsets by mutableStateOf(true)
        var avoidControlsCutout by mutableStateOf(false)
        composeRule.setContent {
            NextPlayerTheme {
                val player = rememberPreviewPlayer()
                val progress = rememberVisiblePlaybackProgress(
                    player,
                    visible = false,
                )
                PlayerControlsEditor(
                    layout = PlayerLayoutControls().landscapeBottomControls,
                    options = PlayerLayoutOptions(
                        avoidControlsDisplayCutout = avoidControlsCutout,
                        showSystemBarsWithControls = includeSystemBarInsets,
                    ),
                    progressState = progress,
                    chaptersState = rememberChaptersState(
                        player,
                        progress,
                    ),
                    showRemainingTime = false,
                    showRemainingTimeAtEnd = false,
                    onEdit = {},
                    onDismiss = {},
                )
            }
        }

        val back = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.navigate_up),
        )
        val lock = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.controls_lock),
        )
        val frame = composeRule.onNodeWithTag("landscape-controls-preview")
        fun bounds(node: SemanticsNodeInteraction) = node.fetchSemanticsNode().boundsInRoot
        val originalFrame = bounds(frame)

        val statusBars = WindowInsetsCompat.Type.statusBars()
        val navigationBars = WindowInsetsCompat.Type.navigationBars()
        val statusInsets = Insets.of(
            0,
            with(composeRule.density) { 48.dp.roundToPx() },
            0,
            0,
        )
        val insets = WindowInsetsCompat.Builder()
            .setDisplayCutout(
                DisplayCutoutCompat(
                    Rect(
                        40,
                        0,
                        0,
                        0,
                    ),
                    emptyList(),
                ),
            )
            .setInsets(
                WindowInsetsCompat.Type.displayCutout(),
                Insets.of(
                    40,
                    0,
                    0,
                    0,
                ),
            )
            .setInsets(
                statusBars,
                statusInsets,
            )
            .setInsetsIgnoringVisibility(
                statusBars,
                statusInsets,
            )
            .setInsets(
                navigationBars,
                Insets.of(
                    0,
                    0,
                    24,
                    with(composeRule.density) { 56.dp.roundToPx() },
                ),
            )
            .setVisible(
                statusBars or navigationBars,
                true,
            )
            .build()
        val rootView = composeRule.activity.findViewById<View>(android.R.id.content)
        composeRule.runOnIdle {
            ViewCompat.dispatchApplyWindowInsets(
                rootView,
                insets,
            )
        }

        val insetFrame = bounds(frame)
        assertTrue(insetFrame.top > originalFrame.top)
        assertTrue(insetFrame.bottom < originalFrame.bottom)
        val previewStatus = composeRule.onNodeWithTag("preview-status-bar")
        val previewNavigation = composeRule.onNodeWithTag("preview-navigation-bar")
        previewStatus.assertIsDisplayed()
        previewNavigation.assertIsDisplayed()
        val backWithBars = bounds(back)
        val lockWithBars = bounds(lock)

        composeRule.runOnIdle { includeSystemBarInsets = false }

        previewStatus.assertDoesNotExist()
        previewNavigation.assertDoesNotExist()
        assertEquals(
            insetFrame,
            bounds(frame),
        )
        val backWithoutBars = bounds(back)
        val lockWithoutBars = bounds(lock)
        assertTrue(backWithoutBars.top < backWithBars.top)
        assertTrue(lockWithoutBars.bottom > lockWithBars.bottom)

        composeRule.runOnIdle { avoidControlsCutout = true }
        assertEquals(
            insetFrame,
            bounds(frame),
        )
        val scale = insetFrame.width / composeRule.onRoot().fetchSemanticsNode().boundsInRoot.width
        assertEquals(
            40f * scale,
            bounds(back).left - backWithoutBars.left,
            1.5f,
        )
        assertEquals(
            40f * scale,
            bounds(lock).left - lockWithoutBars.left,
            1.5f,
        )

        composeRule.runOnIdle { includeSystemBarInsets = true }
        val group = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.playback_controls_group),
        )
        group.performClick()
        composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.move_playback_controls_center),
        ).performClick()
        val statusBounds = previewStatus.fetchSemanticsNode().boundsInRoot
        val navigationBounds = previewNavigation.fetchSemanticsNode().boundsInRoot
        val expected = Offset(
            statusBounds.center.x,
            (statusBounds.top + navigationBounds.bottom) / 2,
        )
        val actual = group.fetchSemanticsNode().boundsInRoot.center
        assertEquals(
            expected.x,
            actual.x,
            1f,
        )
        assertEquals(
            expected.y,
            actual.y,
            1f,
        )
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun editorMatchesPlaybackSeekbarPillsAndTransportSpacing() {
        var editing by mutableStateOf(false)
        composeRule.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(
                    LocalPlayerControlBackground provides
                        PlayerControlBackground.MATERIAL_YOU,
                ) {
                    val player = rememberPreviewPlayer()
                    val progress = rememberVisiblePlaybackProgress(
                        player,
                        visible = true,
                    )
                    val chapters = rememberChaptersState(
                        player,
                        progress,
                    )
                    if (editing) {
                        PlayerControlsEditor(
                            layout = PlayerLayoutControls().landscapeBottomControls,
                            progressState = progress,
                            chaptersState = chapters,
                            showRemainingTime = true,
                            showRemainingTimeAtEnd = false,
                            options = PlayerLayoutOptions(
                                controlBackground = PlayerControlBackground.MATERIAL_YOU,
                                showSystemBarsWithControls = false,
                            ),
                            onEdit = {},
                            onDismiss = {},
                        )
                    } else {
                        Box(
                            Modifier.fillMaxSize(),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            ControlsBottomView(
                                modifier = Modifier.fillMaxWidth(),
                                progressState = progress,
                                chaptersState = chapters,
                                showRemainingTime = true,
                                showRemainingTimeAtEnd = false,
                                onToggleTimeDisplay = {},
                                onChaptersClick = {},
                                onSeek = {},
                                onSeekEnd = {},
                                seekbarLayout = SeekbarLayout.TIME_ON_SIDES,
                                bottomTransport = {
                                    ControlsMiddleView(
                                        player = player,
                                        buttonSpacing = BottomTransportSpacing,
                                        playPauseSize = BottomPlayPauseSize,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
        val position = composeRule.onNodeWithText("-01:30")
        val duration = composeRule.onNodeWithText("02:00")
        val seekbar = composeRule.onNode(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo),
            useUnmergedTree = true,
        )
        val playPause = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.play_pause),
        )
        val timeline = listOf(
            position,
            seekbar,
            duration,
        )
        val window = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val playPauseCenter = playPause.fetchSemanticsNode().boundsInRoot.center

        composeRule.runOnIdle { editing = true }

        val frame = composeRule.onNodeWithTag("landscape-controls-preview")
            .fetchSemanticsNode().boundsInRoot
        val scale = frame.width / window.width
        val previewTimeline = timeline.map { it.fetchSemanticsNode().boundsInRoot }
        assertTrue(previewTimeline.first().left > frame.left)
        assertTrue(previewTimeline.last().right < frame.right)
        previewTimeline.zipWithNext().forEach { (left, right) ->
            assertTrue(
                "Preview timeline bounds are $previewTimeline",
                left.right <= right.left,
            )
        }
        previewTimeline.forEach { bounds ->
            assertEquals(
                previewTimeline.first().center.y,
                bounds.center.y,
                1f,
            )
        }
        val editorGroup = composeRule.onNodeWithContentDescription(
            composeRule.activity.getString(R.string.playback_controls_group),
        )
        val groupBounds = editorGroup.fetchSemanticsNode().boundsInRoot
        assertTrue(previewTimeline.maxOf { it.bottom } < groupBounds.top)
        val groupCenter = groupBounds.center
        assertEquals(
            (window.bottom - playPauseCenter.y) * scale,
            frame.bottom - groupCenter.y,
            2f,
        )
        assertEquals(
            frame.center.x,
            groupCenter.x,
            1f,
        )
        playPause.assertDoesNotExist()
        position.assertIsEnabled()
        duration.assertIsEnabled()
        seekbar.assertIsNotEnabled()
    }

    private fun secondBottomLeftSlot(actionLabel: Int) = composeRule.onNodeWithContentDescription(
        composeRule.activity.getString(
            R.string.bottom_controls_slot,
            composeRule.activity.getString(R.string.bottom_controls_before_playback),
            2,
            composeRule.activity.getString(actionLabel),
        ),
    )

    private fun titleSlot(actionLabel: Int) = composeRule.onNodeWithContentDescription(
        composeRule.activity.getString(
            R.string.bottom_controls_slot,
            composeRule.activity.getString(R.string.bottom_controls_title_actions),
            4,
            composeRule.activity.getString(actionLabel),
        ),
    )
}

private val DpRect.heightDp get() = (bottom - top).value
