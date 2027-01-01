package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.model.PlayerControlBackground
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.LocalPlayerControlBackground
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlayerButtonTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun buttonUsesTheCurrentEditCallbackAfterOrientationChanges() {
        var isLandscape by mutableStateOf(false)
        val clicks = mutableListOf<Boolean>()
        composeRule.setContent {
            val buttonOrientation = isLandscape
            PlayerButton(
                modifier = Modifier.size(40.dp).testTag("edit controls"),
                onClick = { clicks.add(buttonOrientation) },
            ) {}
        }

        val edit = composeRule.onNodeWithTag("edit controls")
        edit.performTouchInput { click() }
        composeRule.runOnIdle { isLandscape = true }
        edit.performTouchInput { click() }
        edit.performClick()
        composeRule.runOnIdle {
            assertEquals(
                listOf(
                    false,
                    true,
                    true,
                ),
                clicks,
            )
        }
    }

    @Test
    fun classicButtonsHighlightActiveStateInBothBackgroundStyles() {
        var active by mutableStateOf(false)
        var background by mutableStateOf(PlayerControlBackground.TRANSLUCENT_BLACK)
        var iconColor = Color.Unspecified
        composeRule.setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color.Cyan,
                    primaryFixed = Color.Magenta,
                ),
            ) {
                CompositionLocalProvider(LocalPlayerControlBackground provides background) {
                    Row(Modifier.background(Color.White)) {
                        PlayerButton(
                            modifier = Modifier.size(40.dp).testTag("bottom button"),
                            active = active,
                            onClick = {},
                        ) {
                            val color = LocalContentColor.current
                            SideEffect { iconColor = color }
                        }
                    }
                }
            }
        }

        assertEquals(
            Color(0xFFB2B2B2),
            buttonFill("bottom button"),
        )
        composeRule.runOnIdle { active = true }
        assertEquals(
            Color(0xFF66FFFF),
            buttonFill("bottom button"),
        )
        composeRule.runOnIdle { background = PlayerControlBackground.TRANSPARENT }
        assertEquals(
            Color.White,
            buttonFill("bottom button"),
        )
        assertEquals(
            Color.Magenta,
            iconColor,
        )
    }

    @Test
    fun classicTitleButtonsStayTransparent() {
        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalPlayerControlBackground provides PlayerControlBackground.TRANSLUCENT_BLACK,
                    LocalPlayerButtonGroup provides PlayerButtonGroup.TITLE,
                ) {
                    Row(Modifier.background(Color.White)) {
                        PlayerButton(
                            modifier = Modifier.size(40.dp).testTag("title action"),
                            onClick = {},
                        ) {}
                    }
                }
            }
        }

        assertEquals(
            Color.White,
            buttonFill("title action"),
        )
    }

    @Test
    fun playbackIconsKeepOffGlyphsAndDistinguishRepeatOne() {
        var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF)
        var shuffleOn by mutableStateOf(false)
        composeRule.setContent {
            MaterialTheme {
                Row {
                    RepeatPlaybackIcon(repeatMode = repeatMode)
                    ShufflePlaybackIcon(shuffleOn = shuffleOn)
                }
            }
        }

        val repeatOff = iconPixels(R.string.loop_mode_off)
        val shuffleOff = iconPixels(R.string.shuffle_off)
        composeRule.runOnIdle {
            repeatMode = Player.REPEAT_MODE_ALL
            shuffleOn = true
        }
        assertArrayEquals(
            repeatOff,
            iconPixels(R.string.loop_mode_all),
        )
        assertArrayEquals(
            shuffleOff,
            iconPixels(R.string.shuffle_on),
        )

        composeRule.runOnIdle { repeatMode = Player.REPEAT_MODE_ONE }
        assertFalse(repeatOff.contentEquals(iconPixels(R.string.loop_mode_one)))
    }

    @Test
    fun materialYouPaletteSeparatesNavigationAndUtilityButtons() {
        var materialYou by mutableStateOf(true)
        composeRule.setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    surfaceContainerHighest = Color.Magenta,
                    secondaryContainer = Color.Green,
                ),
            ) {
                CompositionLocalProvider(
                    LocalPlayerControlBackground provides
                        PlayerControlBackground.fromLegacy(materialYou),
                ) {
                    Row(Modifier.background(Color.White)) {
                        PlayerButton(
                            modifier = Modifier.size(48.dp).testTag("navigation"),
                            materialYouColors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            onClick = {},
                        ) {}
                        PlayerButton(
                            modifier = Modifier.size(48.dp).testTag("utility"),
                            onClick = {},
                        ) {}
                    }
                }
            }
        }

        assertEquals(
            Color.Magenta,
            buttonFill("navigation"),
        )
        assertEquals(
            Color.Green,
            buttonFill("utility"),
        )
        composeRule.runOnIdle { materialYou = false }
        assertEquals(
            Color(0xFFB2B2B2),
            buttonFill("navigation"),
        )
    }

    @Test
    fun materialYouGroupsUseDistinctPalettesAndEmphasizeActiveButtons() {
        var active by mutableStateOf(false)
        val scheme = darkColorScheme(
            surfaceContainerHigh = Color.DarkGray,
            inverseSurface = Color.LightGray,
            tertiaryContainer = Color.Cyan,
            tertiary = Color.Blue,
            primaryContainer = Color.Magenta,
            primary = Color.Red,
            secondaryContainer = Color.Yellow,
            secondary = Color.Green,
        )
        composeRule.setContent {
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(
                    LocalPlayerControlBackground provides
                        PlayerControlBackground.MATERIAL_YOU,
                ) {
                    Row {
                        PlayerButtonGroup.entries.forEach { group ->
                            CompositionLocalProvider(LocalPlayerButtonGroup provides group) {
                                PlayerButton(
                                    modifier = Modifier.size(48.dp).testTag(group.name),
                                    active = active,
                                    onClick = {},
                                ) {}
                            }
                        }
                    }
                }
            }
        }

        assertEquals(
            scheme.surfaceContainerHigh,
            buttonFill(PlayerButtonGroup.TITLE.name),
        )
        assertEquals(
            scheme.tertiaryContainer,
            buttonFill(PlayerButtonGroup.SHORTCUTS.name),
        )
        assertEquals(
            scheme.primaryContainer,
            buttonFill(PlayerButtonGroup.TIMELINE.name),
        )
        assertEquals(
            scheme.secondaryContainer,
            buttonFill(PlayerButtonGroup.UTILITIES.name),
        )

        composeRule.runOnIdle { active = true }
        assertEquals(
            scheme.inverseSurface,
            buttonFill(PlayerButtonGroup.TITLE.name),
        )
        assertEquals(
            scheme.tertiary,
            buttonFill(PlayerButtonGroup.SHORTCUTS.name),
        )
        assertEquals(
            scheme.primary,
            buttonFill(PlayerButtonGroup.TIMELINE.name),
        )
        assertEquals(
            scheme.secondary,
            buttonFill(PlayerButtonGroup.UTILITIES.name),
        )
    }

    @Test
    fun pillKeepsItsCornersWhilePressed() {
        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(
                    LocalPlayerControlBackground provides
                        PlayerControlBackground.MATERIAL_YOU,
                ) {
                    PlayerButton(
                        modifier = Modifier.size(
                            80.dp,
                            40.dp,
                        ).testTag("pill"),
                        keepPillShape = true,
                        onClick = {},
                    ) {}
                }
            }
        }

        val pill = composeRule.onNodeWithTag("pill")
        pill.performTouchInput { down(center) }
        val pressed = pill.captureToImage().toPixelMap()
        val x = (pressed.width * 0.055f).toInt()
        val y = (pressed.height * 0.075f).toInt()
        assertEquals(
            pressed[0, 0],
            pressed[x, y],
        )
        pill.performTouchInput { up() }
    }

    @Test
    fun expressiveControlsMorphOnPressAndHighlightActiveButtons() {
        var materialYou by mutableStateOf(true)
        var active by mutableStateOf(true)
        var clicks = 0
        composeRule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color.Cyan)) {
                CompositionLocalProvider(
                    LocalPlayerControlBackground provides
                        PlayerControlBackground.fromLegacy(materialYou),
                ) {
                    Row(Modifier.background(Color.White)) {
                        PlayerButton(
                            modifier = Modifier.size(64.dp).testTag("button"),
                            active = active,
                            onClick = { clicks++ },
                        ) {}
                    }
                }
            }
        }

        val button = composeRule.onNodeWithTag("button")
        val selected = button.captureToImage().toPixelMap()
        assertEquals(
            Color.Cyan,
            selected[selected.width / 2, selected.height / 2],
        )

        composeRule.runOnIdle { materialYou = false }
        val standard = button.captureToImage().toPixelMap()
        assertEquals(
            Color(0xFF66FFFF),
            standard[standard.width / 2, standard.height / 2],
        )
        assertEquals(
            standard[0, 0],
            cornerSample(standard),
        )

        composeRule.runOnIdle {
            materialYou = true
            active = false
        }
        val round = button.captureToImage().toPixelMap()
        assertEquals(
            round[0, 0],
            cornerSample(round),
        )
        button.performTouchInput { down(center) }
        val pressed = button.captureToImage().toPixelMap()
        assertNotEquals(
            pressed[0, 0],
            cornerSample(pressed),
        )
        button.performTouchInput { up() }
        composeRule.runOnIdle {
            assertEquals(
                1,
                clicks,
            )
        }
    }

    private fun cornerSample(pixels: PixelMap): Color {
        val x = (pixels.width * 0.14f).toInt()
        val y = (pixels.height * 0.12f).toInt()
        return pixels[x, y]
    }

    private fun buttonFill(tag: String): Color {
        val pixels = composeRule.onNodeWithTag(tag).captureToImage().toPixelMap()
        return pixels[pixels.width / 2, pixels.height / 2]
    }

    private fun iconPixels(labelRes: Int): IntArray = composeRule.onNodeWithContentDescription(
        composeRule.activity.getString(labelRes),
    ).captureToImage().toPixelMap().buffer
}
