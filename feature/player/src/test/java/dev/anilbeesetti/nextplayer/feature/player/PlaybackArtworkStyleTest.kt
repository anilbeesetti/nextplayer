package dev.anilbeesetti.nextplayer.feature.player

import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.model.ArtworkStyle
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackArtworkStyleTest {
    @Test
    fun playbackCardShadowSoftensEarlyInExpansionAndClampsOvershoot() {
        assertEquals(
            3.dp,
            playbackCardShadowElevation(-0.1f),
        )
        assertEquals(
            3.dp,
            playbackCardShadowElevation(0f),
        )
        assertEquals(
            0.75.dp,
            playbackCardShadowElevation(0.5f),
        )
        assertEquals(
            0.1875.dp,
            playbackCardShadowElevation(0.75f),
        )
        assertEquals(
            0.dp,
            playbackCardShadowElevation(1f),
        )
        assertEquals(
            0.dp,
            playbackCardShadowElevation(1.1f),
        )
    }

    @Test
    fun miniPlayerProgressFadesDuringTheStartOfExpansion() {
        assertEquals(
            1f,
            miniPlayerProgressAlpha(-0.05f),
            0f,
        )
        assertEquals(
            1f,
            miniPlayerProgressAlpha(0f),
            0f,
        )
        assertEquals(
            0.5f,
            miniPlayerProgressAlpha(0.05f),
            0f,
        )
        assertEquals(
            0f,
            miniPlayerProgressAlpha(0.1f),
            0f,
        )
        assertEquals(
            0f,
            miniPlayerProgressAlpha(1f),
            0f,
        )
    }

    @Test
    fun artworkTransitionMatchesTheMiniPlayerEvenWhenTheSpringOvershoots() {
        val expandedCorner = ExpandedPlaybackArtworkCorner
        assertEquals(
            CompactPlaybackArtworkCorner,
            morphArtworkCorner(
                expandedCorner,
                0f,
            ),
        )
        assertEquals(
            CompactPlaybackArtworkCorner,
            morphArtworkCorner(
                expandedCorner,
                -0.05f,
            ),
        )
        assertEquals(
            23.dp,
            morphArtworkCorner(
                expandedCorner,
                0.5f,
            ),
        )
        assertEquals(
            24.dp,
            morphArtworkCorner(
                expandedCorner,
                1f,
            ),
        )
        assertEquals(
            expandedCorner,
            queueArtworkCorner(0f),
        )
    }

    @Test
    fun debugStylesUseOriginalSquareOrVideoFrames() {
        assertEquals(
            1f,
            artworkAspectRatio(
                ArtworkStyle.AUDIO,
                debug = true,
            ),
            0f,
        )
        assertEquals(
            16f / 10f,
            artworkAspectRatio(
                ArtworkStyle.VIDEO,
                debug = true,
            ),
            0f,
        )
    }

    @Test
    fun releaseControlsAlwaysUseSquareArtwork() {
        for (style in ArtworkStyle.entries) {
            assertEquals(
                1f,
                controlsArtworkAspectRatio(
                    style,
                    debug = false,
                ),
                0f,
            )
        }
    }

    @Test
    fun releaseIgnoresDeveloperOverrides() {
        for (style in ArtworkStyle.entries) {
            assertEquals(
                16f / 10f,
                artworkAspectRatio(
                    style,
                    debug = false,
                ),
                0f,
            )
        }
    }
}
