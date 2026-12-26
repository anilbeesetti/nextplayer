package dev.anilbeesetti.nextplayer

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.ResultReceiver
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.runner.lifecycle.ActivityLifecycleCallback
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import dev.anilbeesetti.nextplayer.api.ApiTestCallerActivity
import dev.anilbeesetti.nextplayer.core.common.extensions.isPipFeatureSupported
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.ui.R as UiR
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import dev.anilbeesetti.nextplayer.feature.player.service.stopPlayerSession
import dev.anilbeesetti.nextplayer.navigation.startPlayback
import java.io.File
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.O)
class PictureInPicturePlaybackTest {
    @get:Rule
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(storagePermission)

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    private val libraryIntent = Intent(
        context,
        MainActivity::class.java,
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    @Test
    fun replacingPinnedVideoReturnsOriginalResultAndPlaysTheLibraryVideo() =
        withPlayer { controller ->
            val caller = externalCaller()
            val second = copyVideo(prefix = "pip-second")
            try {
                onMain { context.startActivity(caller.intent) }
                val pinnedPlayer = pinVideo(
                    controller,
                    caller.uri,
                )
                val secondUri = videoUri(second)
                onMain { checkNotNull(resumedActivity<MainActivity>()).startPlayback(secondUri) }
                awaitReplacement(
                    controller,
                    pinnedPlayer,
                    secondUri,
                )
                onMain {
                    // Bring a pending result's caller forward without starting another request.
                    val resumeIntent = Intent(caller.intent).putExtra(
                        "resume_only",
                        true,
                    )
                    context.startActivity(resumeIntent)
                }
                assertPlaybackResult(caller)
                onMain {
                    assertEquals(
                        secondUri,
                        controller.currentMediaItem?.localConfiguration?.uri,
                    )
                }
            } finally {
                second.delete()
            }
        }

    @Test
    fun externalResultRequestClosesThePinnedPlayerAndPlaysTheRequestedVideo() =
        withPlayer { controller ->
            val first = copyVideo(prefix = "pip-first")
            try {
                val firstUri = videoUri(first)
                onMain { checkNotNull(resumedActivity<MainActivity>()).startPlayback(firstUri) }
                val pinnedPlayer = pinVideo(
                    controller,
                    firstUri,
                )

                val caller = externalCaller()
                onMain { context.startActivity(caller.intent) }
                awaitReplacement(
                    controller,
                    pinnedPlayer,
                    caller.uri,
                )
                onMain {
                    checkNotNull(
                        resumedActivity<PlayerActivity>(),
                    ).onBackPressedDispatcher.onBackPressed()
                }
                assertPlaybackResult(caller)
            } finally {
                first.delete()
            }
        }

    @Test
    fun newLibraryVideoPlaysAfterThePreviousVideoWasPaused() = withPlayer { controller ->
        val first = copyVideo(prefix = "paused-first")
        val second = copyVideo(prefix = "paused-second")
        try {
            val firstUri = videoUri(first)
            val secondUri = videoUri(second)
            onMain { checkNotNull(resumedActivity<MainActivity>()).startPlayback(firstUri) }
            await("the first video to play") {
                controller.isPlaying &&
                    controller.currentMediaItem?.localConfiguration?.uri == firstUri &&
                    resumedActivity<PlayerActivity>()?.hasWindowFocus() == true
            }
            onMain { controller.pause() }
            await("the first video to pause") { !controller.isPlaying }
            onMain { context.startActivity(libraryIntent) }
            await("the library to resume") {
                resumedActivity<MainActivity>()?.hasWindowFocus() == true
            }
            onMain { checkNotNull(resumedActivity<MainActivity>()).startPlayback(secondUri) }
            await("the second video to play") {
                controller.isPlaying &&
                    controller.currentMediaItem?.localConfiguration?.uri == secondUri
            }
        } finally {
            first.delete()
            second.delete()
        }
    }

    @Test
    fun backFromNotificationPlaybackCollapsesControlsAndKeepsPlaying() = withPlayer { controller ->
        val video = copyVideo(prefix = "notification-video")
        try {
            val uri = videoUri(video)
            onMain {
                controller.setMediaItem(MediaItem.fromUri(uri))
                controller.prepare()
                controller.play()
                checkNotNull(resumedActivity<MainActivity>()).moveTaskToBack(true)
            }
            await("the library to move to the background") {
                resumedActivity<MainActivity>() == null && controller.isPlaying
            }
            onMain { checkNotNull(controller.sessionActivity).send() }
            await("the media session activity to open from the notification") {
                resumedActivity<MainActivity>()?.hasWindowFocus() == true
            }
            awaitExpandedControls(visible = true)
            onMain {
                checkNotNull(
                    resumedActivity<MainActivity>(),
                ).onBackPressedDispatcher.onBackPressed()
            }
            awaitExpandedControls(visible = false)
            onMain {
                assertTrue(resumedActivity<MainActivity>()?.hasWindowFocus() == true)
                assertTrue(controller.isPlaying)
                assertEquals(
                    uri,
                    controller.currentMediaItem?.localConfiguration?.uri,
                )
            }
        } finally {
            video.delete()
        }
    }

    private fun awaitExpandedControls(visible: Boolean) {
        val label = context.getString(UiR.string.collapse_player)
        val deadline = SystemClock.elapsedRealtime() + 10_000
        while (SystemClock.elapsedRealtime() < deadline) {
            val root = instrumentation.uiAutomation.rootInActiveWindow
            if (root?.packageName == context.packageName &&
                hasVisibleControl(
                    root,
                    label,
                ) == visible
            ) {
                return
            }
            SystemClock.sleep(50)
        }
        error("Expanded playback controls did not become ${if (visible) "visible" else "hidden"}")
    }

    private fun hasVisibleControl(node: AccessibilityNodeInfo, label: String): Boolean {
        if (node.isVisibleToUser && node.contentDescription?.toString() == label) return true
        return (0 until node.childCount).any { index ->
            node.getChild(index)?.let {
                hasVisibleControl(
                    it,
                    label,
                )
            } == true
        }
    }

    @Test
    fun backFromLegacyNotificationActivityReturnsToTheLibrary() = withPlayer { _ ->
        val monitor = ActivityLifecycleMonitorRegistry.getInstance()
        val pressBackOnResume = ActivityLifecycleCallback { activity, stage ->
            if (activity is PlayerActivity && stage == Stage.RESUMED) {
                activity.onBackPressedDispatcher.onBackPressed()
            }
        }
        onMain {
            checkNotNull(resumedActivity<MainActivity>()).moveTaskToBack(true)
            monitor.addLifecycleCallback(pressBackOnResume)
        }
        try {
            await("the library to move to the background") {
                resumedActivity<MainActivity>() == null
            }
            onMain {
                context.startActivity(
                    Intent(
                        context,
                        PlayerActivity::class.java,
                    )
                        .setAction("dev.anilbeesetti.nextplayer.action.OPEN_FROM_NOTIFICATION")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            await("Back before the player controls load to return to the library") {
                resumedActivity<MainActivity>()?.hasWindowFocus() == true
            }
        } finally {
            onMain { monitor.removeLifecycleCallback(pressBackOnResume) }
        }
    }

    private fun pinVideo(controller: MediaController, uri: Uri): PlayerActivity {
        await("the first video to play") {
            controller.isPlaying && controller.currentMediaItem?.localConfiguration?.uri == uri &&
                resumedActivity<PlayerActivity>()?.hasWindowFocus() == true
        }
        val pinned = onMain {
            checkNotNull(resumedActivity<PlayerActivity>()).also {
                assertTrue(it.enterPictureInPictureMode(PictureInPictureParams.Builder().build()))
            }
        }
        val positionBeforePip = onMain { controller.currentPosition }
        onMain { context.startActivity(libraryIntent) }
        await("the library to resume with playback continuing in PiP") {
            pinned.isInPictureInPictureMode &&
                resumedActivity<MainActivity>()?.hasWindowFocus() == true &&
                controller.currentPosition >= positionBeforePip + 750
        }
        return pinned
    }

    private fun awaitReplacement(controller: MediaController, pinned: PlayerActivity, uri: Uri) {
        await("the pinned player to close while the replacement plays fullscreen") {
            pinned.isDestroyed && resumedActivity<PlayerActivity>() != null &&
                controller.isPlaying &&
                controller.currentMediaItem?.localConfiguration?.uri == uri &&
                controller.currentPosition >= 500
        }
    }

    private fun assertPlaybackResult(caller: ExternalCaller) {
        val (code, data) = caller.result.get(
            10,
            TimeUnit.SECONDS,
        )
        assertEquals(
            Activity.RESULT_OK,
            code,
        )
        assertEquals(
            caller.uri.toString(),
            data.getString("uri"),
        )
        assertEquals(
            "com.mxtech.intent.result.VIEW",
            data.getString("action"),
        )
        assertTrue(data.getInt("position") > 0)
        assertTrue(data.getInt("duration") > 0)
        assertNotEquals(
            Process.myUid(),
            data.getInt("callerUid"),
        )
    }

    private fun externalCaller(): ExternalCaller {
        val result = CompletableFuture<Pair<Int, Bundle>>()
        val receiver = object : ResultReceiver(Handler(Looper.getMainLooper())) {
            override fun onReceiveResult(resultCode: Int, resultData: Bundle) {
                result.complete(resultCode to resultData)
            }
        }
        val testPackage = instrumentation.context.packageName
        val token = UUID.randomUUID().toString()
        val intent = Intent()
            .setClassName(
                testPackage,
                ApiTestCallerActivity::class.java.name,
            )
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(
                "target_package",
                context.packageName,
            )
            .putExtra(
                "token",
                token,
            )
            .putExtra(
                "item",
                "first.mp4",
            )
            .putExtra(
                "result_receiver",
                receiver,
            )
        return ExternalCaller(
            intent,
            Uri.parse("content://$testPackage.api-fixtures/$token/first.mp4"),
            result,
        )
    }

    private data class ExternalCaller(
        val intent: Intent,
        val uri: Uri,
        val result: CompletableFuture<Pair<Int, Bundle>>,
    )

    private fun withPlayer(test: (MediaController) -> Unit) {
        assumeTrue(context.isPipFeatureSupported)
        instrumentation.startActivitySync(libraryIntent)
        val controller = onMain {
            MediaController.Builder(
                context,
                SessionToken(
                    context,
                    ComponentName(
                        context,
                        PlayerService::class.java,
                    ),
                ),
            ).buildAsync()
        }.get(
            10,
            TimeUnit.SECONDS,
        )
        try {
            test(controller)
        } finally {
            onMain {
                Stage.entries
                    .filter { it != Stage.DESTROYED }
                    .flatMap {
                        ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(it)
                    }
                    .filter { it is PlayerActivity || it is MainActivity }
                    .forEach { it.finish() }
                controller.stopPlayerSession()
                controller.release()
            }
        }
    }

    private fun videoUri(video: File): Uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        video,
    )

    private fun copyVideo(prefix: String): File = File.createTempFile(
        prefix,
        ".mp4",
        context.cacheDir,
    ).apply {
        instrumentation.context.assets.open("subtitles/video.mp4").use { source ->
            outputStream().use { source.copyTo(it) }
        }
    }

    private inline fun <reified T> resumedActivity(): T? =
        ActivityLifecycleMonitorRegistry.getInstance()
            .getActivitiesInStage(Stage.RESUMED)
            .filterIsInstance<T>()
            .firstOrNull()

    private fun await(description: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (onMain(condition)) return
            SystemClock.sleep(50)
        }
        error("Timed out waiting for $description")
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return checkNotNull(result).getOrThrow()
    }
}
