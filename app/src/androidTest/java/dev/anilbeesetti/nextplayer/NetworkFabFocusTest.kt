package dev.anilbeesetti.nextplayer

import android.content.pm.PackageManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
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
import org.junit.Assert.assertTrue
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
    fun networkSortAppliesOrderAndDismissesOnlyForSortField() {
        val repository = GlobalContext.get().get<NetworkConnectionRepository>()
        val newest = "Alpha sort test"
        val oldest = "Zulu sort test"
        val connectionIds = mutableListOf<Long>()
        fun assertRowOrder(first: String, second: String) {
            val firstBounds = composeRule.onNodeWithText(first).getUnclippedBoundsInRoot()
            val secondBounds = composeRule.onNodeWithText(second).getUnclippedBoundsInRoot()
            assertTrue(firstBounds.top < secondBounds.top)
        }

        try {
            runBlocking {
                val connection = NetworkConnection.sample.copy(
                    id = 0,
                    name = oldest,
                    createdAt = 100L,
                )
                connectionIds += repository.upsert(connection)
                connectionIds += repository.upsert(
                    connection.copy(
                        name = newest,
                        createdAt = 200L,
                    ),
                )
            }
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText(newest).fetchSemanticsNodes().isNotEmpty() &&
                    composeRule.onAllNodesWithText(oldest).fetchSemanticsNodes().isNotEmpty()
            }
            assertRowOrder(
                newest,
                oldest,
            )

            val sortButton = composeRule.onNodeWithContentDescription(text(R.string.sort_by))
            val sheetTitle = composeRule.onNodeWithText(text(R.string.sort_by))
            sortButton.performClick()
            composeRule.onNodeWithText(text(R.string.ascending)).performClick()
            sheetTitle.assertExists()
            composeRule.onNodeWithText(text(R.string.descending)).assertExists()
            pressBack()
            sheetTitle.assertDoesNotExist()
            assertRowOrder(
                oldest,
                newest,
            )

            sortButton.performClick()
            composeRule.onNodeWithText(text(R.string.created_date)).performClick()
            sheetTitle.assertDoesNotExist()
            assertRowOrder(
                newest,
                oldest,
            )
        } finally {
            runBlocking { connectionIds.forEach { repository.delete(it) } }
        }
    }

    @Test
    fun deleteConnectionDialogConfirmsOnlyWithDelete() {
        val repository = GlobalContext.get().get<NetworkConnectionRepository>()
        val connection = NetworkConnection(
            name = "Delete dialog test connection",
            protocol = NetworkProtocol.SMB,
            host = "example.invalid",
        )
        val id = runBlocking { repository.upsert(connection) }
        try {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText(connection.name).fetchSemanticsNodes().isNotEmpty()
            }
            val connectionRow = hasAnyAncestor(hasText(connection.name))
            val moreButton = hasContentDescription(text(R.string.more))
            val more = composeRule.onNode(moreButton and connectionRow)
            val delete = composeRule.onNodeWithText(text(R.string.delete))
            val title = composeRule.onNodeWithText(text(R.string.delete_connection))

            more.performClick()
            delete.performClick()
            title.assertExists()
            composeRule.onNodeWithText(text(R.string.cancel)).performClick()
            title.assertDoesNotExist()
            composeRule.onNodeWithText(connection.name).assertExists()

            more.performClick()
            delete.performClick()
            title.assertExists()
            delete.performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText(connection.name).fetchSemanticsNodes().isEmpty()
            }
            title.assertDoesNotExist()
        } finally {
            runBlocking { repository.delete(id) }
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
