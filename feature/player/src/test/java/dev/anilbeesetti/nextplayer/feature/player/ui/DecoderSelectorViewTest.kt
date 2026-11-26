package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DecoderSelectorViewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun hdrSwitchStaysVisibleAndDisablesInputDuringReconfiguration() {
        val enabled = mutableStateOf(true)
        val switching = mutableStateOf(false)
        composeRule.setContent {
            NextPlayerTheme {
                Box {
                    DecoderSelectorView(
                        show = true,
                        videoMode = null,
                        audioMode = null,
                        onVideoModeSelected = {},
                        onAudioModeSelected = {},
                        hdrEnabled = enabled.value,
                        hdrSwitchInProgress = switching.value,
                        onHdrEnabledChange = {},
                    )
                }
            }
        }
        val toggle = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.hdr_playback),
        )

        toggle.assertIsDisplayed().assertIsEnabled().assertIsOn()
        composeRule.runOnIdle {
            enabled.value = false
            switching.value = true
        }
        toggle.assertIsDisplayed().assertIsNotEnabled().assertIsOff()
        composeRule.runOnIdle { switching.value = false }
        toggle.assertIsDisplayed().assertIsEnabled().assertIsOff()
    }
}
