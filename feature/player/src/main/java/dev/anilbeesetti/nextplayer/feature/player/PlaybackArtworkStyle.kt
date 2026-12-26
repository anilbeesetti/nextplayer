package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.runtime.staticCompositionLocalOf
import dev.anilbeesetti.nextplayer.core.model.ArtworkStyle
import dev.anilbeesetti.nextplayer.feature.player.BuildConfig

internal val LocalControlsArtworkAspectRatio =
    staticCompositionLocalOf { 1f }
internal val LocalQueueArtworkAspectRatio = staticCompositionLocalOf { PlaybackArtworkAspectRatio }

internal fun controlsArtworkAspectRatio(
    style: ArtworkStyle,
    debug: Boolean = BuildConfig.DEBUG,
): Float = if (debug && style == ArtworkStyle.VIDEO) PlaybackArtworkAspectRatio else 1f

internal fun artworkAspectRatio(style: ArtworkStyle, debug: Boolean = BuildConfig.DEBUG): Float =
    if (debug && style == ArtworkStyle.AUDIO) 1f else PlaybackArtworkAspectRatio
