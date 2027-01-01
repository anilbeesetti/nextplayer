package dev.anilbeesetti.nextplayer.feature.network.screens.addconnection

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.NetworkConnection
import dev.anilbeesetti.nextplayer.core.model.NetworkProtocol
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AddConnectionScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    @Config(qualifiers = "w640dp-h360dp-land")
    fun `new connection opens and the save button is reachable in landscape`() {
        composeRule.setContent {
            NextPlayerTheme {
                AddConnectionScreenContent(
                    state = AddConnectionUiState(),
                    onAction = {},
                )
            }
        }
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.add_connection))
            .assertIsDisplayed()
        composeRule.onNodeWithText(composeRule.activity.getString(R.string.test_and_save))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land")
    fun `form scrolls the save button above the mini player`() {
        val playbackInset = 112.dp
        composeRule.setContent {
            NextPlayerTheme {
                CompositionLocalProvider(LocalNavigationBottomPadding provides playbackInset) {
                    AddConnectionScreenContent(
                        state = AddConnectionUiState(),
                        onAction = {},
                    )
                }
            }
        }

        val form = composeRule.onNode(hasScrollAction())
        form.performSemanticsAction(SemanticsActions.ScrollBy) { scroll ->
            scroll(
                0f,
                10_000f,
            )
        }
        val save = composeRule.onNodeWithText(
            composeRule.activity.getString(R.string.test_and_save),
        )
            .assertIsDisplayed()
        val gap = form.fetchSemanticsNode().boundsInRoot.bottom -
            save.fetchSemanticsNode().boundsInRoot.bottom
        val insetPixels = with(composeRule.density) { playbackInset.roundToPx() }
        assertTrue(
            "Expected at least ${insetPixels}px below Save, got ${gap}px",
            gap >= insetPixels,
        )
    }

    @Test
    fun `SFTP selects the shared protocol option and supports SSH key authentication`() {
        showSftpConnection()
        val ftpOption = composeRule.onNodeWithText(text = "FTP/SFTP")
        ftpOption.assertIsSelected()
        composeRule.onNodeWithText(text = "SSH key")
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        composeRule.onNodeWithText(text = "Choose private key").assertExists()

        ftpOption.performScrollTo().performClick().assertIsSelected()
        composeRule.onNodeWithText(text = "SSH key").assertDoesNotExist()
    }

    @Test
    fun `protocol and authentication buttons are disabled while testing the connection`() {
        showSftpConnection(saveState = SaveState.Testing)
        composeRule.onNodeWithText(text = "FTP/SFTP").assertIsNotEnabled().assertIsSelected()
        composeRule.onNodeWithText(text = "Use SFTP").assertIsNotEnabled()
        composeRule.onNodeWithText(text = "SSH key").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun `touching the label side of each switch row toggles it`() {
        showSftpConnection()
        val labelSideOffset = Offset(
            x = 8f,
            y = 0f,
        )
        val sftp = composeRule.onNodeWithText(text = "Use SFTP").assertIsOn()
        sftp.performTouchInput { click(centerLeft + labelSideOffset) }.assertIsOff()
        sftp.performTouchInput { click(centerLeft + labelSideOffset) }.assertIsOn()

        composeRule.onNodeWithText(text = "WEBDAV").performClick()
        val https = composeRule.onNodeWithText(text = "Use HTTPS").performScrollTo().assertIsOff()
        https.performTouchInput { click(centerLeft + labelSideOffset) }.assertIsOn()
        https.performTouchInput { click(centerLeft + labelSideOffset) }.assertIsOff()
    }

    private fun showSftpConnection(saveState: SaveState = SaveState.Idle) {
        composeRule.setContent {
            NextPlayerTheme {
                AddConnectionScreenContent(
                    state = AddConnectionUiState(
                        isEdit = true,
                        existingConnection = NetworkConnection.sample.copy(
                            protocol = NetworkProtocol.SFTP,
                        ),
                        saveState = saveState,
                    ),
                    onAction = {},
                )
            }
        }
    }
}
