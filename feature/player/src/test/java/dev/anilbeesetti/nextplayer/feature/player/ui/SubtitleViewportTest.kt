package dev.anilbeesetti.nextplayer.feature.player.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleViewportTest {
    @Test
    fun clearsBottomControlsInPortraitAndLandscape() {
        assertEquals(
            200,
            SubtitleViewport(
                0f,
                1600f,
                1600,
            ).bottomPadding(1400f),
        )
        assertEquals(
            100,
            SubtitleViewport(
                0f,
                720f,
                720,
            ).bottomPadding(620f),
        )
    }

    @Test
    fun leavesRoomOnlyWhenControlsOverlapTheViewport() {
        val viewport = SubtitleViewport(
            300f,
            1100f,
            800,
        )
        assertEquals(
            0,
            viewport.bottomPadding(null),
        )
        assertEquals(
            0,
            viewport.bottomPadding(1200f),
        )
        assertEquals(
            100,
            viewport.bottomPadding(1000f),
        )
    }

    @Test
    fun convertsWindowOverlapForScaledBitmapSubtitles() {
        assertEquals(
            80,
            SubtitleViewport(
                0f,
                800f,
                400,
            ).bottomPadding(640f),
        )
    }

    @Test
    fun preservesAtLeastOnePixelAndIgnoresInvalidCoordinates() {
        assertEquals(
            359,
            SubtitleViewport(
                0f,
                360f,
                360,
            ).bottomPadding(-20f),
        )
        assertEquals(
            0,
            SubtitleViewport(
                Float.NaN,
                180f,
                180,
            ).bottomPadding(90f),
        )
    }
}
