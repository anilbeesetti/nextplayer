package dev.anilbeesetti.nextplayer

import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import dev.anilbeesetti.nextplayer.core.common.extensions.isPipFeatureSupported
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import dev.anilbeesetti.nextplayer.feature.player.service.PlayerService
import dev.anilbeesetti.nextplayer.feature.player.service.stopPlayerSession
import java.io.File
import java.util.concurrent.TimeUnit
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
    fun openingAnotherVideoClosesPinnedPlayerAndContinuesPlayback() {
        assumeTrue(context.isPipFeatureSupported)
        val first = copyVideo(name = "pip-first.mp4")
        val second = copyVideo(name = "pip-second.mp4")
        val firstUri = Uri.fromFile(first)
        val secondUri = Uri.fromFile(second)
        instrumentation.startActivitySync(
            Intent(
                context,
                MainActivity::class.java,
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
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
            onMain { checkNotNull(resumedActivity<MainActivity>()).openVideo(firstUri) }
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
            await("the library to resume under the pinned player") {
                pinnedPlayer.isInPictureInPictureMode && resumedActivity<MainActivity>() != null
            }

            onMain { checkNotNull(resumedActivity<MainActivity>()).openVideo(secondUri) }
            await("second video to start") {
                controller.isPlaying &&
                    controller.currentMediaItem?.localConfiguration?.uri == secondUri
            }
            await("the previous PiP activity to be destroyed while the second video plays") {
                pinnedPlayer.isDestroyed && resumedActivity<PlayerActivity>() != null &&
                    controller.isPlaying &&
                    controller.currentMediaItem?.localConfiguration?.uri == secondUri &&
                    controller.currentPosition >= 500
            }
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
            first.delete()
            second.delete()
        }
    }

    private fun copyVideo(name: String): File = File(
        context.cacheDir,
        name,
    ).apply {
        instrumentation.context.assets.open("subtitles/video.mp4").use { source ->
            outputStream().use { source.copyTo(it) }
        }
    }

    private fun MainActivity.openVideo(uri: Uri) {
        startActivity(
            Intent(
                Intent.ACTION_VIEW,
                uri,
                this,
                PlayerActivity::class.java,
            ),
        )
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
