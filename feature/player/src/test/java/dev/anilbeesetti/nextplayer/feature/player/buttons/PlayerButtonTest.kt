package dev.anilbeesetti.nextplayer.feature.player.buttons

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.feature.player.LocalUseMaterialYouControls
import org.junit.Assert.assertEquals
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
    fun materialYouPaletteSeparatesNavigationAndUtilityButtons() {
        var materialYou by mutableStateOf(true)
        composeRule.setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    surfaceContainerHighest = Color.Magenta,
                    secondaryContainer = Color.Green,
                ),
            ) {
                CompositionLocalProvider(LocalUseMaterialYouControls provides materialYou) {
                    Row {
                        PlayerButton(
                            modifier = Modifier.size(48.dp).testTag("navigation"),
                            containerColor = Color.DarkGray,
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
            Color.DarkGray,
            buttonFill("navigation"),
        )
    }

    @Test
    fun pillKeepsItsCornersWhilePressed() {
        composeRule.setContent {
            MaterialTheme {
                CompositionLocalProvider(LocalUseMaterialYouControls provides true) {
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
                CompositionLocalProvider(LocalUseMaterialYouControls provides materialYou) {
                    PlayerButton(
                        modifier = Modifier.size(64.dp).testTag("button"),
                        active = active,
                        onClick = { clicks++ },
                        containerColor = Color.DarkGray,
                    ) {}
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
            Color.DarkGray,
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
}
