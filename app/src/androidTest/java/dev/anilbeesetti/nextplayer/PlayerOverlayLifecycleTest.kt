package dev.anilbeesetti.nextplayer

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ScreenOrientation
import dev.anilbeesetti.nextplayer.core.ui.R as CoreUiR
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class PlayerOverlayLifecycleTest {
    @Test
    fun subtitleAndDecoderOverlaysStayOpenAfterStopAndResume() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val preferences = GlobalContext.get().get<PreferencesRepository>()
        val original = preferences.playerPreferences.value
        val media = File.createTempFile(
            "overlay-lifecycle-",
            ".mkv",
            context.cacheDir,
        )
        try {
            instrumentation.context.assets.open("subtitles/basic.srt.mkv").use { input ->
                media.outputStream().use { input.copyTo(it) }
            }
            runBlocking {
                preferences.updatePlayerPreferences {
                    it.copy(
                        autoPip = false,
                        autoBackgroundPlay = false,
                        controllerAutoHideTimeout = 0,
                        playerScreenOrientation = ScreenOrientation.LANDSCAPE,
                    )
                }
            }
            val intent = Intent(
                context,
                PlayerActivity::class.java,
            ).setData(Uri.fromFile(media))
            for ((button, title) in listOf(
                CoreUiR.string.subtitle_track to CoreUiR.string.select_subtitle_track,
                CoreUiR.string.select_decoders to CoreUiR.string.select_decoders,
            )) {
                ActivityScenario.launch<PlayerActivity>(intent).use { scenario ->
                    val action = context.getString(button)
                    val overlay = context.getString(title)
                    var buttonCenter: Offset? = null
                    scenario.await("Find $action") { activity ->
                        val decor = activity.window.decorView
                        if (!decor.hasWindowFocus() || decor.width <= decor.height) {
                            return@await false
                        }
                        val screen = IntArray(2).also(decor::getLocationOnScreen)
                        val window = IntArray(2).also(decor::getLocationInWindow)
                        buttonCenter = semantics(decor).firstOrNull {
                            action in it.config.getOrNull(SemanticsProperties.ContentDescription)
                                .orEmpty()
                        }?.boundsInWindow?.takeUnless { it.isEmpty }?.center?.let {
                            Offset(
                                it.x + screen[0] - window[0],
                                it.y + screen[1] - window[1],
                            )
                        }
                        buttonCenter != null
                    }
                    val center = checkNotNull(buttonCenter)
                    val downTime = SystemClock.uptimeMillis()
                    for (actionType in listOf(
                        MotionEvent.ACTION_DOWN,
                        MotionEvent.ACTION_UP,
                    )) {
                        val event = MotionEvent.obtain(
                            downTime,
                            SystemClock.uptimeMillis(),
                            actionType,
                            center.x,
                            center.y,
                            0,
                        )
                        instrumentation.sendPointerSync(event)
                        event.recycle()
                        if (actionType == MotionEvent.ACTION_DOWN) SystemClock.sleep(150)
                    }
                    scenario.await("$overlay opens") { it.hasOverlay(overlay) }

                    scenario.moveToState(Lifecycle.State.CREATED)
                    scenario.moveToState(Lifecycle.State.RESUMED)

                    scenario.await("$overlay remains open after resume") { it.hasOverlay(overlay) }
                    scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                    scenario.await("$overlay dismisses on Back") { !it.hasOverlay(overlay) }
                }
            }
        } finally {
            runBlocking { preferences.updatePlayerPreferences { original } }
            media.delete()
        }
    }

    private fun PlayerActivity.hasOverlay(title: String): Boolean =
        semantics(window.decorView).any { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == title }
        }

    private fun semantics(view: View): List<SemanticsNode> = when (view) {
        is ViewRootForTest -> view.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
        is ViewGroup -> (0 until view.childCount).flatMap { semantics(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun ActivityScenario<PlayerActivity>.await(
        label: String,
        condition: (PlayerActivity) -> Boolean,
    ) {
        val deadline = SystemClock.elapsedRealtime() + 5_000
        var satisfied = false
        do {
            onActivity { satisfied = condition(it) }
            if (!satisfied) SystemClock.sleep(50)
        } while (!satisfied && SystemClock.elapsedRealtime() < deadline)
        assertTrue(
            label,
            satisfied,
        )
    }
}
