package dev.anilbeesetti.nextplayer

import android.content.pm.PackageManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.data.repository.NetworkConnectionRepository
import dev.anilbeesetti.nextplayer.core.model.NetworkConnection
import dev.anilbeesetti.nextplayer.core.model.NetworkProtocol
import dev.anilbeesetti.nextplayer.core.ui.R
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class NetworkFabFocusTest {
    @get:Rule(order = 0)
    val permissionRule = TestRule { base, description ->
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        if (context.checkSelfPermission(storagePermission) == PackageManager.PERMISSION_GRANTED) {
            base
        } else {
            GrantPermissionRule.grant(storagePermission).apply(
                base,
                description,
            )
        }
    }

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun openNetwork() {
        composeRule.onAllNodes(
            SemanticsMatcher.expectValue(
                SemanticsProperties.Role,
                Role.Tab,
            ),
        )[2]
            .performClick()
    }

    @Test
    fun newOpensAddConnection() {
        composeRule.onNodeWithText(text = text(R.string.new_connection_action)).performClick()
        composeRule.onNodeWithText(text = text(R.string.add_connection)).assertExists()
    }

    @Test
    fun networkRowsShowConnectionNameAndProtocol() {
        val repository = GlobalContext.get().get<NetworkConnectionRepository>()
        val protocolLabels = mapOf(
            NetworkProtocol.SMB to "SMB",
            NetworkProtocol.FTP to "FTP",
            NetworkProtocol.SFTP to "SFTP",
            NetworkProtocol.WEBDAV to "WebDAV",
        )
        val connectionIds = mutableListOf<Long>()
        try {
            runBlocking {
                protocolLabels.forEach { (protocol, label) ->
                    connectionIds += repository.upsert(
                        NetworkConnection(
                            name = "Test $label connection",
                            protocol = protocol,
                            host = "example.invalid",
                        ),
                    )
                }
            }
            protocolLabels.values.forEach { label ->
                composeRule.waitUntil(timeoutMillis = 5_000) {
                    composeRule.onAllNodesWithText(text = "$label · example.invalid")
                        .fetchSemanticsNodes().isNotEmpty()
                }
                composeRule.onNodeWithText(text = "Test $label connection").assertExists()
            }
        } finally {
            runBlocking { connectionIds.forEach { repository.delete(it) } }
        }
    }

    @Test
    fun streamDialogRequiresNonBlankUrl() {
        composeRule.onNodeWithText(text = text(R.string.stream_action)).performClick()
        val openStream = composeRule.onNodeWithText(text = text(R.string.open_network_stream))
        openStream.assertIsNotEnabled()

        val url = composeRule.onNode(matcher = hasSetTextAction())
        url.assertIsFocused()
        if (composeRule.activity.isTelevision) {
            composeRule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        }
        url.performTextReplacement(text = "https://example.invalid/video.mp4")
        openStream.assertIsEnabled()
        url.performTextReplacement(text = " ")
        openStream.assertIsNotEnabled()
        composeRule.onNodeWithText(text = text(R.string.cancel)).performClick()
        openStream.assertDoesNotExist()
    }

    @Test
    fun upFromFabFocusesStreamActionAfterReturningFromAddConnection() {
        assumeTrue(composeRule.activity.isTelevision)
        val fab = composeRule.onNodeWithTag(testTag = "top_level_fab")
        fab.performClick()
        composeRule.onNodeWithText(text = text(R.string.add_connection)).assertExists()
        pressBack()
        fab.requestFocus()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithText(text = text(R.string.stream_action)).assertIsFocused()
    }

    private fun text(id: Int) = composeRule.activity.getString(id)
}
