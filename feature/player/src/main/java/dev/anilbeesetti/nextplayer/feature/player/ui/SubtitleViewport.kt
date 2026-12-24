package dev.anilbeesetti.nextplayer.feature.player.ui

import kotlin.math.ceil

/** Maps the bottom controls' window position into the subtitle view's own pixels. */
internal data class SubtitleViewport(val top: Float, val bottom: Float, val height: Int) {
    fun bottomPadding(controlsTop: Float?): Int {
        if (controlsTop == null || !controlsTop.isFinite() || height <= 1) return 0
        val windowHeight = bottom - top
        if (!windowHeight.isFinite() || windowHeight <= 0f) return 0
        val overlap = (bottom - controlsTop).coerceIn(
            0f,
            windowHeight,
        )
        val padding = overlap.toDouble() * height / windowHeight
        return ceil(padding).toInt().coerceAtMost(height - 1)
    }
}
