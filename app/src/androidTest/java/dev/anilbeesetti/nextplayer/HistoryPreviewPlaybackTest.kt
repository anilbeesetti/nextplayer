package dev.anilbeesetti.nextplayer

import android.content.ComponentName
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.google.common.util.concurrent.ListenableFuture
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.Resume
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class HistoryPreviewPlaybackTest {
    @get:Rule(order = 0)
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(storagePermission)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val repository = GlobalContext.get().get<MediaRepository>()
    private val preferences = GlobalContext.get().get<PreferencesRepository>()

    @Test
    fun replayFromMoreUpdatesHistoryWithoutOpeningAnotherScreen() {
        val oldAppPreferences = preferences.applicationPreferences.value
        val oldPlayerPreferences = preferences.playerPreferences.value
        val picker = CompatibilityPickerTest()
        try {
            runBlocking {
                preferences.updateApplicationPreferences {
                    it.copy(
                        isHistoryPaused = false,
                        showExtensionField = false,
                        showPlayedProgress = true,
                    )
                }
                preferences.updatePlayerPreferences {
                    it.copy(
                        autoPip = false,
                        autoBackgroundPlay = false,
                        resume = Resume.NO,
                        autoplay = false,
                    )
                }
                withTimeout(10_000) {
                    preferences.applicationPreferences.first {
                        !it.isHistoryPaused && !it.showExtensionField
                    }
                    preferences.playerPreferences.first {
                        !it.autoPip && !it.autoBackgroundPlay && it.resume == Resume.NO
                    }
                }
                withRecordings(
                    picker = picker,
                    remaining = 8,
                ) { uris ->
                    try {
                        verifyReplay(uris)
                    } finally {
                        repository.removeFromPlaybackHistory(uris = uris.map(Uri::toString))
                    }
                }
            }
        } finally {
            runBlocking {
                preferences.updateApplicationPreferences { oldAppPreferences }
                preferences.updatePlayerPreferences { oldPlayerPreferences }
            }
        }
    }

    private suspend fun withRecordings(
        picker: CompatibilityPickerTest,
        remaining: Int,
        uris: List<Uri> = emptyList(),
        block: suspend (List<Uri>) -> Unit,
    ) {
        if (remaining == 0) {
            block(uris)
            return
        }

        picker.withRecording(
            asset = "subtitles/video.mp4",
            supplied = null,
        ) { uri ->
            withRecordings(
                picker = picker,
                remaining = remaining - 1,
                uris = uris + uri,
                block = block,
            )
        }
    }

    private suspend fun verifyReplay(uris: List<Uri>) = coroutineScope {
        val secondUri = uris[1]
        val now = System.currentTimeMillis()
        uris.reversed().forEachIndexed { index, uri ->
            repository.updateMediumLastPlayedTime(
                uri = uri.toString(),
                lastPlayedTime = now - (uris.size - index) * 1_000,
                duration = 24_000,
            )
        }
        repository.updateMediumPosition(
            uri = secondUri.toString(),
            position = 1_000,
        )
        val observedHistory = MutableStateFlow<List<Video>>(emptyList())
        val observation = launch(Dispatchers.Default) {
            repository.observePlaybackHistory().collect { observedHistory.value = it }
        }
        try {
            val initial = withTimeout(10_000) {
                observedHistory.first { history ->
                    history.take(uris.size).map(Video::uriString) == uris.map(Uri::toString)
                }
            }
            val first = initial[0]
            val second = initial[1]
            composeRule.onNodeWithContentDescription(
                label = instrumentation.targetContext.getString(R.string.more),
            ).performClick()
            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText(first.displayName)
                    .fetchSemanticsNodes().isNotEmpty() &&
                    composeRule.onAllNodesWithText(second.displayName)
                        .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText(first.displayName).assertIsDisplayed()
            composeRule.onNodeWithText(second.displayName).assertIsDisplayed()
            composeRule.onNodeWithText(second.displayName).performClick()
            var activity: PlayerActivity? = null
            var controller: MediaController? = null
            try {
                composeRule.waitUntil(timeoutMillis = 30_000) {
                    instrumentation.runOnMainSync {
                        activity = ActivityLifecycleMonitorRegistry.getInstance()
                            .getActivitiesInStage(Stage.RESUMED)
                            .filterIsInstance<PlayerActivity>()
                            .firstOrNull()
                    }
                    activity != null
                }
                val context = instrumentation.targetContext
                lateinit var future: ListenableFuture<MediaController>
                instrumentation.runOnMainSync {
                    future = MediaController.Builder(
                        context,
                        SessionToken(
                            context,
                            ComponentName(
                                context,
                                PlayerService::class.java,
                            ),
                        ),
                    ).buildAsync()
                }
                val player = future.get(
                    30,
                    TimeUnit.SECONDS,
                )
                controller = player
                composeRule.waitUntil(timeoutMillis = 30_000) {
                    var ready = false
                    instrumentation.runOnMainSync {
                        ready = player.currentMediaItem?.mediaId == secondUri.toString() &&
                            player.isPlaying
                    }
                    ready
                }
                instrumentation.runOnMainSync { player.seekTo(12_000) }
                composeRule.waitUntil(timeoutMillis = 10_000) {
                    var sought = false
                    instrumentation.runOnMainSync { sought = player.currentPosition >= 10_000 }
                    sought
                }
                instrumentation.runOnMainSync {
                    requireNotNull(activity).onBackPressedDispatcher.onBackPressed()
                }
                composeRule.waitUntil(timeoutMillis = 10_000) {
                    var resumed = false
                    instrumentation.runOnMainSync {
                        resumed = ActivityLifecycleMonitorRegistry.getInstance()
                            .getActivitiesInStage(Stage.RESUMED)
                            .any { it is MainActivity }
                    }
                    resumed
                }

                // First diagnose persistence independently of the visible carousel.
                val saved = withTimeout(10_000) {
                    observedHistory.first { history ->
                        history.firstOrNull()?.let {
                            it.uriString == secondUri.toString() &&
                                (it.playbackPosition ?: 0) >= 10_000
                        } == true
                    }
                }
                assertEquals(
                    1,
                    saved.count { it.uriString == secondUri.toString() },
                )
                composeRule.onNodeWithText(second.displayName).assertIsDisplayed()
                val replayedBounds = composeRule.onNodeWithText(second.displayName)
                    .fetchSemanticsNode().boundsInRoot
                val previousBounds = composeRule.onNodeWithText(first.displayName)
                    .fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "Saved history reordered, but More did not put the replayed item first",
                    replayedBounds.left < previousBounds.left,
                )
            } finally {
                instrumentation.runOnMainSync {
                    activity?.takeUnless { it.isFinishing }?.finish()
                    controller?.release()
                }
            }
        } finally {
            observation.cancel()
        }
    }
}
