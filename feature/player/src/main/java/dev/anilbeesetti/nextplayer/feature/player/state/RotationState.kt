package dev.anilbeesetti.nextplayer.feature.player.state

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.media3.common.Player
import androidx.media3.common.listen
import androidx.media3.common.util.UnstableApi
import dev.anilbeesetti.nextplayer.core.model.BottomControlsOrientation
import dev.anilbeesetti.nextplayer.core.model.ScreenOrientation
import dev.anilbeesetti.nextplayer.feature.player.extensions.isPortrait

@Composable
fun rememberRotationState(): RotationState? {
    val activity = LocalActivity.current ?: return null
    return remember(activity) { RotationState(activity = activity) }
}

@Stable
class RotationState(private val activity: Activity) {
    fun rotate() {
        activity.requestedOrientation = when (activity.resources.configuration.orientation) {
            Configuration.ORIENTATION_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }
}

/** Applies player-wide orientation policy even when the rotate button is hidden or controls are locked. */
@UnstableApi
@Composable
fun PlayerOrientationEffect(
    player: Player,
    screenOrientation: ScreenOrientation,
    orientationOverride: Int? = null,
) {
    val activity = LocalActivity.current ?: return
    LaunchedEffect(
        activity,
        player,
        screenOrientation,
        orientationOverride,
    ) {
        if (orientationOverride != null) {
            activity.requestedOrientation = if (orientationOverride == 99999) {
                activity.videoBasedOrientation(player)
            } else {
                orientationOverride
            }
        } else if (activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
            activity.requestedOrientation = when (screenOrientation) {
                ScreenOrientation.AUTOMATIC -> ActivityInfo.SCREEN_ORIENTATION_SENSOR

                ScreenOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

                ScreenOrientation.LANDSCAPE_REVERSE ->
                    ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE

                ScreenOrientation.LANDSCAPE_AUTO -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

                ScreenOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT

                ScreenOrientation.VIDEO_ORIENTATION -> activity.videoBasedOrientation(
                    player = player,
                )
            }
        }
        player.listen { events ->
            if ((
                    orientationOverride == 99999 ||
                        (
                            orientationOverride == null &&
                                screenOrientation == ScreenOrientation.VIDEO_ORIENTATION
                            )
                    ) &&
                events.contains(Player.EVENT_VIDEO_SIZE_CHANGED)
            ) {
                activity.requestedOrientation = activity.videoBasedOrientation(player)
            }
        }
    }
}

@Composable
internal fun LayoutStudioOrientationEffect(
    editorOrientation: BottomControlsOrientation?,
    overridePlaybackOrientation: Boolean,
) {
    val activity = LocalActivity.current ?: return
    val requestedOrientation = when (editorOrientation) {
        BottomControlsOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT

        BottomControlsOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        null -> {
            if (!overridePlaybackOrientation) return
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    val previousOrientation = rememberSaveable { activity.requestedOrientation }
    DisposableEffect(activity) {
        onDispose {
            if (!activity.isChangingConfigurations) {
                activity.requestedOrientation = previousOrientation
            }
        }
    }
    SideEffect {
        if (activity.requestedOrientation != requestedOrientation) {
            activity.requestedOrientation = requestedOrientation
        }
    }
}

@UnstableApi
private fun Activity.videoBasedOrientation(player: Player) = when {
    player.videoSize.width == 0 || player.videoSize.height == 0 -> requestedOrientation
    player.videoSize.isPortrait -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
}
