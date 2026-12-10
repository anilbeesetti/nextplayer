package dev.anilbeesetti.nextplayer

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import dev.anilbeesetti.nextplayer.core.data.repository.PreferencesRepository
import dev.anilbeesetti.nextplayer.core.model.ScreenOrientation
import dev.anilbeesetti.nextplayer.core.ui.R as CoreUiR
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class PlayerOverlayLifecycleTest {
    @Test
    @SdkSuppress(minSdkVersion = 26)
    fun enteringPictureInPictureClosesTheOpenOverlay() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assumeTrue(
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE),
        )
        val preferences = GlobalContext.get().get<PreferencesRepository>()
        val original = preferences.playerPreferences.value
        val media = File.createTempFile(
            "overlay-pip-",
            ".mkv",
            context.cacheDir.apply { mkdirs() },
        )
        try {
            instrumentation.context.assets.open("subtitles/basic.srt.mkv").use { input ->
                media.outputStream().use { input.copyTo(it) }
            }
            runBlocking {
                preferences.updatePlayerPreferences {
                    it.copy(
                        controllerAutoHideTimeout = 0,
                        playerScreenOrientation = ScreenOrientation.LANDSCAPE,
                    )
                }
            }
            val intent = Intent(
                context,
                PlayerActivity::class.java,
            ).setData(Uri.fromFile(media))
            ActivityScenario.launch<PlayerActivity>(intent).use { scenario ->
                val title = context.getString(CoreUiR.string.decoder)
                scenario.openOverlay(
                    action = context.getString(CoreUiR.string.select_decoders),
                    overlay = title,
                )
                scenario.onActivity { activity ->
                    assertTrue(
                        activity.enterPictureInPictureMode(
                            PictureInPictureParams.Builder().build(),
                        ),
                    )
                }
                scenario.await("Decoder overlay closes in picture-in-picture") { activity ->
                    activity.isInPictureInPictureMode && !activity.hasText(title)
                }
            }
        } finally {
            runBlocking { preferences.updatePlayerPreferences { original } }
            media.delete()
        }
    }

    @Test
    fun playerOverlaysStayOpenAfterStopAndResume() {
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
                CoreUiR.string.subtitle_track to CoreUiR.string.subtitle,
                CoreUiR.string.audio_track to CoreUiR.string.audio,
                CoreUiR.string.select_decoders to CoreUiR.string.decoder,
                CoreUiR.string.now_playing to CoreUiR.string.now_playing,
            )) {
                ActivityScenario.launch<PlayerActivity>(intent).use { scenario ->
                    val action = context.getString(button)
                    val overlay = context.getString(title)
                    scenario.openOverlay(
                        action,
                        overlay,
                    )
                    if (button == CoreUiR.string.subtitle_track) {
                        scenario.verifyTrackAddButton(
                            label = context.getString(CoreUiR.string.add),
                            description = context.getString(CoreUiR.string.open_subtitle),
                        )
                        scenario.verifySubtitleReset(
                            delayReset = context.getString(CoreUiR.string.reset_subtitle_delay),
                            speedReset = context.getString(CoreUiR.string.reset_subtitle_speed),
                        )
                    }
                    if (button == CoreUiR.string.audio_track) {
                        scenario.verifyTrackAddButton(
                            label = context.getString(CoreUiR.string.add),
                            description = context.getString(CoreUiR.string.open_audio),
                        )
                    }

                    if (button == CoreUiR.string.select_decoders) {
                        scenario.await("Decoder mode descriptions are available") {
                            it.hasText(
                                context.getString(CoreUiR.string.decoder_hardware_plus_description),
                            )
                        }
                    }

                    if (button == CoreUiR.string.now_playing) {
                        val reorder = context.getString(CoreUiR.string.reorder_playlist_item)
                        scenario.await("Now Playing has a playlist reorder handle") { activity ->
                            semantics(activity.window.decorView).any {
                                reorder in
                                    it.config.getOrNull(SemanticsProperties.ContentDescription)
                                        .orEmpty()
                            }
                        }
                    }

                    scenario.moveToState(Lifecycle.State.CREATED)
                    scenario.moveToState(Lifecycle.State.RESUMED)

                    scenario.await("$overlay remains open after resume") { it.hasText(overlay) }
                    scenario.onActivity { activity ->
                        if (button == CoreUiR.string.subtitle_track) {
                            val close = context.getString(CoreUiR.string.close_player_overlay)
                            val backdrop = semantics(activity.window.decorView).single {
                                close in it.config.getOrNull(SemanticsProperties.ContentDescription)
                                    .orEmpty()
                            }
                            assertTrue(
                                backdrop.config.getOrNull(SemanticsActions.OnClick)
                                    ?.action?.invoke() == true,
                            )
                        } else {
                            activity.onBackPressedDispatcher.onBackPressed()
                        }
                    }
                    scenario.await("$overlay dismisses") { !it.hasText(overlay) }
                }
            }
        } finally {
            runBlocking { preferences.updatePlayerPreferences { original } }
            media.delete()
        }
    }

    private fun ActivityScenario<PlayerActivity>.openOverlay(action: String, overlay: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        repeat(3) {
            var open = false
            onActivity { open = it.hasText(overlay) }
            if (open) return
            var buttonCenter: Offset? = null
            await("Find $action") { activity ->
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
            SystemClock.sleep(350)
        }
        await("$overlay opens") { it.hasText(overlay) }
    }

    private fun ActivityScenario<PlayerActivity>.verifyTrackAddButton(
        label: String,
        description: String,
    ) {
        await("Add local track is available") { activity ->
            val addButton = semantics(activity.window.decorView).firstOrNull {
                description in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            } ?: return@await false
            activity.hasText(label) &&
                addButton.config.getOrNull(SemanticsActions.OnClick)?.action != null
        }
    }

    private fun centerY(node: SemanticsNode): Float = node.positionInRoot.y + node.size.height / 2f

    private fun ActivityScenario<PlayerActivity>.verifySubtitleReset(
        delayReset: String,
        speedReset: String,
    ) {
        onActivity { activity ->
            val fields = semantics(activity.window.decorView).mapNotNull {
                it.config.getOrNull(SemanticsActions.SetText)?.action
            }
            assertTrue(fields[0](AnnotatedString("0.5")))
            assertTrue(fields[1](AnnotatedString("1.25")))
        }
        await("Subtitle delay and speed are edited") {
            it.editableTexts() == listOf(
                "0.5",
                "1.25",
            )
        }
        onActivity { activity ->
            val nodes = semantics(activity.window.decorView)
            val fields = nodes.filter {
                it.config.getOrNull(SemanticsProperties.EditableText) !=
                    null
            }
            listOf(
                delayReset,
                speedReset,
            ).forEachIndexed { index, reset ->
                val button = nodes.first {
                    reset in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                }
                val field = fields[index]
                assertTrue(
                    "$reset is on the same row as its field",
                    abs(centerY(field) - centerY(button)) <= 1f,
                )
                assertTrue(
                    button.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() == true,
                )
            }
        }
        await("Subtitle delay and speed have reset to their defaults") {
            it.editableTexts() == listOf(
                "0",
                "1",
            )
        }
    }

    private fun PlayerActivity.editableTexts(): List<String> =
        semantics(window.decorView).mapNotNull {
            it.config.getOrNull(SemanticsProperties.EditableText)?.text
        }

    private fun PlayerActivity.hasText(title: String): Boolean =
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
