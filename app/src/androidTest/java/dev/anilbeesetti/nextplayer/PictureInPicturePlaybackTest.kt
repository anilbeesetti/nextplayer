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
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import dev.anilbeesetti.nextplayer.api.ApiTestCallerActivity
import dev.anilbeesetti.nextplayer.core.common.extensions.isPipFeatureSupported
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
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.O)
class PictureInPicturePlaybackTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun replacingPinnedVideoReturnsOriginalResultAndPlaysTheLibraryVideo() {
        assumeTrue(context.isPipFeatureSupported)
        val result = CompletableFuture<Pair<Int, Bundle>>()
        val receiver = object : ResultReceiver(Handler(Looper.getMainLooper())) {
            override fun onReceiveResult(resultCode: Int, resultData: Bundle) {
                result.complete(resultCode to resultData)
            }
        }
        val testPackage = instrumentation.context.packageName
        val token = UUID.randomUUID().toString()
        val callerIntent = Intent()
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
        val second = copyVideo(prefix = "pip-second")
        val firstUri = Uri.parse("content://$testPackage.api-fixtures/$token/first.mp4")
        val secondUri = Uri.fromFile(second)
        val libraryIntent = Intent(
            context,
            MainActivity::class.java,
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
            onMain { context.startActivity(callerIntent) }
            await("first video to play") {
                controller.isPlaying &&
                    controller.currentMediaItem?.localConfiguration?.uri == firstUri &&
                    resumedActivity<PlayerActivity>()?.hasWindowFocus() == true
            }
            val pinnedPlayer = onMain {
                checkNotNull(resumedActivity<PlayerActivity>()).also {
                    assertTrue(
                        it.enterPictureInPictureMode(PictureInPictureParams.Builder().build()),
                    )
                }
            }
            val positionBeforePip = onMain { controller.currentPosition }
            onMain { context.startActivity(libraryIntent) }
            await("the library to resume with playback continuing in PiP") {
                pinnedPlayer.isInPictureInPictureMode &&
                    resumedActivity<MainActivity>()?.hasWindowFocus() == true &&
                    controller.currentPosition >= positionBeforePip + 750
            }

            onMain { checkNotNull(resumedActivity<MainActivity>()).startPlayback(secondUri) }
            await("the pinned player to close while the second video plays fullscreen") {
                pinnedPlayer.isDestroyed && resumedActivity<PlayerActivity>() != null &&
                    controller.isPlaying &&
                    controller.currentMediaItem?.localConfiguration?.uri == secondUri &&
                    controller.currentPosition >= 500
            }
            onMain { context.startActivity(callerIntent) }
            val (resultCode, data) = result.get(
                10,
                TimeUnit.SECONDS,
            )
            assertEquals(
                Activity.RESULT_OK,
                resultCode,
            )
            assertEquals(
                firstUri.toString(),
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
            second.delete()
        }
    }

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
