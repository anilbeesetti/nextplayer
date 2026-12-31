package dev.anilbeesetti.nextplayer.feature.videopicker.composables

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.Video
import kotlin.math.roundToInt

/** Provides the frames per second of a video, or 0 if unknown. */
val LocalFrameRateLoader = staticCompositionLocalOf<suspend (Video) -> Double> { { 0.0 } }

/**
 * The resolution and frame rate to show for [video] according to [preferences],
 * or null to show neither.
 */
@Composable
internal fun resolutionText(video: Video, preferences: ApplicationPreferences): String? {
    val detailed = preferences.showDetailedResolutionField && video.width > 0 && video.height > 0
    val resolution = when {
        detailed -> "${video.width}\u00d7${video.height}"
        preferences.showResolutionField && video.height > 0 -> "${video.height}p"
        else -> null
    }
    val frameRate = if (preferences.showFrameRateField) frameRate(video) else 0
    if (frameRate <= 0) return resolution
    return if (resolution == null) "${frameRate}fps" else "$resolution @${frameRate}fps"
}

/** The rounded frames per second of [video], 0 while loading or if unknown. */
@Composable
private fun frameRate(video: Video): Int {
    val loadFrameRate = LocalFrameRateLoader.current
    val frameRate by produceState(
        initialValue = 0,
        key1 = video.uriString,
        key2 = video.contentVersion,
    ) {
        value = loadFrameRate(video).roundToInt()
    }
    return frameRate
}
