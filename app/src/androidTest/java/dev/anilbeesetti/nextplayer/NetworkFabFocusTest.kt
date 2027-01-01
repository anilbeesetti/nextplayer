package dev.anilbeesetti.nextplayer

import android.Manifest
import android.os.Build
import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.requestFocus
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.ui.R
import java.util.concurrent.TimeUnit
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NetworkFabFocusTest {
    @get:Rule(order = 0)
    val permissionRule: GrantPermissionRule = if (Build.VERSION.SDK_INT >= 37) {
        GrantPermissionRule.grant(
            storagePermission,
            Manifest.permission.ACCESS_LOCAL_NETWORK,
        )
    } else {
        GrantPermissionRule.grant(storagePermission)
    }

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun openNetwork() {
        assumeTrue(composeRule.activity.isTelevision)
        composeRule.onAllNodes(
            SemanticsMatcher.expectValue(
                SemanticsProperties.Role,
                Role.Tab,
            ),
        )[2]
            .performClick()
        composeRule.onNodeWithText(text = text(R.string.example_url)).assertIsFocused()
    }

    @Test
    fun upFromFabTargetsUrlWhenStreamButtonIsDisabled() {
        composeRule.onNodeWithText(text = text(R.string.open_network_stream)).assertIsNotEnabled()
        upFromFab()
        composeRule.onNodeWithText(text = text(R.string.example_url)).assertIsFocused()
    }

    @Test
    fun upFromFabTargetsEnabledStreamButtonEvenWhenUrlWasLastFocused() {
        editUrl(value = "https://example.invalid/video.mp4")
        composeRule.onNodeWithText(text = text(R.string.open_network_stream)).assertIsEnabled()
        upFromFab()
        composeRule.onNodeWithText(text = text(R.string.open_network_stream)).assertIsFocused()
    }

    @Test
    fun clearingUrlRetargetsFabUpToTheTextField() {
        editUrl(value = "https://example.invalid/video.mp4")
        upFromFab()
        composeRule.onNodeWithText(text = text(R.string.open_network_stream)).assertIsFocused()
        composeRule.onNodeWithText(text = "https://example.invalid/video.mp4").requestFocus()
        editUrl(value = " ")
        composeRule.onNodeWithText(text = text(R.string.open_network_stream)).assertIsNotEnabled()
        upFromFab()
        composeRule.onNodeWithText(text = " ").assertIsFocused()
    }

    @Test
    fun returningFromAddConnectionRestoresFabUpTarget() {
        editUrl(value = "https://example.invalid/video.mp4")
        composeRule.onNodeWithTag(testTag = "top_level_fab").performClick()
        composeRule.onNodeWithText(text = text(R.string.add_connection)).assertExists()
        pressBack()
        upFromFab()
        composeRule.onNodeWithText(text = text(R.string.open_network_stream)).assertIsFocused()
    }

    @Test
    fun remoteCanSelectAProtocolAndNavigateTheConnectionForm() {
        openFormWithRemote()
        pressRemote(KeyEvent.KEYCODE_DPAD_RIGHT)
        composeRule.onNodeWithText(text = text(R.string.ftp_sftp)).assertIsFocused()
        pressRemote(KeyEvent.KEYCODE_DPAD_CENTER)
        composeRule.onNodeWithText(text = text(R.string.use_sftp)).assertIsDisplayed()

        pressRemote(KeyEvent.KEYCODE_DPAD_RIGHT)
        composeRule.onNodeWithText(text = "WEBDAV").assertIsFocused()
        pressRemote(KeyEvent.KEYCODE_DPAD_CENTER)
        pressRemote(KeyEvent.KEYCODE_DPAD_DOWN)
        composeRule.onNodeWithText(text = text(R.string.connection_name)).assertIsFocused()
        pressRemote(KeyEvent.KEYCODE_DPAD_DOWN)
        composeRule.onNodeWithText(text = text(R.string.host)).assertIsFocused()

        pressRemote(KeyEvent.KEYCODE_DPAD_UP)
        pressRemote(KeyEvent.KEYCODE_DPAD_UP)
        pressRemote(KeyEvent.KEYCODE_DPAD_UP)
        composeRule.onNodeWithContentDescription(label = text(R.string.navigate_up))
            .assertIsFocused()
        pressRemote(KeyEvent.KEYCODE_DPAD_DOWN)
        composeRule.onNode(
            matcher = isFocused() and
                (
                    hasText(text = "SMB") or hasText(text = text(R.string.ftp_sftp)) or
                        hasText(text = "WEBDAV")
                    ),
        ).assertExists()
        pressRemote(KeyEvent.KEYCODE_DPAD_UP)
        pressRemote(KeyEvent.KEYCODE_DPAD_CENTER)
        composeRule.onNodeWithText(text = text(R.string.example_url)).assertIsFocused()
        openFormWithRemote()
    }

    @Test
    fun remoteCanSaveAWebDavConnection() {
        MockWebServer().use { server ->
            server.enqueue(
                MockResponse().setResponseCode(207)
                    .addHeader(
                        "Content-Type",
                        "application/xml",
                    )
                    .setBody(
                        """
                        <d:multistatus xmlns:d="DAV:">
                          <d:response>
                            <d:href>/</d:href>
                            <d:propstat>
                              <d:prop><d:resourcetype><d:collection/></d:resourcetype></d:prop>
                              <d:status>HTTP/1.1 200 OK</d:status>
                            </d:propstat>
                          </d:response>
                        </d:multistatus>
                        """.trimIndent(),
                    ),
            )
            server.start()
            val connectionName = "TV WebDAV ${server.port}"

            openFormWithRemote()
            repeat(2) { pressRemote(KeyEvent.KEYCODE_DPAD_RIGHT) }
            pressRemote(KeyEvent.KEYCODE_DPAD_CENTER)
            pressRemote(KeyEvent.KEYCODE_DPAD_DOWN)
            editFocusedField(
                label = text(R.string.connection_name),
                value = connectionName,
            )
            pressRemote(KeyEvent.KEYCODE_DPAD_DOWN)
            editFocusedField(
                label = text(R.string.host),
                value = "127.0.0.1",
            )
            pressRemote(KeyEvent.KEYCODE_DPAD_DOWN)
            editFocusedField(
                label = composeRule.activity.getString(
                    R.string.port_hint,
                    80,
                ),
                value = server.port.toString(),
            )

            repeat(5) { pressRemote(KeyEvent.KEYCODE_DPAD_DOWN) }
            composeRule.onNodeWithText(text = text(R.string.test_and_save)).assertIsFocused()
            pressRemote(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(
                "PROPFIND",
                server.takeRequest(
                    5,
                    TimeUnit.SECONDS,
                )?.method,
            )
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText(text = connectionName)
                    .fetchSemanticsNodes().isNotEmpty() &&
                    composeRule.onAllNodesWithText(text = text(R.string.add_connection))
                        .fetchSemanticsNodes().isEmpty()
            }
        }
    }

    private fun openFormWithRemote() {
        pressRemote(KeyEvent.KEYCODE_DPAD_DOWN)
        composeRule.onNodeWithTag(testTag = "top_level_fab").assertIsFocused()
        pressRemote(KeyEvent.KEYCODE_DPAD_CENTER)
        composeRule.onNodeWithText(text = "SMB").assertIsFocused()
    }

    private fun editFocusedField(label: String, value: String) {
        try {
            composeRule.onNodeWithText(text = label).assertIsFocused()
        } catch (failure: AssertionError) {
            throw AssertionError(
                "Expected focus on $label\n${composeRule.onAllNodes(
                    matcher = isFocused(),
                ).printToString()}",
                failure,
            )
        }
        pressRemote(KeyEvent.KEYCODE_DPAD_CENTER)
        waitForKeyboard(visible = true)
        composeRule.onNode(matcher = isFocused()).performTextReplacement(text = value)
        pressBack()
        waitForKeyboard(visible = false)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(text = label).assertIsFocused()
    }

    private fun waitForKeyboard(visible: Boolean) {
        composeRule.waitUntil(timeoutMillis = 5_000) { keyboardIsShown() == visible }
    }

    private fun pressRemote(keyCode: Int) {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(keyCode)
        composeRule.waitForIdle()
    }

    private fun editUrl(value: String) {
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.onNode(matcher = isFocused()).performTextReplacement(text = value)
        pressBack()
        composeRule.waitForIdle()
    }

    private fun upFromFab() {
        composeRule.onNodeWithTag(testTag = "top_level_fab").requestFocus()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.waitForIdle()
    }

    private fun text(id: Int) = composeRule.activity.getString(id)
}
