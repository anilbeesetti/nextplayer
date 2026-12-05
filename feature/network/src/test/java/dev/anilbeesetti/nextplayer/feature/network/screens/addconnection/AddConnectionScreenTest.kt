package dev.anilbeesetti.nextplayer.feature.network.screens.addconnection

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.anilbeesetti.nextplayer.core.model.NetworkConnection
import dev.anilbeesetti.nextplayer.core.model.NetworkProtocol
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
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
        composeRule.onNodeWithText(text = "SSH key").performScrollTo().assertIsNotEnabled()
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
